import assert from 'node:assert/strict'
import { performance } from 'node:perf_hooks'

const port = Number(process.argv[2])
const seconds = Number(process.argv[3])
assert(Number.isInteger(port) && port > 0 && port <= 65535)
assert(Number.isInteger(seconds) && seconds >= 1 && seconds <= 600)
const api = 'http://127.0.0.1:' + port + '/api/v1/'
const clients = 20

// Only used against the disposable local-profile API started by benchmark.sh.
async function request(session, path, method = 'GET', body, timeout = 60000) {
  const headers = {}
  if (session.cookie) headers.Cookie = session.cookie
  if (method !== 'GET') headers['X-CSRF-Token'] = session.csrf
  if (body) headers['Content-Type'] = 'application/json'
  const response = await fetch(api + path, {
    method, headers, body: JSON.stringify(body), redirect: 'error', signal: AbortSignal.timeout(timeout),
  })
  const result = await response.text()
  if (!response.ok) throw new Error('HTTP ' + response.status)
  const cookie = response.headers.get('set-cookie')
  if (cookie) session.cookie = cookie.split(';')[0]
  return result ? JSON.parse(result) : null
}

async function signIn(i) {
  const session = {}
  const guest = await request(session, 'session')
  assert.equal(guest.deliveryMode, 'LOCAL')
  session.csrf = guest.csrfToken
  const { challengeId } = await request(session, 'auth/otp/challenges', 'POST', { phone: '+120255501' + (10 + i) })
  const { code } = await request(session, 'local/inbox', 'POST', { challengeId })
  const user = await request(session, 'auth/otp/verify', 'POST', { challengeId, code })
  assert.deepEqual(user.user.roles, ['SEEKER'])
  session.csrf = user.csrfToken
  return session
}

const feed = 'opportunities?limit=6'
const kphb = '10000000-0000-4000-8000-000000000001'
const routes = [
  ['browse', feed, 'GET', 300],
  ['ranked', feed + '&q=baris&sort=RELEVANCE', 'GET', 50],
  ['localJobs', feed + '&type=JOB&localityId=' + kphb, 'GET'],
  ['detail', 'opportunities/', 'GET'],
  ['toggle', 'me/saved-opportunities/', 'PUT'],
]
const samples = { reads: [], writes: [] }
const failures = new Map()
let failed = 0
const initial = await request({}, feed)
assert.equal(initial.total, 300, 'Expected the disposable Q03 fixture')
assert(initial.items.every(item => item.business.sample))

async function run(client, index, measure) {
  const [name, path, verb, total] = routes[index % routes.length]
  const write = verb !== 'GET'
  const method = write && client.saved ? 'DELETE' : verb
  const start = performance.now()
  try {
    const result = await request(client, path.endsWith('/') ? path + client.listing : path,
      method, undefined, measure ? 12000 : 60000)
    if (write) {
      assert.equal(result, null)
      client.saved = !client.saved
    } else if (name === 'detail') {
      assert.equal(result.id, client.listing)
    } else {
      assert.equal(result.items.length, 6)
      if (total !== undefined) assert.equal(result.total, total)
      if (name === 'ranked') assert.equal(result.items[0].title, 'Part-time Barista')
      if (name === 'localJobs') assert(result.items.every(item => item.type === 'JOB' && item.locality.id === kphb))
    }
  } catch (error) {
    if (!measure) throw error
    failed++
    const reason = name + ' ' + (error.message.startsWith('HTTP ') ? error.message : error.name)
    failures.set(reason, (failures.get(reason) ?? 0) + 1)
  } finally {
    if (measure) {
      const elapsed = performance.now() - start
      samples[write ? 'writes' : 'reads'].push(elapsed)
      const bucket = write ? method : name
      samples[bucket] ??= []
      samples[bucket].push(elapsed)
    }
  }
}

// Keep OTP and startup outside the measured window. Warm all request shapes first.
const users = await Promise.all(Array.from({ length: clients }, async (_, i) => ({
  ...await signIn(i), listing: '30000000-0000-4000-8000-' + String(i % 12 + 1).padStart(12, '0'),
})))
for (let i = 0; i < routes.length; i++) await run(users[0], i, false)
await run(users[0], 4, false)
console.log('Starting measured requests with ' + clients + ' clients for ' + seconds + 's')
const start = performance.now()
await Promise.all(users.map(async (user, i) => {
  while (performance.now() - start < seconds * 1000) await run(user, i++, true)
}))
const duration = (performance.now() - start) / 1000
const count = samples.reads.length + samples.writes.length
const summary = { clients, seconds, elapsed: +duration.toFixed(2), count, failed,
  errorPercent: +(100 * failed / count).toFixed(3), requestsPerSecond: +(count / duration).toFixed(2), errors: Object.fromEntries(failures) }
for (const [name, times] of Object.entries(samples)) {
  times.sort((a, b) => a - b)
  const percentile = p => times.length ? +times[Math.ceil(times.length * p) - 1].toFixed(2) : null
  summary[name] = { count: times.length, p50ms: percentile(0.50), p95ms: percentile(0.95) }
}
if (seconds === 600) {
  summary.withinBudget = failed === 0 && samples.reads.length > 0 && samples.writes.length > 0
    && summary.reads.p95ms <= 500 && summary.writes.p95ms <= 1000
}
console.log(JSON.stringify(summary, null, 2))
if (failed || !samples.reads.length || !samples.writes.length) process.exitCode = 1
