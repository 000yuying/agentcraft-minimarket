import { test } from 'node:test';
import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { randomUUID } from 'node:crypto';

function run(extra) {
  const env = { ...process.env, APP_ENV: '', SPRING_PROFILES_ACTIVE: '', SPRING_PROFILES_INCLUDE: '',
    MINI_DEMO_PASSWORD: '', MINI_DATABASE_URL: 'postgresql://localhost/agentcraft_mini_s004_test', ...extra };
  return spawnSync(process.execPath, ['scripts/create-account.mjs', '--seed-demo'], { env, encoding: 'utf8' });
}
test('密碼缺漏時拒絕且提示環境變數', () => {
  const result = run({});
  assert.equal(result.status, 1);
  assert.match(result.stderr, /MINI_DEMO_PASSWORD/);
});
test('正式環境與正式 profile 即使有密碼仍拒絕且不輸出密碼', () => {
  const secret = randomUUID();
  for (const setting of ['APP_ENV', 'SPRING_PROFILES_ACTIVE', 'SPRING_PROFILES_INCLUDE']) {
    const result = run({ MINI_DEMO_PASSWORD: secret, [setting]: 'production' });
    assert.equal(result.status, 1);
    assert.match(result.stderr, /正式環境禁止/);
    assert.ok(!`${result.stdout}${result.stderr}`.includes(secret));
  }
});
test('非本機或非白名單資料庫拒絕', () => {
  for (const url of ['postgresql://remote/agentcraft_mini_s004_test', 'postgresql://localhost/production']) {
    const result = run({ MINI_DEMO_PASSWORD: randomUUID(), MINI_DATABASE_URL: url });
    assert.equal(result.status, 1);
    assert.match(result.stderr, /本機專用/);
  }
});
