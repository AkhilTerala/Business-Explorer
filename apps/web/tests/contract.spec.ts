import { expect, test } from '@playwright/test'
import { readFileSync } from 'node:fs'
import Ajv from 'ajv/dist/2020.js'
import addFormats from 'ajv-formats'
import { parse } from 'yaml'

const spec = parse(readFileSync(new URL('../../../docs/openapi.yaml', import.meta.url), 'utf8'))
const validator = new Ajv({ strict: false, allErrors: true })
addFormats(validator)

test('public HTTP responses match the versioned OpenAPI schemas', async ({ request }) => {
  const cases = [
    ['/opportunities', '?limit=50', 200],
    ['/opportunities', '?cursor=broken', 400],
    ['/opportunities', '?type=JOB&minPayPaise=10', 422],
    ['/localities', '', 200],
    ['/businesses/{id}', '20000000-0000-4000-8000-000000000001', 200],
    ['/opportunities/{id}', '30000000-0000-4000-8000-000000000001', 200],
    ['/opportunities/{id}', '30000000-0000-4000-8000-000000000002', 200],
    ['/opportunities/{id}', '30000000-0000-4000-8000-000000000003', 200],
    ['/opportunities/{id}', '00000000-0000-4000-8000-000000000000', 404],
  ] as const
  for (const [path, argument, status] of cases) {
    const url = path.includes('{id}') ? path.replace('{id}', argument) : path + argument
    const response = await request.get(spec.servers[0].url + url)
    expect(response.status(), url).toBe(status)
    const media = response.headers()['content-type'].split(';')[0]
    const documented = spec.paths[path].get.responses[status]
    const definition = documented.$ref ? spec.components.responses[documented.$ref.split('/').pop()] : documented
    const check = validator.compile({ components: spec.components, ...definition.content[media].schema })
    const valid = check(await response.json())
    expect(valid, validator.errorsText(check.errors)).toBe(true)
  }
})
