import assert from 'node:assert/strict'
import { randomBytes } from 'node:crypto'
import { chmodSync, mkdtempSync, readFileSync, statSync, symlinkSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import test from 'node:test'
import { readConfig, saveConfig } from './local-config.mjs'

function fixture() {
  const path = join(mkdtempSync(join(tmpdir(), 'eb-test-')), '.env.local')
  const config = {
    EB_LOCAL_PROJECT: 'eb-local', EB_DB_PORT: '5433', EB_PORT: '8090', EB_WEB_PORT: '3000',
    EB_DB_PASSWORD: randomBytes(16).toString('hex') + ' #=$HOME',
    EB_IDENTITY_KEY: randomBytes(32).toString('base64')
  }
  return { path, config }
}

test('private settings are literal and cannot overwrite existing data', () => {
  const { path, config } = fixture()
  saveConfig(config, path)
  assert.equal(statSync(path).mode & 0o777, 0o600)
  assert.throws(() => saveConfig(fixture().config, path), { code: 'EEXIST' })
  assert.deepEqual(readConfig(path), config)
  chmodSync(path, 0o644)
  assert.throws(() => readConfig(path), /private/)
  chmodSync(path, 0o600)
  symlinkSync(path, path + '.link')
  assert.throws(() => readConfig(path + '.link'), /private/)
})

test('invalid credentials, project names and colliding ports are refused', () => {
  const { path, config } = fixture()
  for (const change of [{ EB_DB_PASSWORD: '' }, { EB_DB_PASSWORD: 'a\nb' },
    { EB_IDENTITY_KEY: 'bad' }, { EB_LOCAL_PROJECT: 'other' },
    { EB_WEB_PORT: '8090' }, { EB_PORT: '0' }, { EB_DB_PORT: '99999' }]) {
    assert.throws(() => saveConfig({ ...config, ...change }, path), /EB_/)
  }
  assert.throws(() => readConfig(path), /setup-local/)
})

test('malformed or injected entries fail without printing the offending line', () => {
  const { path, config } = fixture()
  saveConfig(config, path)
  const text = readFileSync(path, 'utf8')
  for (const line of ['EB_PORT=1234', 'PATH=unexpected', 'export EB_DB_PASSWORD=unexpected']) {
    writeFileSync(path, text + line)
    assert.throws(() => readConfig(path), { message: 'Unknown, malformed or repeated entry in .env.local. See .env.example.' })
  }
})
