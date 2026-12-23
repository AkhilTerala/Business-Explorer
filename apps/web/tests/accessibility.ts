import { AxeBuilder } from '@axe-core/playwright'
import { expect, type Page } from '@playwright/test'

export async function checkAccess(page: Page) {
  await page.evaluate(() => document.fonts.ready)
  const { violations } = await new AxeBuilder({ page })
    .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'])
    .analyze()
  // Report selectors only. Private pages can contain demo codes and contact details.
  expect(violations.map(rule => ({
    rule: rule.id, targets: rule.nodes.map(node => node.target),
  }))).toEqual([])
}

export async function checkReflow(page: Page) {
  await page.evaluate(() => document.fonts.ready)
  const clipped = await page.evaluate(() => {
    const problems: string[] = []
    if (document.documentElement.scrollWidth > innerWidth) problems.push('viewport')
    for (const el of document.querySelectorAll<HTMLElement>('dialog[open], .panel, .card, button, a, input, select, textarea, summary')) {
      const rect = el.getBoundingClientRect()
      if (!rect.width && !rect.height) continue
      const outside = rect.left < -1 || rect.right > innerWidth + 1
      // Editable controls can scroll their own values horizontally.
      const truncated = !el.matches('input, select, textarea') && el.scrollWidth > el.clientWidth + 1
      if (!rect.width || !rect.height || outside || truncated) problems.push(el.tagName + '.' + el.className)
    }
    return problems
  })
  expect(clipped).toEqual([])
}
