import { expect, test } from '@playwright/test'
import { signIn } from './signIn'

// These checks create fictional records through the real API. Keep OTPs and sessions out of traces.
test.use({ trace: 'off', viewport: { width: 320, height: 780 } })
const job = '/opportunities/30000000-0000-4000-8000-000000000001'
const digits = (offset: number) => String((Number(process.env.EB_TEST_SUFFIX || '88') + offset) % 100).padStart(2, '0')

for (const committed of [false, true]) {
  test('submission timeout with failed receipt reads recovers ' + (committed ? 'a committed application' : 'an unsent application'), async ({ page }) => {
    await page.goto(job)
    await page.getByRole('link', { name: 'Sign in to apply' }).click()
    await signIn(page, digits(committed ? 94 : 93), /\/opportunities\//)
    const send = page.getByRole('button', { name: 'Confirm and send' })
    await expect(send).toBeVisible()

    let writes = 0
    let reads = 0
    let receiptId: string | undefined
    const preview = '**/api/v1' + job + '/application-preview'
    await page.route(preview, async route => { reads++; await route.abort() })
    await page.route('**/api/v1' + job + '/applications', async route => {
      expect(route.request().method()).toBe('POST')
      writes++
      if (writes > 1) return route.continue()
      if (committed) {
        const response = await route.fetch()
        expect(response.status()).toBe(201)
        receiptId = (await response.json()).id
      }
      await route.fulfill({ status: 408, contentType: 'application/json', body: '{"code":"REQUEST_TIMEOUT"}' })
    })

    await send.click()
    await expect.poll(() => reads).toBe(1)
    await expect(page.getByRole('alert')).toContainText('We couldn’t confirm submission')
    await expect(send).toHaveCount(0)
    await expect(page.getByText('Application received', { exact: true })).toHaveCount(0)
    expect(writes).toBe(1)
    await page.getByLabel('Language', { exact: true }).selectOption('te')
    await expect(page.getByRole('alert')).toContainText('దరఖాస్తు అందిందో తెలియలేదు')
    await page.getByLabel('భాష', { exact: true }).selectOption('en')
    await expect(page.getByRole('alert')).toContainText('We couldn’t confirm submission')

    await page.getByRole('button', { name: 'Check submission' }).click()
    await expect(page.getByRole('alert').getByRole('button', { name: 'Try again' })).toBeVisible()
    await expect(send).toHaveCount(0)
    expect(writes).toBe(1)
    await page.unroute(preview)
    await page.getByRole('button', { name: 'Try again' }).click()
    if (committed) {
      await page.getByRole('link', { name: 'Track application' }).click()
      await expect(page).toHaveURL(new RegExp('/applications/' + receiptId + '$'))
      expect(writes).toBe(1)
    } else {
      // A fresh preview proves there is no receipt. A second write requires an explicit confirmation.
      await expect(send).toBeVisible()
      expect(writes).toBe(1)
      const response = page.waitForResponse(r => r.status() === 201 && r.url().endsWith('/applications'))
      await send.click()
      receiptId = (await (await response).json()).id
      await expect(page).toHaveURL(new RegExp('/applications/' + receiptId + '$'))
      expect(writes).toBe(2)
    }
    await expect(page.locator('ol li')).toHaveCount(1)
    await expect(page.locator('ol li')).toContainText('Submitted')
    const records = await page.request.get('/api/v1/me/applications')
    expect(records.ok()).toBeTruthy()
    expect((await records.json()).items.filter((item: { opportunityId: string }) =>
      item.opportunityId === job.split('/').pop())).toHaveLength(1)
  })
}

test('a timeout after commit automatically opens the original receipt without resubmitting', async ({ page }) => {
  await page.goto(job)
  await page.getByRole('link', { name: 'Sign in to apply' }).click()
  await signIn(page, digits(92), /\/opportunities\//)
  let writes = 0
  let receiptId: string | undefined
  await page.route('**/api/v1' + job + '/applications', async route => {
    writes++
    const response = await route.fetch()
    expect(response.status()).toBe(201)
    receiptId = (await response.json()).id
    await route.fulfill({ status: 408, contentType: 'application/json', body: '{"code":"REQUEST_TIMEOUT"}' })
  })
  await page.getByRole('button', { name: 'Confirm and send' }).click()
  await expect(page.locator('ol li')).toHaveCount(1)
  await expect(page).toHaveURL(new RegExp('/applications/' + receiptId + '$'))
  await expect(page.getByText('Application received', { exact: true })).toHaveCount(0)
  expect(writes).toBe(1)
})
