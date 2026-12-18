import { expect, type Page } from '@playwright/test'

export async function signIn(page: Page, digits: string, destination = /\/profile$/) {
  await page.getByLabel('Last two digits').fill(digits)
  await page.getByRole('button', { name: 'Get code' }).click()
  await page.getByRole('button', { name: 'Open test inbox' }).click()
  const code = await page.locator('output').innerText()
  await page.getByLabel('6-digit code').fill(code)
  await page.getByRole('button', { name: 'Verify and continue' }).click()
  await expect(page).toHaveURL(destination)
}
