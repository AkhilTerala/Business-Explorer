import { expect, test, type Page } from '@playwright/test'
import { validate } from './openapi'
import { signIn } from './signIn'

test.use({ trace: 'off' })

async function openRequest(page: Page, name: string) {
  await page.getByRole('link', { name: new RegExp(name) }).first().click()
  await page.getByRole('button', { name: 'Inspect sample registration' }).click()
  await expect(page.locator('pre')).toContainText('EB SAMPLE REGISTRATION')
}

test('a separate reviewer requests a correction, then approves the updated public profile', async ({ page, browser }) => {
  test.setTimeout(90000)
  const suffix = String((Number(process.env.EB_TEST_SUFFIX || '88') + 3) % 100).padStart(2, '0')
  const name = 'Sample Garden Bakery ' + suffix
  await page.setViewportSize({ width: 320, height: 800 })
  await page.goto('/profile')
  await signIn(page, suffix)
  await expect(page.getByRole('link', { name: 'Verification requests' })).toHaveCount(0)
  await page.getByRole('link', { name: 'My businesses' }).click()
  await page.getByRole('link', { name: 'Register a business' }).click()
  await page.getByLabel('Business name').fill(name)
  await page.getByLabel('Business category').fill('Bakery')
  await page.getByLabel('Locality').selectOption({ label: 'KPHB' })
  await page.getByLabel('What does your business do?').fill('We bake sourdough every morning.')
  const creation = page.waitForResponse(r => r.url().endsWith('/api/v1/businesses') && r.status() === 201)
  await page.getByRole('button', { name: 'Create profile' }).click()
  await validate(await creation, '/businesses', 'post')
  await expect(page.getByRole('heading', { name })).toBeVisible()
  const id = page.url().split('/').pop()
  await validate(await page.request.get('/api/v1/me/businesses'), '/me/businesses', 'get')
  await validate(await page.request.get('/api/v1/businesses/' + id + '/management'), '/businesses/{id}/management', 'get')
  const evidence = page.waitForResponse(r => r.url().endsWith('/evidence') && r.status() === 201)
  const submission = page.waitForResponse(r => r.url().endsWith('/verification-requests') && r.status() === 201)
  await page.getByRole('button', { name: 'Send for review' }).click()
  await validate(await evidence, '/businesses/{id}/evidence', 'post')
  const receipt = await validate(await submission, '/businesses/{id}/verification-requests', 'post')
  await expect(page.getByText(/Request received/)).toBeVisible()
  await expect(page.getByRole('button', { name: 'Edit profile' })).toHaveCount(0)
  expect(await page.evaluate(() => document.body.scrollWidth)).toBeLessThanOrEqual(320)
  expect((await page.request.get('/api/v1/businesses/' + id)).status()).toBe(404)

  const reviewer = await browser.newPage()
  try {
    await reviewer.goto('/profile')
    await signIn(reviewer, '98')
    await reviewer.getByRole('link', { name: 'Verification requests' }).click()
    await validate(await reviewer.request.get('/api/v1/admin/verification-requests'), '/admin/verification-requests', 'get')
    await validate(await reviewer.request.get('/api/v1/admin/verification-requests/' + receipt.id),
      '/admin/verification-requests/{id}', 'get')
    await openRequest(reviewer, name)
    await expect(reviewer.locator('pre')).toContainText(id!)
    await reviewer.getByLabel('Reason shared with the owner').fill('Please clarify the bakery name.')
    const decision = reviewer.waitForResponse(r => r.url().endsWith('/decision') && r.status() === 200)
    await reviewer.getByRole('button', { name: 'Request changes' }).click()
    await validate(await decision, '/admin/verification-requests/{id}/decision', 'post')
    await expect(reviewer.getByText('Decision recorded')).toBeVisible()

    await page.getByRole('button', { name: 'Refresh status' }).click()
    await expect(page.getByText('Please clarify the bakery name.')).toBeVisible()
    await validate(await page.request.get('/api/v1/businesses/' + id + '/verification-requests'),
      '/businesses/{id}/verification-requests', 'get')
    await page.getByRole('button', { name: 'Edit profile' }).click()
    await page.getByLabel('Business name').fill(name + ' KPHB')
    await page.getByRole('button', { name: 'Save changes' }).click()
    await expect(page.getByText('Changes saved')).toBeVisible()
    await page.getByRole('button', { name: 'Send for review' }).click()
    await expect(page.getByText(/Request received/)).toBeVisible()

    await reviewer.getByRole('link', { name: 'Verification requests' }).first().click()
    await openRequest(reviewer, name + ' KPHB')
    await reviewer.getByLabel('Reason shared with the owner').fill('The sample matches the revised profile.')
    await reviewer.getByRole('button', { name: 'Approve' }).click()
    await expect(reviewer.getByText('Decision recorded')).toBeVisible()
    await page.getByRole('button', { name: 'Refresh status' }).click()
    await page.getByRole('link', { name: 'View public profile' }).click()
    await expect(page.getByRole('heading', { name: name + ' KPHB' })).toBeVisible()
    await expect(page.getByText('The sample matches the revised profile.')).toHaveCount(0)
    await page.goto('/owner/' + id)
    await page.getByRole('button', { name: 'Edit profile' }).click()
    await expect(page.getByText('Private until approved')).toHaveCount(0)
    await expect(page.getByText(/Saving changes hides this profile/)).toBeVisible()
    await page.getByRole('button', { name: 'Cancel' }).click()
    await page.locator('header select').selectOption('te')
    await expect(page.getByRole('link', { name: 'పబ్లిక్ ప్రొఫైల్ చూడండి' })).toBeVisible()
    expect(await page.evaluate(() => document.body.scrollWidth)).toBeLessThanOrEqual(320)
  } finally {
    await reviewer.close()
  }
})
