import { expect, test, type Page } from '@playwright/test'
import { signIn } from './signIn'
import { validate } from './openapi'

test.use({ trace: 'off' })
const digits = (n: number) => String((Number(process.env.EB_TEST_SUFFIX || '88') + n) % 100).padStart(2,'0')
const job = '/opportunities/30000000-0000-4000-8000-000000000001'

async function decide(page: Page, action: string, result: string) {
  await page.getByRole('button', { name: action, exact: true }).click()
  const changed = page.waitForResponse(r => r.url().endsWith('/status-changes'))
  await page.getByRole('button', { name: 'Confirm decision' }).click()
  await validate(await changed,'/applications/{id}/status-changes','post')
  await expect(page.locator('ol li').last()).toContainText(result)
}

test('job receipt, private owner queue, updates and withdrawal across two mobile sessions', async ({ page, browser }) => {
  test.setTimeout(120000)
  const owner = await browser.newPage({ viewport: { width: 360, height: 800 } })
  await page.setViewportSize({ width: 320, height: 780 })
  try {
    await page.goto('/profile')
    await signIn(page, digits(7))
    await page.getByLabel('Display name').fill('Fictional barista')
    await page.getByLabel('Skills', { exact: true }).fill('Espresso, Baking')
    await page.getByRole('button', { name: 'Save profile' }).click()
    await expect(page.getByText('Profile saved')).toBeVisible()
    await page.goto(job)
    await page.getByRole('button', { name: 'Apply for job' }).click()
    await expect(page.locator('dl.candidate')).toContainText('Espresso')
    await validate(await page.request.get('/api/v1' + job + '/application-preview'),'/opportunities/{id}/application-preview','get')
    const created = page.waitForResponse(r => r.status() === 201 && r.url().endsWith('/applications'))
    await page.getByRole('button', { name: 'Confirm and send' }).click()
    const record = await validate(await created,'/opportunities/{id}/applications','post')
    await expect(page.getByText('Application received')).toBeVisible()
    expect(await page.evaluate(() => document.body.scrollWidth)).toBeLessThanOrEqual(320)
    await validate(await page.request.get('/api/v1/me/applications'),'/me/applications','get')
    await owner.goto('/profile')
    await signIn(owner, '97')
    await owner.getByRole('link', { name: 'My businesses' }).click()
    await owner.getByRole('link', { name: /Copper Cup Café/ }).click()
    await owner.getByRole('link', { name: /Café Shift Supervisor/ }).click()
    await owner.getByRole('link', { name: 'View applicants' }).click()
    await owner.getByLabel('Application status').selectOption('SUBMITTED')
    await validate(await owner.request.get('/api/v1' + job + '/applications'),'/opportunities/{id}/applications','get')
    await owner.getByRole('link', { name: /Fictional barista/ }).click()
    await validate(await owner.request.get('/api/v1/applications/' + record.id),'/applications/{id}','get')
    await decide(owner, 'Shortlist', 'Shortlisted')
    await page.goto('/updates')
    await validate(await page.request.get('/api/v1/me/notifications'),'/me/notifications','get')
    const read = page.waitForResponse(r => r.url().endsWith('/read'))
    await page.getByRole('button', { name: 'Mark as read' }).click()
    await validate(await read, '/me/notifications/{id}/read','put')
    await expect(page.getByText('New', { exact: true })).toHaveCount(0)
    await page.getByRole('link', { name: /Café Shift Supervisor/ }).click()
    await decide(page, 'Withdraw application', 'Withdrawn')
    await owner.getByRole('button', { name: 'Refresh status' }).click()
    await expect(owner.locator('ol li').last()).toContainText('Withdrawn')
    await expect(owner.getByRole('button', { name: 'Accept' })).toHaveCount(0)
    await page.goto(job)
    await page.getByRole('link', { name: 'Track application' }).click()
    await expect(page.locator('ol li')).toHaveCount(3)
  } finally { await owner.close() }
})

test('an interest submission with a lost response recovers the one real receipt', async ({ page }) => {
  const path = '/opportunities/30000000-0000-4000-8000-000000000002'
  await page.goto(path)
  await page.getByRole('link', { name: 'Sign in to express interest' }).click()
  await signIn(page, digits(8), /\/opportunities\//)
  await page.route('**/api/v1' + path + '/applications', async route => {
    expect((await route.fetch()).status()).toBe(201)
    await route.abort()
  }, { times: 1 })
  await page.getByRole('button', { name: 'Confirm and send' }).click()
  await expect(page.locator('ol li')).toContainText('Submitted')
  await page.getByRole('link', { name: 'My applications' }).click()
  await expect(page.getByRole('link', { name: /Florist & Studio Partner/ })).toHaveCount(1)
})
