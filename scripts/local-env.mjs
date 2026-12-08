import { loadEnvFile } from 'node:process';
import { readFileSync } from 'node:fs';

// Node 與 Spring Boot 共用同一份預設值；不依呼叫端工作目錄定位設定。
export const defaultPort = readFileSync(new URL('../server/src/main/resources/application.properties', import.meta.url), 'utf8')
  .match(/^server\.port=\$\{APP_PORT:(\d+)\}$/m)?.[1];
if (!defaultPort) throw new Error('找不到 Spring Boot APP_PORT 預設值');

export function loadLocalEnv(path = new URL('../.env', import.meta.url)) {
  try { loadEnvFile(path); }
  catch (error) { if (error.code !== 'ENOENT') throw error; }
}

export function resolvePort(env = process.env, warn = console.warn) {
  if (env.MINI_PREVIEW_PORT !== undefined) warn('MINI_PREVIEW_PORT 已淘汰，請改用 APP_PORT。');
  const value = env.APP_PORT ?? env.MINI_PREVIEW_PORT ?? defaultPort;
  if (!/^\d+$/.test(value) || Number(value) < 1024 || Number(value) > 65535) {
    throw new Error('APP_PORT 必須是 1024 至 65535 的整數');
  }
  return Number(value);
}

loadLocalEnv();
export const port = resolvePort();
process.env.APP_PORT = String(port);
export const baseUrl = process.env.MINI_BASE_URL || `http://127.0.0.1:${port}/`;
