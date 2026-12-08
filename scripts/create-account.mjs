import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

if (process.argv.includes('--seed-demo')) {
  if ([process.env.APP_ENV, process.env.SPRING_PROFILES_ACTIVE, process.env.SPRING_PROFILES_INCLUDE]
    .some(value => (value || '').split(/[ ,]+/).some(part => ['production', 'prod'].includes(part.toLowerCase())))) {
    console.error('正式環境禁止建立示範帳號'); process.exit(1);
  }
  if (!process.env.MINI_DEMO_PASSWORD?.trim()) {
    console.error('請先設定 MINI_DEMO_PASSWORD 環境變數'); process.exit(1);
  }
}
let target;
try { target = new URL(process.env.MINI_DATABASE_URL || ''); }
catch { console.error('請先設定本機 MINI_DATABASE_URL'); process.exit(1); }
if (!['postgresql:', 'postgres:'].includes(target.protocol) || !['127.0.0.1', 'localhost'].includes(target.hostname) ||
    !['/agentcraft_mini_s004_preview', '/agentcraft_mini_s006_preview', '/agentcraft_mini_s004_test'].includes(target.pathname)) {
  console.error('僅允許 MiniMarket 本機專用預覽或測試資料庫');
  process.exit(1);
}
const jar = fileURLToPath(new URL('../server/build/libs/minimarket-0.0.1-SNAPSHOT.jar', import.meta.url));
const java = process.env.JAVA_HOME ? `${process.env.JAVA_HOME}/bin/java` : 'java';
const result = spawnSync(java, ['-Dloader.main=tw.agentcraft.minimarket.admin.AccountCommand', '-cp', jar,
  'org.springframework.boot.loader.launch.PropertiesLauncher', ...process.argv.slice(2)], {
  env: { ...process.env, DATABASE_URL: `jdbc:postgresql://${target.hostname}:${target.port || '5432'}${target.pathname}`,
    DATABASE_USERNAME: decodeURIComponent(target.username), DATABASE_PASSWORD: decodeURIComponent(target.password) },
  stdio: 'inherit',
});
if (result.error) console.error('無法啟動帳號指令，請確認 Java 21 與已建置的 JAR');
process.exit(result.status ?? 1);
