import { expect, test } from '@playwright/test'
import { existsSync } from 'node:fs'
import { preview } from 'vite'

test('built marketplace loads first-party assets and listings under its browser policy', async ({ page, baseURL }) => {
  test.skip(!process.env.CI && !existsSync('dist/index.html'), 'Run npm run build for the release check.')
  const server = await preview({
    preview: { host: '127.0.0.1', port: 0, proxy: { '/api': baseURL! } },
  })
  try {
    const address = server.httpServer.address()
    if (!address || typeof address === 'string') throw new Error('Expected a TCP preview server')
    const origin = 'http://127.0.0.1:' + address.port
    const thirdParty: string[] = []
    const scripts = new Set<string>()
    page.on('request', req => {
      if (req.resourceType() === 'script') scripts.add(req.url())
      if (new URL(req.url()).origin !== origin) thirdParty.push(req.resourceType())
    })
    await page.addInitScript(() => {
      document.addEventListener('securitypolicyviolation', event => {
        document.documentElement.dataset.violation = event.effectiveDirective
      })
    })
    const response = await page.goto(origin)
    const headers = response!.headers()
    expect(headers['content-security-policy']).toContain("frame-ancestors 'none'")
    expect(headers['x-frame-options']).toBe('DENY')
    expect(headers['x-content-type-options']).toBe('nosniff')
    expect(headers['referrer-policy']).toBe('no-referrer')
    expect(headers['permissions-policy']).toContain('geolocation=()')
    const policy = await page.locator('meta[http-equiv="Content-Security-Policy"]').getAttribute('content')
    for (const directive of ["default-src 'none'", "script-src 'self'", "connect-src 'self'", "base-uri 'none'"]) {
      expect(policy?.split('; ')).toContain(directive)
    }
    await expect(page.getByRole('article')).toHaveCount(6)
    const initialScripts = scripts.size
    await page.getByRole('article').first().getByRole('link').click()
    await expect(page).toHaveURL(/\/opportunities\//)
    await expect(page.getByRole('article').getByRole('heading', { level: 1 })).toBeVisible()
    expect(scripts.size).toBeGreaterThan(initialScripts)
    await page.evaluate(async () => { await document.fonts.ready })
    expect(await page.locator('html').getAttribute('data-violation')).toBeNull()
    // Interrupt the first account module download, then retry on the same URL.
    await page.route('**/assets/*.js', route => route.abort())
    await page.getByRole('link', { name: 'Sign in', exact: true }).click()
    await expect(page).toHaveURL(/\/sign-in$/)
    const retry = page.getByRole('alert').getByRole('button', { name: 'Try again' })
    await expect(retry).toBeVisible()
    await page.unroute('**/assets/*.js')
    await retry.click()
    await expect(page.getByLabel('Last two digits')).toBeVisible()
    expect(await page.locator('html').getAttribute('data-violation')).toBeNull()
    expect(thirdParty).toEqual([])
  } finally {
    await server.close()
  }
})
