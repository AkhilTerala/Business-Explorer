import { expect, type APIResponse, type Response } from '@playwright/test'
import { readFileSync } from 'node:fs'
import Ajv from 'ajv/dist/2020.js'
import addFormats from 'ajv-formats'
import { parse } from 'yaml'

export const spec = parse(readFileSync(new URL('../../../docs/openapi.yaml', import.meta.url), 'utf8'))
const validator = new Ajv({ strict: false, allErrors: true })
addFormats(validator)

export async function validate(response: APIResponse | Response, path: string, method: string) {
  const media = response.headers()['content-type'].split(';')[0]
  const documented = spec.paths[path][method].responses[response.status()]
  const definition = documented.$ref ? spec.components.responses[documented.$ref.split('/').pop()] : documented
  const check = validator.compile({ components: spec.components, ...definition.content[media].schema })
  const data = await response.json()
  const valid = check(data)
  expect(valid, validator.errorsText(check.errors)).toBe(true)
  return data
}
