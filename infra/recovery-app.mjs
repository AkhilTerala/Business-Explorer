// Exercise real HTTP flows only against databases created by this drill.
import assert from 'node:assert/strict'
import { spawn, execFileSync } from 'node:child_process'
import { randomBytes } from 'node:crypto'
import { mkdtempSync, rmSync, statSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join, resolve } from 'node:path'
import { setTimeout as delay } from 'node:timers/promises'
import { checkService } from './check-service.mjs'
import { backup, restoreCheck, temporaryDatabase } from './recovery.mjs'

const jar = resolve('apps/api/target/eb-api-0.1.0-SNAPSHOT.jar')
const localityId = '10000000-0000-4000-8000-000000000001'
const identityKey = randomBytes(32).toString('base64')
const cancellation = new AbortController()
const cancel = () => cancellation.abort(new Error('Recovery drill interrupted.'))

async function withApplication(connection, action) {
  const env = Object.fromEntries(Object.entries(process.env).filter(([name]) =>
    !/^(EB_|SPRING_|SERVER_|JAVA_TOOL_OPTIONS$|_JAVA_OPTIONS$|JDK_JAVA_OPTIONS$)/.test(name)))
  Object.assign(env, { EB_DB_URL: connection.url, EB_DB_USER: 'eb', EB_DB_PASSWORD: connection.password,
    EB_IDENTITY_KEY: identityKey })
  const child = spawn('java', ['-jar', jar, '--spring.config.location=classpath:/application.yml',
    '--spring.profiles.active=local', '--server.address=127.0.0.1', '--server.port=0'],
  { env, stdio: ['ignore', 'pipe', 'pipe'] })
  let exited = false, started = false, port, pending = ''
  const done = new Promise(resolve => {
    child.once('error', () => { exited = true; resolve() })
    child.once('close', () => { exited = true; resolve() })
  })
  // Parse readiness without writing application logs, private HTTP bodies or codes.
  child.stdout.on('data', chunk => {
    pending = (pending + chunk.toString()).slice(-16000)
    port ??= pending.match(/Tomcat started on port ([0-9]+)/)?.[1]
    started ||= pending.includes('Started EbApplication')
  })
  child.stderr.resume()
  try {
    for (let i = 0; i < 240; i++) {
      cancellation.signal.throwIfAborted()
      if (exited) throw new Error('Recovery API exited before becoming ready. Verify Java 21 and the packaged API.')
      if (started && port) return await action('http://127.0.0.1:' + port + '/api/v1/')
      await delay(1000)
    }
    throw new Error('Recovery API startup timed out.')
  } finally {
    if (!exited) child.kill('SIGTERM')
    const kill = setTimeout(() => { if (!exited) child.kill('SIGKILL') }, 10000)
    await done
    clearTimeout(kill)
  }
}

