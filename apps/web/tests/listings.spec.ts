import { expect, test, type Page } from '@playwright/test'
import { signIn } from './signIn'
import { validate } from './openapi'

test.use({ trace: 'off' })

async function business(page: Page, offset: number) {
  const suffix = String((Number(process.env.EB_TEST_SUFFIX || '88') + offset) % 100).padStart(2, '0')
  await page.goto('/profile')
  await signIn(page, suffix)
  const { csrfToken } = await (await page.request.get('/api/v1/session')).json()
  const created = await page.request.post('/api/v1/businesses', { headers: { 'X-CSRF-Token': csrfToken },
    data: { name: 'Fictional bakery ' + suffix, category: 'Bakery', description: 'Sample baked goods',
      localityId: '10000000-0000-4000-8000-000000000001' } })
  expect(created.status()).toBe(201)
  const owner = await created.json()
  await page.goto('/owner/' + owner.id)
  return owner
}

test('owner drafts, previews and edits all three categories privately on mobile', async ({ page }) => {
  test.setTimeout(120000)
  await page.setViewportSize({ width: 360, height: 800 })
  await business(page, 4)
  for (const type of ['Job','Partnership','Franchise']) {
    await page.getByRole('link', { name: 'New opportunity' }).click()
    await page.getByRole('radio', { name: type }).check()
    await page.getByLabel('Opportunity title').fill('Test ' + type)
    await page.getByLabel('About the opportunity').fill('Fictional sample')
    await page.getByLabel('Minimum (₹)').fill(type === 'Job' ? '1200.45' : '0')
    await page.getByLabel('Maximum (₹)').fill('2500.99')
    if (type === 'Job') await page.getByLabel('Working hours').fill('Early mornings')
    if (type === 'Partnership') await page.getByLabel('Working role').fill('Baker')
    if (type === 'Franchise') await page.getByLabel('Authorization summary').fill('One outlet')
    const creation = page.waitForResponse(r => r.url().endsWith('/opportunities') && r.status() === 201)
    await page.getByRole('button', { name: 'Save draft' }).click()
    const item = await validate(await creation, '/businesses/{id}/opportunities', 'post')
    await expect(page.getByText('Draft saved')).toBeVisible()
    expect((await page.request.get('/api/v1/opportunities/' + item.id)).status()).toBe(404)
    await page.reload()
    await expect(page.getByRole('heading', { name: 'Test ' + type })).toBeVisible()
    expect(await page.evaluate(() => document.body.scrollWidth)).toBeLessThanOrEqual(360)
    await page.getByRole('button', { name: 'Edit draft' }).click()
    await expect(page.getByRole('radio')).toHaveCount(0)
    await expect(page.getByLabel('Minimum (₹)')).toHaveValue(type === 'Job' ? '1200.45' : '0.00')
    await page.getByLabel('Opportunity title').fill('Edited ' + type)
    await page.getByRole('button', { name: 'Save draft' }).click()
    await expect(page.getByRole('heading', { name: 'Edited ' + type })).toBeVisible()
    await page.getByRole('link', { name: 'Manage opportunities' }).click()
    await expect(page.getByRole('link', { name: new RegExp('Edited ' + type) })).toBeVisible()
  }
})
