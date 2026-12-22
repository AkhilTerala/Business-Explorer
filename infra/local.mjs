import { execFileSync, spawn } from 'node:child_process'
import { once } from 'node:events'
import { copyFileSync, mkdtempSync, readdirSync, rmSync, statSync } from 'node:fs'
import { createConnection, createServer } from 'node:net'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { setTimeout as delay } from 'node:timers/promises'
import { available, readConfig, volumes } from './local-config.mjs'

// Keep the control socket private and relative to this checkout, even in long paths.
process.umask(0o077)
const socketPath = '.eb-local.sock'
const jar = 'apps/api/target/eb-api-0.1.0-SNAPSHOT.jar'
const vite = 'apps/web/node_modules/vite/bin/vite.js'
const baseEnv = Object.fromEntries(Object.entries(process.env).filter(
  ([key]) => !/^(EB_|SPRING_|COMPOSE_|POSTGRES_)/.test(key)
))

function compose(config, ...args) {
  return execFileSync('docker', ['compose', '-p', config.EB_LOCAL_PROJECT, '-f', 'infra/compose.yml', ...args], {
    env: { ...baseEnv, EB_DB_PASSWORD: config.EB_DB_PASSWORD, EB_DB_PORT: config.EB_DB_PORT },
    stdio: ['ignore', 'pipe', 'inherit'], encoding: 'utf8'
  }).trim()
}

function modified(path) {
  return statSync(path, { throwIfNoEntry: false })?.mtimeMs ?? 0
}

function prepare() {
  const version = execFileSync('java', ['--version'], { env: baseEnv, encoding: 'utf8' })
  if (Number(version.match(/^\S+ (\d+)/)?.[1] ?? 0) < 21) {
    throw new Error('EB requires Java 21 or later. Check java --version and mvn --version.')
  }

  const built = modified(jar)
  const sources = 'apps/api/src/main'
  if (!built || modified('apps/api/pom.xml') > built || modified(sources) > built ||
      readdirSync(sources, { recursive: true }).some(path => modified(sources + '/' + path) > built)) {
    console.log('Packaging the API. Use bash infra/verify-api.sh for the full test suite.')
    execFileSync('mvn', ['-B', '-ntp', '-f', 'apps/api/pom.xml', '-DskipTests', 'clean', 'package'],
      { env: baseEnv, stdio: 'inherit' })
  }
  const installed = modified('apps/web/node_modules/.package-lock.json')
  if (!modified(vite) || ['package.json', 'package-lock.json'].some(name => modified('apps/web/' + name) > installed)) {
    console.log('Installing locked frontend dependencies.')
    execFileSync('npm', ['--prefix', 'apps/web', 'ci'], { env: baseEnv, stdio: 'inherit' })
  }
}

async function ready(origin, name, signal) {
  const deadline = Date.now() + 300_000
  while (Date.now() < deadline) {
    signal.throwIfAborted()
    try {
      const response = await fetch(origin + '/api/v1/localities', {
        signal: AbortSignal.any([signal, AbortSignal.timeout(5000)])
      })
      if (response.ok && Array.isArray((await response.json()).items)) return
    } catch {
      signal.throwIfAborted()
    }
    await delay(750, undefined, { signal })
  }
  throw new Error(`${name} did not respond at ${origin}. Check the startup log above.`)
}