function client(api) {
  let cookie, csrf
  return async (path, method = 'GET', body, etag, expectedStatus) => {
    const headers = {}
    if (cookie) headers.Cookie = cookie
    if (csrf) headers['X-CSRF-Token'] = csrf
    if (etag) headers['If-Match'] = etag
    const multipart = body instanceof FormData
    if (body && !multipart) headers['Content-Type'] = 'application/json'
    const response = await fetch(api + path, { method, headers, body: multipart ? body : JSON.stringify(body),
      redirect: 'error', signal: AbortSignal.any([cancellation.signal, AbortSignal.timeout(30000)]) })
    if (expectedStatus) {
      assert.equal(response.status, expectedStatus, 'Unexpected authorization result')
      await response.arrayBuffer()
      return
    }
    if (!response.ok) throw new Error(`Recovery request failed with HTTP ${response.status}`)
    const next = response.headers.get('set-cookie')
    if (next) cookie = next.split(';')[0]
    const text = await response.text()
    const value = response.headers.get('content-type')?.includes('application/json') && text ? JSON.parse(text) : text
    if (value?.csrfToken) csrf = value.csrfToken
    return { value, etag: response.headers.get('etag') }
  }
}
async function signIn(api, digits) {
  const request = client(api)
  assert.equal((await request('session')).value.deliveryMode, 'LOCAL')
  const { challengeId } = (await request('auth/otp/challenges', 'POST', { phone: '+120255501' + digits })).value
  const { code } = (await request('local/inbox', 'POST', { challengeId })).value
  await request('auth/otp/verify', 'POST', { challengeId, code })
  return request
}
async function createRecords(api) {
  const owner = await signIn(api, '41')
  const profile = await owner('me')
  await owner('me', 'PATCH', { displayName: 'Sample recovery owner', skills: ['Baking'], language: 'te' }, profile.etag)
  const business = await owner('businesses', 'POST', { name: 'Sample Recovery Bakery', category: 'Bakery',
    localityId, description: 'Fictional bakery for the isolated recovery drill.' })
  const sample = 'EB SAMPLE REGISTRATION\n' + business.value.id + '\n' + business.value.version + '\n'
  const form = new FormData()
  form.set('kind', 'SAMPLE_REGISTRATION')
  form.set('file', new Blob([sample], { type: 'text/plain' }), 'sample.txt')
  const evidence = await owner('businesses/' + business.value.id + '/evidence', 'POST', form)
  const review = await owner('businesses/' + business.value.id + '/verification-requests', 'POST',
    { evidenceIds: [evidence.value.id] }, business.etag)
  const listing = (await owner('opportunities?limit=1')).value.items[0].id
  await owner('me/saved-opportunities/' + listing, 'PUT')
  return { accountId: profile.value.id, businessId: business.value.id, evidenceId: evidence.value.id,
    reviewId: review.value.id, sample, listing }
}
async function checkRecovered(api, expected) {
  const guest = client(api)
  assert.ok((await guest('opportunities?limit=6')).value.total > 0)
  assert.equal((await guest('opportunities/' + expected.listing)).value.id, expected.listing)
  const owner = await signIn(api, '41')
  const profile = (await owner('me')).value
  assert.equal(profile.id, expected.accountId)
  assert.equal(profile.displayName, 'Sample recovery owner')
  assert.deepEqual(profile.skills, ['Baking'])
  assert.equal(profile.language, 'te')
  assert.equal((await owner('businesses/' + expected.businessId + '/management')).value.pendingRequestId, expected.reviewId)
  const saved = (await owner('me/saved-opportunities')).value
  assert.ok(JSON.stringify(saved).includes(expected.listing))
  await owner('admin/evidence/' + expected.evidenceId + '/content', 'GET', undefined, undefined, 403)
  const reviewer = await signIn(api, '98')
  assert.equal((await reviewer('admin/verification-requests/' + expected.reviewId)).value.evidenceId, expected.evidenceId)
  assert.equal((await reviewer('admin/evidence/' + expected.evidenceId + '/content')).value, expected.sample)
  // Confirm the restored API can persist a new version as well as serve old records.
  const changed = await owner('me', 'PATCH', { experience: 'Recovered successfully' }, (await owner('me')).etag)
  assert.equal(changed.value.experience, 'Recovered successfully')
  assert.equal((await owner('me')).value.experience, 'Recovered successfully')
  return { discovery: true, identityPreserved: true, profilePreserved: true, savedListingPreserved: true,
    reviewPreserved: true, authorizedEvidenceRead: true, unauthorizedEvidenceDenied: true, writes: true }
}

async function main() {
  if (process.argv.length !== 2) throw new Error('Usage: node infra/recovery-app.mjs')
  statSync(jar)
  process.once('SIGINT', cancel)
  process.once('SIGTERM', cancel)
  const root = mkdtempSync(join(tmpdir(), 'eb-app-recovery-'))
  try {
    const directory = join(root, 'backup')
    console.log('Creating the isolated source application and fictional records.')
    const expected = await temporaryDatabase(async (container, connection) => {
      const data = await withApplication(connection, createRecords)
      await backup(container, directory)
      return data
    }, { connect: true })
    // The source API, container and data have gone before restoration starts.
    console.log('Source removed. Restoring the backup and checking the recovered API.')
    const report = await restoreCheck(directory, { connect: true,
      onRestored: (connection, container) => withApplication(connection, async api => {
        const checks = await checkRecovered(api, expected)
        const origin = new URL(api).origin
        assert.equal((await checkService(origin)).ok, true)
        // Stop only this drill's restored database. The API must stay live while readiness fails.
        execFileSync('docker', ['stop', '--time', '2', container], { stdio: 'ignore' })
        const outage = await checkService(origin)
        assert.deepEqual(outage.checks.map(check => check.ok), [true, false, false])
        return { ...checks, serviceChecks: true, databaseOutageDetected: true }
      }) })
    console.log(JSON.stringify(report, null, 2))
  } finally {
    rmSync(root, { recursive: true, force: true })
    process.removeListener('SIGINT', cancel)
    process.removeListener('SIGTERM', cancel)
  }
}
main().catch(error => { console.error(error instanceof assert.AssertionError ? 'Recovery assertion failed. Check the drill expectations.' : error.message); process.exitCode = 1 })
