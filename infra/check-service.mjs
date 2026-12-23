import { resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

export async function checkService(origin, timeoutMs = 10000) {
  const url = new URL(origin)
  if (!['http:', 'https:'].includes(url.protocol) || url.username || url.password || url.search || url.hash || url.pathname !== '/') {
    throw new Error('Provide an HTTP or HTTPS origin without credentials, a path, query or fragment.')
  }
  const checks = []
  for (const [name, path, valid] of [
    ['liveness', '/api/v1/health/live', data => data.status === 'UP'],
    ['readiness', '/api/v1/health/ready', data => data.status === 'UP'],
    ['discovery', '/api/v1/opportunities?limit=1', data => Array.isArray(data.items) && data.items.length <= 1 &&
      Number.isInteger(data.total) && data.total >= 0 && (data.total === 0 ? data.items.length === 0 : data.items.length === 1) &&
      data.items.every(item => typeof item.id === 'string' && typeof item.title === 'string')],
  ]) {
    const started = performance.now()
    let status, problem
    try {
      const response = await fetch(new URL(path, url), { redirect: 'error',
        headers: { Accept: 'application/json' }, signal: AbortSignal.timeout(timeoutMs) })
      status = response.status
      if (status !== 200) { problem = 'HTTP_STATUS'; await response.body?.cancel() }
      else if (!response.headers.get('content-type')?.includes('application/json')) {
        problem = 'CONTENT_TYPE'; await response.body?.cancel()
      } else if (!valid(await response.json())) problem = 'RESPONSE_SHAPE'
    } catch (error) {
      problem = error.name === 'TimeoutError' ? 'TIMEOUT' : 'REQUEST_FAILED'
    }
    checks.push({ name, ok: !problem, status, problem, elapsedMs: Math.round(performance.now() - started) })
  }
  return { checkedAt: new Date().toISOString(), ok: checks.every(check => check.ok), checks }
}
if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  if (process.argv.length !== 3) {
    console.error('Usage: node infra/check-service.mjs http://127.0.0.1:3000')
    process.exitCode = 1
  } else {
    checkService(process.argv[2]).then(report => {
      console.log(JSON.stringify(report, null, 2))
      if (!report.ok) process.exitCode = 1
    }).catch(() => { console.error('Invalid service origin. Use an HTTP or HTTPS origin only.'); process.exitCode = 1 })
  }
}
