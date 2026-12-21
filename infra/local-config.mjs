import { execFileSync } from 'node:child_process'
import { randomBytes } from 'node:crypto'
import { lstatSync, readFileSync, writeFileSync } from 'node:fs'
import { createServer } from 'node:net'
import { fileURLToPath } from 'node:url'

const file = '.env.local'
const ports = ['EB_DB_PORT', 'EB_PORT', 'EB_WEB_PORT']
const fields = ['EB_LOCAL_PROJECT', ...ports, 'EB_DB_PASSWORD', 'EB_IDENTITY_KEY']
const projectPattern = /^(eb-local|eb-dev-[0-9a-f]{12})$/

function validate(config) {
  for (const field of fields) {
    if (!config[field] || /[\x00-\x1f\x7f]/.test(config[field])) {
      throw new Error(`Missing or invalid ${field}. Keep the original credentials for an existing database.`)
    }
  }
  if (!projectPattern.test(config.EB_LOCAL_PROJECT)) throw new Error('Invalid EB_LOCAL_PROJECT.')
  const key = config.EB_IDENTITY_KEY
  if (!/^[A-Za-z0-9+/]{43}=?$/.test(key) ||
      Buffer.from(key, 'base64').toString('base64').replace(/=$/, '') !== key.replace(/=$/, '')) {
    throw new Error('EB_IDENTITY_KEY must be 32 bytes encoded in Base64.')
  }
  const seen = new Set()
  for (const field of ports) {
    const port = config[field]
    if (!/^[1-9]\d{3,4}$/.test(port) || +port < 1024 || +port > 65535 || seen.has(port)) {
      throw new Error(`Check ${field}. Use three distinct ports from 1024 to 65535.`)
    }
    seen.add(port)
  }
  return config
}

// No shell evaluation, interpolation, or forwarding arbitrary settings to child processes.
export function readConfig(path = file) {
  const stat = lstatSync(path, { throwIfNoEntry: false })
  if (!stat) throw new Error('Missing .env.local. Run bash infra/setup-local.sh first.')
  if (!stat.isFile() || stat.uid !== process.getuid() || (stat.mode & 0o077)) {
    throw new Error('Use a private, regular .env.local owned by you. Check chmod 600 .env.local.')
  }
  const config = {}
  for (const line of readFileSync(path, 'utf8').split(/\r?\n/)) {
    if (!line.trim() || line.startsWith('#')) continue
    const i = line.indexOf('=')
    const name = line.slice(0, i)
    if (i < 1 || !fields.includes(name) || Object.hasOwn(config, name)) {
      throw new Error('Unknown, malformed or repeated entry in .env.local. See .env.example.')
    }
    config[name] = line.slice(i + 1)
  }
  return validate(config)
}

export function saveConfig(config, path = file) {
  validate(config)
  const data = fields.map(name => name + '=' + config[name]).join('\n') + '\n'
  writeFileSync(path, data, { flag: 'wx', mode: 0o600 })
}

export function available(port) {
  return new Promise((resolve, reject) => {
    const server = createServer()
    server.once('error', err => {
      if (['EADDRINUSE', 'EACCES'].includes(err.code)) resolve(false)
      else reject(err)
    })
    server.listen(port, '127.0.0.1', () => server.close(() => resolve(true)))
  })
}

export function docker(...args) {
  return execFileSync('docker', args, { encoding: 'utf8', stdio: ['ignore', 'pipe', 'inherit'] }).trim()
}

export function volumes() {
  return docker('volume', 'ls', '--format', '{{.Name}}').split('\n')
}

async function setup(mode) {
  if (process.argv.length > 3 || ![undefined, '--existing', '--fresh'].includes(mode)) {
    throw new Error('Usage: bash infra/setup-local.sh [--existing|--fresh]')
  }
  if (lstatSync(file, { throwIfNoEntry: false })) {
    readConfig()
    if (mode) throw new Error('Refusing to replace .env.local. Back it up before configuring a different database.')
    console.log('Keeping the existing .env.local unchanged.')
    return
  }

  docker('compose', 'version')
  const names = volumes()
  const existing = mode === '--existing'
  if (!mode && names.some(name => name.endsWith('_eb-data'))) {
    throw new Error('Found EB data. Choose --existing with the original credentials or --fresh for a separate database.')
  }
  if (existing && !names.includes('eb-local_eb-data')) {
    throw new Error('Original Compose volume eb-local_eb-data was not found. Check your Docker context.')
  }

  const config = {
    EB_LOCAL_PROJECT: existing ? 'eb-local' : 'eb-dev-' + randomBytes(6).toString('hex'),
    EB_DB_PASSWORD: existing ? process.env.EB_DB_PASSWORD : randomBytes(24).toString('hex'),
    EB_IDENTITY_KEY: existing ? process.env.EB_IDENTITY_KEY : randomBytes(32).toString('base64')
  }
  if (existing) {
    const id = docker('ps', '-aq', '--filter', 'label=com.docker.compose.project=eb-local',
      '--filter', 'label=com.docker.compose.service=db')
    if (id) {
      config.EB_DB_PORT = docker('inspect', '-f',
        '{{(index (index .HostConfig.PortBindings "5432/tcp") 0).HostPort}}', id)
    }
  }
  for (const [field, preferred] of [['EB_DB_PORT', 5433], ['EB_PORT', 8090], ['EB_WEB_PORT', 3000]]) {
    if (config[field]) continue
    let port = preferred
    while (port < preferred + 100 && !(await available(port))) port++
    if (port === preferred + 100) throw new Error(`No available port for ${field} near ${preferred}.`)
    config[field] = String(port)
  }
  saveConfig(config)
  console.log(`Saved private .env.local for ${config.EB_LOCAL_PROJECT} on database port ${config.EB_DB_PORT}.`)
  console.log('Back up this file securely. Keep the same identity key for this database.')
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  setup(process.argv[2]).catch(error => {
    console.error(error.message)
    process.exitCode = 1
  })
}
