import { test } from 'node:test'
import assert from 'node:assert/strict'
import { createServer } from 'node:http'
import { checkService } from './check-service.mjs'

async function withServer(handler, action) {
  const server = createServer(handler)
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve))
  try { await action('http://127.0.0.1:' + server.address().port) }
  finally { server.closeAllConnections(); await new Promise(resolve => server.close(resolve)) }
}
test('healthy discovery including an empty marketplace is available', async () => {
  for (const feed of [{ items: [], total: 0 }, { items: [{ id: 'sample', title: 'Sample listing' }], total: 1 }]) {
    await withServer((req, res) => {
      assert.equal(req.method, 'GET')
      assert.equal(req.headers.cookie, undefined)
      res.setHeader('Content-Type', 'application/json')
      res.end(JSON.stringify(req.url.includes('opportunities') ? feed : { status: 'UP' }))
    }, async origin => { assert.equal((await checkService(origin)).ok, true) })
  }
})
test('database unavailability and invalid public responses fail without logging response contents', async () => {
  await withServer((req, res) => {
    res.setHeader('Content-Type', 'application/json')
    if (req.url.endsWith('ready')) { res.statusCode = 503; res.end('{"secret":"private"}') }
    else if (req.url.endsWith('live')) res.end('{"status":"UP"}')
    else res.end('{"items":[],"total":4,"secret":"private"}')
  }, async origin => {
    const report = await checkService(origin)
    assert.equal(report.ok, false)
    assert.deepEqual(report.checks.map(c => c.ok), [true, false, false])
    assert.equal(report.checks[1].problem, 'HTTP_STATUS')
    assert.equal(report.checks[2].problem, 'RESPONSE_SHAPE')
    assert.ok(!JSON.stringify(report).includes('private'))
  })
})
test('HTML fallback, redirects and timeouts are failures', async () => {
  await withServer((req, res) => {
    if (req.url.endsWith('live')) { res.setHeader('Content-Type', 'text/html'); res.end('<html>app fallback</html>') }
    else if (req.url.endsWith('ready')) { res.writeHead(302, { Location: '/login' }); res.end() }
    // Discovery deliberately never responds.
  }, async origin => {
    const report = await checkService(origin, 200)
    assert.equal(report.ok, false)
    assert.deepEqual(report.checks.map(c => c.problem), ['CONTENT_TYPE', 'REQUEST_FAILED', 'TIMEOUT'])
  })
  await assert.rejects(checkService('https://name:password@example.com'), /origin/)
})
