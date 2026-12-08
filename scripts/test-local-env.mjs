import { test } from 'node:test';
import assert from 'node:assert/strict';
import { mkdtempSync, writeFileSync, rmSync, readFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { spawnSync } from 'node:child_process';
import { defaultPort, resolvePort } from './local-env.mjs';

test('未設定使用 Spring Boot 預設值，範例檔一致', () => {
  assert.equal(resolvePort({}), Number(defaultPort));
  assert.match(readFileSync(new URL('../.env.example', import.meta.url), 'utf8'), new RegExp(`^APP_PORT=${defaultPort}$`, 'm'));
});
test('APP_PORT 優先、舊名稱相容並提示淘汰、拒絕非法值', () => {
  const warnings = [];
  assert.equal(resolvePort({APP_PORT:'19231', MINI_PREVIEW_PORT:'19232'}, m => warnings.push(m)), 19231);
  assert.match(warnings[0], /已淘汰/);
  assert.equal(resolvePort({MINI_PREVIEW_PORT:'19232'}, () => {}), 19232);
  for (const value of ['', '0', '1023', '65536', 'abc', '19231.5', ' 19231']) {
    assert.throws(() => resolvePort({APP_PORT:value}), /APP_PORT/);
  }
});
test('真實環境檔載入、環境優先及瀏覽器 baseURL 衍生', () => {
  const dir = mkdtempSync(join(tmpdir(), 'mini-env-'));
  const path = join(dir, '.env');
  writeFileSync(path, 'APP_PORT=19231\n');
  const moduleUrl = new URL('./local-env.mjs', import.meta.url).href;
  try {
    for (const external of [undefined, '19232']) {
      const env = {...process.env};
      delete env.APP_PORT; delete env.MINI_PREVIEW_PORT; delete env.MINI_BASE_URL;
      if (external) env.APP_PORT = external;
      const result = spawnSync(process.execPath, ['--input-type=module', '-e', `import {loadEnvFile} from 'node:process'; loadEnvFile(${JSON.stringify(path)}); const m = await import(${JSON.stringify(moduleUrl)}); console.log(JSON.stringify([m.port,m.baseUrl]));`], {env, encoding:'utf8'});
      assert.equal(result.status, 0, result.stderr);
      const expected = external || '19231';
      assert.deepEqual(JSON.parse(result.stdout), [Number(expected), `http://127.0.0.1:${expected}/`]);
    }
  } finally { rmSync(dir, {recursive:true, force:true}); }
});
