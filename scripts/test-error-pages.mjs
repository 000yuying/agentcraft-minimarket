import {readFileSync} from 'node:fs';
import {test} from 'node:test';
import assert from 'node:assert/strict';
import vm from 'node:vm';
const root = 'server/src/main/resources/static/';
for (const code of ['404', '500', '403', '503']) {
 test(`${code}：不依賴 API、資源存在、缺資料操作停用`, () => {
  const html = readFileSync(`${root}error/${code}.html`, 'utf8');
  assert.match(html, /<main[^>]+aria-labelledby="error-title"/);
  assert.doesNotMatch(html, /fetch\(|收到通知|照常出貨|12\/15|你目前用「店員」/);
  for (const [, path] of html.matchAll(/(?:src|href)="(\/[^"#?]+)(?:#[^"]*)?"/g)) {
   if (['/', '/admin'].includes(path)) continue;
   assert.ok(readFileSync(root + path.slice(1)).length, path);
  }
  if (code !== '404') assert.match(html, /disabled aria-describedby="unavailable"/);
 });
}
for (const code of ['500', '503']) test(`${code}：重試只用 GET 連結，不重送交易`, () => {
 const html = readFileSync(`${root}error/${code}.html`, 'utf8');
 const script = [...html.matchAll(/<script>([\s\S]*?)<\/script>/g)][0][1];
 for (const path of ['/checkout', `/error/${code}.html`]) {
  const retry = {href: '/'};
  vm.runInNewContext(script, {document: {getElementById: () => retry}, location: {pathname: path, search: '?test=1'}});
  assert.equal(retry.href, path.startsWith('/error/') ? '/' : `${path}?test=1`);
 }
 assert.doesNotMatch(html, /<form|location\.reload|localStorage\.(setItem|removeItem|clear)/);
});
