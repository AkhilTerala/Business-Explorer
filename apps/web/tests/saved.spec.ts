import { test, expect } from '@playwright/test'
import { signIn } from './signIn'
import { validate } from './openapi'

test.use({ trace: 'off' })

test('sign in returns to the filtered listing, saving is explicit and removable on mobile', async ({ page }) => {
  const suffix = String((Number(process.env.EB_TEST_SUFFIX || '88') + 6) % 100).padStart(2, '0')
  await page.setViewportSize({ width: 320, height: 780 })
  await page.goto('/?q=supervisor')
  await page.getByRole('link', { name: /View details/ }).click()
  await page.getByRole('link', { name: 'Sign in to save' }).click()
  await signIn(page, suffix, /\/opportunities\/.+\?q=supervisor$/)
  await page.getByRole('button', { name: 'Save opportunity' }).click()
  await expect(page.getByRole('button', { name: 'Remove from saved' })).toBeVisible()
  await page.reload()
  await page.getByRole('link', { name: 'Saved opportunities' }).click()
  await expect(page.getByRole('article')).toContainText('Café Shift Supervisor')
  const saved = await validate(await page.request.get('/api/v1/me/saved-opportunities'), '/me/saved-opportunities', 'get')
  expect(saved.items).toHaveLength(1)
  await page.getByLabel('Language', { exact: true }).selectOption('te')
  await expect(page.getByRole('heading', { name: 'సేవ్ చేసిన అవకాశాలు' })).toBeVisible()
  expect(await page.evaluate(() => document.body.scrollWidth)).toBeLessThanOrEqual(320)
  await page.getByRole('button', { name: /సేవ్ చేసిన వాటి/ }).click()
  await expect(page.getByText(/ఇంకా ఏ అవకాశాన్ని/)).toBeVisible()
})