async function start() {
  const config = readConfig()
  const controller = new AbortController()
  const { signal } = controller
  const stop = () => controller.abort()
  const children = []
  const waiters = new Set()
  let stopDb = false
  let runtime

  // The launcher owns its children. Never signal a PID read from a file or a port.
  function launch(name, executable, args, env) {
    signal.throwIfAborted()
    const child = spawn(executable, args, { env, stdio: ['ignore', 'inherit', 'inherit'] })
    children.push(child)
    child.on('error', error => controller.abort(error))
    child.on('exit', (code, reason) => controller.abort(new Error(
      `${name} stopped (${reason ?? code}). Check the startup log above.`
    )))
  }

  const control = createServer(socket => {
    socket.on('error', () => socket.destroy())
    socket.setTimeout(3000, () => socket.destroy())
    socket.once('data', command => {
      if (command.toString() !== 'stop') return socket.destroy()
      socket.setTimeout(0)
      waiters.add(socket)
      stop()
    })
  })
  control.listen(socketPath)
  await once(control, 'listening')
  process.on('SIGINT', stop)
  process.on('SIGTERM', stop)
  process.on('SIGHUP', stop)
  try {
    const api = 'http://127.0.0.1:' + config.EB_PORT
    const web = 'http://127.0.0.1:' + config.EB_WEB_PORT
    for (const key of ['EB_PORT', 'EB_WEB_PORT']) {
      if (!await available(+config[key])) {
        throw new Error(`Port ${config[key]} is busy. Stop that service or change ${key} in .env.local.`)
      }
    }
    if (config.EB_LOCAL_PROJECT === 'eb-local' && !volumes().includes('eb-local_eb-data')) {
      throw new Error('Original database volume missing. Check your Docker context before restarting.')
    }
    prepare()
    const db = (...args) => compose(config, ...args)
    const running = db('ps', '--status', 'running', '-q', 'db')
    if (!running && !await available(+config.EB_DB_PORT)) {
      throw new Error(`Database port ${config.EB_DB_PORT} is busy. Check Docker and .env.local.`)
    }
    stopDb = !running
    db('up', '-d', '--wait', '--no-recreate', 'db')
    const address = db('port', 'db', '5432')
    if (address !== '127.0.0.1:' + config.EB_DB_PORT) {
      throw new Error(`Docker published ${address}. Check EB_DB_PORT in .env.local.`)
    }
    // Spring Boot reads classes on demand, even after Maven cleans target/.
    runtime = mkdtempSync(join(tmpdir(), 'eb-api-'))
    const runningJar = join(runtime, 'api.jar')
    copyFileSync(jar, runningJar)
    launch('API', 'java', ['-jar', runningJar, '--spring.profiles.active=local', '--server.address=127.0.0.1'], {
      ...baseEnv, EB_PORT: config.EB_PORT, EB_DB_USER: 'eb', EB_DB_URL: 'jdbc:postgresql://' + address + '/eb',
      EB_DB_PASSWORD: config.EB_DB_PASSWORD, EB_IDENTITY_KEY: config.EB_IDENTITY_KEY
    })
    await ready(api, 'API', signal)
    launch('Web', process.execPath, [vite, 'apps/web', '--host', '127.0.0.1', '--port', config.EB_WEB_PORT, '--strictPort'],
      { ...baseEnv, EB_API_ORIGIN: api })
    await ready(web, 'Web proxy', signal)
    console.log(`EB is ready at ${web} (API ${api}). Press Ctrl+C or run bash infra/stop-local.sh.`)
    if (!signal.aborted) await once(signal, 'abort')
  } catch (error) {
    if (!signal.aborted) throw error
  } finally {
    for (const child of children.reverse()) {
      if (!child.pid || child.exitCode !== null || child.signalCode !== null) continue
      const exited = once(child, 'exit')
      child.kill('SIGTERM')
      const timeout = setTimeout(() => child.kill('SIGKILL'), 20_000)
      await exited
      clearTimeout(timeout)
    }
    try {
      if (runtime) rmSync(runtime, { recursive: true, force: true })
      if (stopDb) compose(config, 'stop', 'db')
      for (const socket of waiters) socket.end('stopped')
    } finally {
      control.close()
      for (const socket of waiters) if (!socket.writableEnded) socket.destroy()
    }
  }
  if (signal.reason && signal.reason.name !== 'AbortError') throw signal.reason
}

async function stop() {
  const socket = createConnection(socketPath)
  try {
    await once(socket, 'connect')
    socket.write('stop')
    let reply = ''
    for await (const chunk of socket) reply += chunk
    if (reply !== 'stopped') throw new Error('Shutdown was not confirmed. Check the launcher terminal.')
    console.log('EB stopped. Local data is preserved.')
  } catch (error) {
    if (error.code === 'ECONNREFUSED') {
      throw new Error('Stale .eb-local.sock. Check for an existing launcher before moving the socket aside.')
    }
    if (error.code !== 'ENOENT') throw error
    console.log('No EB launcher is running in this checkout.')
  }
}

try {
  if (process.argv[2] === 'stop') await stop()
  else if (process.argv[2] === 'start') await start()
  else throw new Error('Expected start or stop.')
} catch (error) {
  if (error.code === 'EADDRINUSE') console.error('EB is already running or .eb-local.sock is in use.')
  else if (error.code === 'ENOENT' && error.path) console.error('Required command not found:', error.path)
  else console.error(error.message)
  process.exitCode = 1
}
