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

test('reviewer returns, inspects and publishes a franchise without exposing its evidence', async ({ page, browser }) => {
  test.setTimeout(180000)
  const owner = await business(page, 5)
  const title = 'Bakery franchise ' + owner.id.slice(0,6)
  const reviewer = await browser.newPage()
  try {
    const receipt = page.waitForResponse(r => r.url().endsWith('/verification-requests') && r.status() === 201)
    await page.getByRole('button', { name: 'Send for review' }).click()
    const request = await (await receipt).json()
    await reviewer.goto('/profile')
    await signIn(reviewer, '98')
    await reviewer.goto('/review/' + request.id)
    await reviewer.getByRole('button', { name: 'Inspect sample registration' }).click()
    await reviewer.getByLabel('Reason shared with the owner').fill('Sample registration matches')
    await reviewer.getByRole('button', { name: 'Approve' }).click()
    await expect(reviewer.getByText('Decision recorded')).toBeVisible()

    await page.reload()
    await page.getByRole('link', { name: 'New opportunity' }).click()
    await page.getByRole('radio', { name: 'Franchise' }).check()
    await page.getByLabel('Opportunity title').fill(title)
    await page.getByLabel('About the opportunity').fill('One fictional bakery outlet')
    await page.getByLabel('Minimum (₹)').fill('500000')
    await page.getByLabel('Maximum (₹)').fill('600000')
    await page.getByLabel('Authorization summary').fill('Brand permits one store')
    await page.getByRole('button', { name: 'Save draft' }).click()
    await expect(page.getByText('Draft saved')).toBeVisible()
    const id = page.url().split('/').pop()!
    for (const publish of [false,true]) {
      await page.getByRole('button', { name: 'Attach sample authorization' }).click()
      await expect(page.getByText('Sample authorization attached')).toBeVisible()
      const sent = page.waitForResponse(r => r.url().endsWith('/submit') && r.status() === 200)
      await page.getByRole('button', { name: 'Submit for review' }).click()
      await validate(await sent, '/opportunities/{id}/submit', 'post')
      await expect(page.getByText(/Awaiting independent review/)).toBeVisible()
      expect((await page.request.get('/api/v1/opportunities/' + id)).status()).toBe(404)

      await reviewer.goto('/profile')
      await reviewer.getByRole('link', { name: 'Listing reviews' }).click()
      await reviewer.getByRole('link', { name: new RegExp(title) }).click()
      await expect(reviewer.getByRole('button', { name: 'Publish' })).toBeDisabled()
      await reviewer.getByRole('button', { name: 'Inspect sample authorization' }).click()
      await expect(reviewer.locator('pre')).toContainText(owner.id)
      await reviewer.getByLabel('Reason shared with the owner').fill(publish ? 'Approved scope' : 'Specify location')
      const decided = reviewer.waitForResponse(r => r.url().endsWith('/decision') && r.status() === 200)
      await reviewer.getByRole('button', { name: publish ? 'Publish' : 'Return to draft' }).click()
      await validate(await decided, '/admin/opportunities/{id}/decision', 'post')
      await expect(reviewer.getByText('Decision saved')).toBeVisible()
      await page.getByRole('button', { name: 'Refresh status' }).click()
      if (!publish) {
        await expect(page.getByText(/Specify location/)).toBeVisible()
        await page.getByRole('button', { name: 'Edit draft' }).click()
        await page.getByLabel('Authorization summary').fill('Brand permits one KPHB store')
        await page.getByRole('button', { name: 'Save draft' }).click()
        await expect(page.getByText('Draft saved')).toBeVisible()
      }
    }
    await page.getByRole('link', { name: 'View public opportunity' }).click()
    await expect(page.getByText('Brand permits one KPHB store')).toBeVisible()
    await expect(page.getByText('Approved scope')).toHaveCount(0)
    const guest = await validate(await page.request.get('/api/v1/opportunities/' + id), '/opportunities/{id}', 'get')
    expect(guest.details).not.toHaveProperty('authorizationEvidenceId')
    const feed = await page.request.get('/api/v1/opportunities?businessId=' + owner.id)
    expect((await feed.json()).items[0].id).toBe(id)
    await reviewer.goto('/review/listings')
    await reviewer.getByLabel('Listing status').selectOption('PUBLISHED')
    await expect(reviewer.getByRole('link', { name: new RegExp(title) })).toBeVisible()
    await page.goto('/owner/listings/' + id)
    await page.getByRole('button', { name: 'Close opportunity' }).click()
    await page.getByLabel('Reason for closing').fill('All outlets assigned')
    const closed = page.waitForResponse(r => r.url().endsWith('/close') && r.status() === 200)
    await page.getByRole('button', { name: 'Confirm closure' }).click()
    await validate(await closed, '/opportunities/{id}/close', 'post')
    await expect(page.getByText('Opportunity closed')).toBeVisible()
    await expect(page.getByText('All outlets assigned')).toBeVisible()
    expect((await page.request.get('/api/v1/opportunities/' + id)).status()).toBe(404)
    await reviewer.getByRole('link', { name: new RegExp(title) }).click()
    await expect(reviewer.getByText('Opportunity closed')).toBeVisible()
  } finally {
    // Hide this fixture again so discovery tests retain their original twelve offers.
    const profile = '/api/v1/businesses/' + owner.id + '/management'
    const { csrfToken } = await (await page.request.get('/api/v1/session')).json()
    const headers = { 'X-CSRF-Token': csrfToken, 'If-Match': (await page.request.get(profile)).headers().etag }
    await page.request.patch(profile, { headers, data: { name: 'Finished sample' } })
    await reviewer.close()
  }
})
