import { expect, test } from '@playwright/test'
import { spec, validate } from './openapi'

test.use({ trace: 'off' })

test('public HTTP responses match the versioned OpenAPI schemas', async ({ request }) => {
  const cases = [
    ['/health/live', '', 200],
    ['/health/ready', '', 200],
    ['/opportunities', '?limit=50', 200],
    ['/opportunities', '?q=baris&sort=RELEVANCE&limit=1', 200],
    ['/opportunities', '?sort=RELEVANCE', 422],
    ['/opportunities', '?localityId=10000000-0000-4000-8000-000000000001&localityId=10000000-0000-4000-8000-000000000002', 200],
    ['/opportunities', '?cursor=broken', 400],
    ['/opportunities', '?type=JOB&minPayPaise=10', 422],
    ['/localities', '', 200],
    ['/businesses/{id}', '20000000-0000-4000-8000-000000000001', 200],
    ['/opportunities/{id}', '30000000-0000-4000-8000-000000000001', 200],
    ['/opportunities/{id}', '30000000-0000-4000-8000-000000000002', 200],
    ['/opportunities/{id}', '30000000-0000-4000-8000-000000000003', 200],
    ['/opportunities/{id}', '00000000-0000-4000-8000-000000000000', 404],
  ] as const
  for (const [path, argument, status] of cases) {
    const url = path.includes('{id}') ? path.replace('{id}', argument) : path + argument
    const response = await request.get(spec.servers[0].url + url)
    expect(response.status(), url).toBe(status)
    await validate(response, path, 'get')
  }
})

test.describe('account contracts', () => {

  test('session, code exchange and self-service profile match OpenAPI', async ({ request }) => {
    const api = spec.servers[0].url
    const guest = await validate(await request.get(api + '/session'), '/session', 'get')
    const headers = { 'X-CSRF-Token': guest.csrfToken }
    const digits = String((Number(process.env.EB_TEST_SUFFIX || '88') + 2) % 100).padStart(2, '0')
    const receipt = await request.post(api + '/auth/otp/challenges', {
      headers, data: { phone: '+120255501' + digits },
    })
    expect(receipt.status()).toBe(202)
    const { challengeId } = await validate(receipt, '/auth/otp/challenges', 'post')
    const delivery = await request.post(api + '/local/inbox', { headers, data: { challengeId } })
    const { code } = await delivery.json()
    const result = await request.post(api + '/auth/otp/verify', { headers, data: { challengeId, code } })
    expect(result.status()).toBe(200)
    const user = await validate(result, '/auth/otp/verify', 'post')
    const profile = await request.get(api + '/me')
    expect(profile.status()).toBe(200)
    await validate(profile, '/me', 'get')
    const changes = await request.patch(api + '/me', {
      headers: { 'X-CSRF-Token': user.csrfToken, 'If-Match': profile.headers().etag },
      data: { displayName: 'Contract sample' },
    })
    expect(changes.status()).toBe(200)
    await validate(changes, '/me', 'patch')
    const logout = await request.delete(api + '/session', { headers: { 'X-CSRF-Token': user.csrfToken } })
    expect(logout.status()).toBe(204)
  })
})
