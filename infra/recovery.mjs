import { spawn, execFileSync } from 'node:child_process'
import { createHash, randomBytes } from 'node:crypto'
import { createReadStream, closeSync, mkdirSync, openSync, readFileSync, renameSync, statSync, writeFileSync } from 'node:fs'
import { resolve, join } from 'node:path'
import { fileURLToPath } from 'node:url'
import { setTimeout as delay } from 'node:timers/promises'
import { readConfig } from './local-config.mjs'

process.umask(0o077)
const image = 'postgres:17-alpine'
function docker(args, input, env = process.env) {
  // PostgreSQL errors can include private row contents. Keep them out of logs.
  try { return execFileSync('docker', args, { input, env, encoding: 'utf8', stdio: ['pipe', 'pipe', 'pipe'] }).trim() }
  catch { throw new Error(`Docker ${args[0]} failed. Check Docker and the selected database privately.`) }
}
export function sql(container, statement) {
  return docker(['exec', '-i', container, 'psql', '-X', '-qAt', '-v', 'ON_ERROR_STOP=1', '-U', 'eb', '-d', 'eb'], statement)
}
function transfer(args, file, writing) {
  return new Promise((resolve, reject) => {
    const fd = openSync(file, writing ? 'wx' : 'r', 0o600)
    const child = spawn('docker', args, { stdio: writing ? ['ignore', fd, 'pipe'] : [fd, 'ignore', 'pipe'] })
    child.stderr.resume()
    child.once('error', reject)
    child.once('close', code => code === 0 ? resolve() : reject(new Error('Database archive transfer failed.')))
    closeSync(fd)
  })
}
async function digest(file) {
  const hash = createHash('sha256')
  for await (const chunk of createReadStream(file)) hash.update(chunk)
  return hash.digest('hex')
}
function localDatabase(container) {
  if (sql(container, "SELECT to_regclass('public.local_sample_object') IS NOT NULL") !== 't') {
    throw new Error('This recovery tool supports the local database evidence adapter only.')
  }
}
export async function backup(container, destination) {
  localDatabase(container)
  if (sql(container, "SELECT current_setting('server_version_num')::int / 10000") !== '17') {
    throw new Error('This backup format currently supports PostgreSQL 17 only.')
  }
  const started = new Date().toISOString()
  mkdirSync(destination, { mode: 0o700 }) // Never overwrite a previous backup.
  const partial = join(destination, 'database.partial')
  await transfer(['exec', container, 'pg_dump', '-U', 'eb', '-d', 'eb', '-Fc', '--no-owner', '--no-acl'], partial, true)
  const sha256 = await digest(partial)
  renameSync(partial, join(destination, 'database.dump'))
  writeFileSync(join(destination, 'manifest.json'), JSON.stringify({
    format: 1, adapter: 'local-postgres', postgresMajor: 17, started,
    finished: new Date().toISOString(), bytes: statSync(join(destination, 'database.dump')).size, sha256,
  }, null, 2) + '\n', { flag: 'wx', mode: 0o600 })
}
export async function temporaryDatabase(action, { connect = false } = {}) {
  const name = 'eb-recovery-' + randomBytes(8).toString('hex')
  let created = false
  const password = randomBytes(24).toString('hex')
  try {
    docker(['run', '--detach', '--name', name,
      ...(connect ? ['--publish', '127.0.0.1::5432', '-e', 'POSTGRES_PASSWORD'] : ['--network', 'none', '-e', 'POSTGRES_HOST_AUTH_METHOD=trust']),
      '--tmpfs', '/var/lib/postgresql/data', '-e', 'POSTGRES_USER=eb', '-e', 'POSTGRES_DB=eb',
      '-e', 'POSTGRES_INITDB_ARGS=--encoding=UTF8 --locale=C.UTF-8', image], undefined, { ...process.env, POSTGRES_PASSWORD: password })
    created = true
    for (let i = 0; i < 60; i++) {
      let ready = false
      try {
        docker(['exec', name, 'pg_isready', '-q', '-h', '127.0.0.1', '-U', 'eb', '-d', 'eb'])
        ready = true
      } catch { /* The entrypoint starts a socket-only initialization server first. */ }
      if (ready) {
        const address = connect ? docker(['port', name, '5432/tcp']) : undefined
        if (connect && !/^127\.0\.0\.1:[0-9]+$/.test(address)) throw new Error('Expected a loopback database port.')
        return await action(name, connect ? { url: 'jdbc:postgresql://' + address + '/eb', password } : undefined)
      }
      await delay(1000)
    }
    throw new Error('Temporary PostgreSQL did not become ready.')
  } finally {
    if (created) docker(['rm', '-f', '-v', name])
  }
}
export function verifyEvidence(container) {
  localDatabase(container)
  const invalid = sql(container, `SELECT count(*) FROM private_file f FULL JOIN local_sample_object o USING (object_key)
    WHERE f.id IS NULL OR (f.status = 'CLEARED' AND
      (o.content IS NULL OR octet_length(o.content) <> f.size_bytes OR sha256(o.content) <> f.sha256))
      OR (f.status = 'PURGED' AND o.content IS NOT NULL)`)
  if (invalid !== '0') throw new Error('Restored evidence has missing, altered or unexpectedly retained content.')
}
export async function restoreCheck(directory, { onRestored, connect = false } = {}) {
  const began = Date.now()
  const manifest = JSON.parse(readFileSync(join(directory, 'manifest.json'), 'utf8'))
  const archive = join(directory, 'database.dump')
  if (manifest.format !== 1 || manifest.adapter !== 'local-postgres' || manifest.postgresMajor !== 17 ||
      !Number.isFinite(Date.parse(manifest.started)) || manifest.bytes !== statSync(archive).size ||
      manifest.sha256 !== await digest(archive)) throw new Error('Backup manifest or archive integrity check failed.')
  return temporaryDatabase(async (container, connection) => {
    await transfer(['exec', '-i', container, 'pg_restore', '-U', 'eb', '-d', 'eb',
      '--exit-on-error', '--single-transaction', '--no-owner', '--no-acl'], archive, false)
    verifyEvidence(container)
    const tables = sql(container, `SELECT tablename FROM pg_tables WHERE schemaname='public' ORDER BY tablename`).split('\n')
    const rows = {}
    for (const table of tables) {
      const quoted = '"' + table.replaceAll('"', '""') + '"'
      rows[table] = Number(sql(container, 'SELECT count(*) FROM public.' + quoted))
    }
    const application = onRestored ? await onRestored(connection, container) : undefined
    return { application, checkedAt: new Date().toISOString(), restoreSeconds: (Date.now() - began) / 1000,
      backupAgeSeconds: Math.max(0, (began - Date.parse(manifest.started)) / 1000),
      evidenceVerified: true, rows }
  }, { connect })
}
export function sourceContainer() {
  const config = readConfig()
  const container = docker(['compose', '-p', config.EB_LOCAL_PROJECT, '-f', 'infra/compose.yml',
    'ps', '-q', 'db'], undefined, { ...process.env, EB_DB_PASSWORD: config.EB_DB_PASSWORD, EB_DB_PORT: config.EB_DB_PORT })
  if (!container) throw new Error('Start the configured local database before backing up.')
  return container
}
async function main() {
  const [command, directory, ...extra] = process.argv.slice(2)
  if (!directory || extra.length || !['backup', 'check'].includes(command)) {
    throw new Error('Usage: node infra/recovery.mjs backup|check BACKUP_DIRECTORY')
  }
  if (command === 'backup') {
    const container = sourceContainer()
    await backup(container, resolve(directory))
    console.log('Backup complete. Keep the original identity key in a separate secure backup.')
  } else console.log(JSON.stringify(await restoreCheck(resolve(directory)), null, 2))
}
if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  main().catch(error => { console.error(error.message); process.exitCode = 1 })
}
