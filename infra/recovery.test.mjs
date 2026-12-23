import { test } from 'node:test'
import assert from 'node:assert/strict'
import { mkdtempSync, readFileSync, writeFileSync, rmSync, statSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { backup, restoreCheck, sql, sourceContainer, temporaryDatabase, verifyEvidence } from './recovery.mjs'

test('a complete archive restores rows and evidence, refuses overwrite and detects corruption', async () => {
  const root = mkdtempSync(join(tmpdir(), 'eb-backup-test-'))
  try {
    const source = process.env.EB_RECOVERY_SOURCE || sourceContainer()
    const directory = join(root, 'backup')
    const before = sql(source, 'SELECT count(*) FROM opportunity')
    await backup(source, directory)
    assert.equal(statSync(directory).mode & 0o077, 0)
    assert.equal(statSync(join(directory, 'database.dump')).mode & 0o077, 0)
    const report = await restoreCheck(directory)
    assert.equal(report.rows.opportunity, Number(before))
    assert.ok(report.rows.flyway_schema_history > 0)
    assert.equal(report.evidenceVerified, true)
    assert.equal(sql(source, 'SELECT count(*) FROM opportunity'), before)
    await assert.rejects(backup(source, directory), /EEXIST/)
    const archive = join(directory, 'database.dump')
    const data = readFileSync(archive)
    data[data.length - 1] ^= 1
    writeFileSync(archive, data)
    await assert.rejects(restoreCheck(directory), /integrity/)
    console.log(JSON.stringify({ restoreSeconds: report.restoreSeconds, tables: Object.keys(report.rows).length,
      evidenceFiles: report.rows.local_sample_object }))
  } finally { rmSync(root, { recursive: true, force: true }) }
})

test('evidence verification checks bytes, missing objects, and purged retention', async () => {
  await temporaryDatabase(async container => {
    sql(container, `CREATE TABLE private_file(id int, object_key int, status text, size_bytes int, sha256 bytea);
      CREATE TABLE local_sample_object(object_key int, content bytea);
      INSERT INTO private_file VALUES (1,1,'CLEARED',6,sha256(convert_to('sample','UTF8')));
      INSERT INTO local_sample_object VALUES (1,convert_to('sample','UTF8'));`)
    verifyEvidence(container)
    sql(container, "UPDATE local_sample_object SET content=convert_to('tamper','UTF8')")
    assert.throws(() => verifyEvidence(container), /altered/)
    sql(container, 'DELETE FROM local_sample_object')
    assert.throws(() => verifyEvidence(container), /missing/)
    sql(container, "UPDATE private_file SET status='PURGED'")
    verifyEvidence(container)
    sql(container, "INSERT INTO local_sample_object VALUES (1,convert_to('sample','UTF8'))")
    assert.throws(() => verifyEvidence(container), /retained/)
  })
})
