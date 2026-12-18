import { test, expect } from '@playwright/test'
import { signIn } from './signIn'
import { validate } from './openapi'

test.use({ trace: 'off', viewport: { width: 375, height: 820 } })

test('reviewer sees current supply and can filter the monthly dashboard', async ({ page }) => {
  await page.goto('/profile')
  await signIn(page, '98')
  const snapshot = page.waitForResponse(r => r.url().includes('/admin/metrics?'))
  await page.getByRole('link', { name: 'Admin dashboard' }).click()
  const data = await validate(await snapshot, '/admin/metrics', 'get')
  expect(data.activity.live).toBe(12)
  await expect(page.getByRole('heading', { name: 'Confirmed outcomes' })).toBeVisible()
  await expect(page.locator('.supply dd').first()).toHaveText('12')
  await page.getByRole('combobox', { name: 'Opportunity type' }).selectOption('JOB')
  await expect(page.locator('.supply dd').first()).toHaveText('7')
  await page.getByLabel('Locality').selectOption({ label: 'KPHB' })
  await expect(page.getByRole('link', { name: /Verification requests/ })).toBeVisible()
  await expect(page.getByRole('link', { name: /Listing reviews/ })).toBeVisible()
  await page.getByLabel('Language').selectOption('te')
  await expect(page.getByRole('heading', { name: 'అడ్మిన్ డాష్‌బోర్డ్' })).toBeVisible()
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(375)
})
