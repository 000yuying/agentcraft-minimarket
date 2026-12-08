import { spawn, spawnSync } from 'node:child_process';

let target;
try { target = new URL(process.env.MINI_DATABASE_URL || ''); }
catch { throw new Error('請先設定本機專用 MINI_DATABASE_URL'); }
if (!['127.0.0.1', 'localhost'].includes(target.hostname) || !['/agentcraft_mini_s004_preview','/agentcraft_mini_s006_preview'].includes(target.pathname) || !['postgres:', 'postgresql:'].includes(target.protocol) || target.search || target.hash) {
  throw new Error('預覽僅使用本機專用 MINI-S004 或 MINI-S006 預覽資料庫');
}
const database = target.pathname.slice(1);
const port = Number(process.env.MINI_PREVIEW_PORT || 8024);
if(!Number.isInteger(port)||port<1024||port>65535) throw new Error('MINI_PREVIEW_PORT 必須是 1024 至 65535');
const pg = { ...process.env, PGHOST: target.hostname, PGPORT: target.port || '5432', PGUSER: decodeURIComponent(target.username), PGPASSWORD: decodeURIComponent(target.password), PGDATABASE: 'postgres', PGCONNECT_TIMEOUT: '5' };
const exists = spawnSync('psql', ['-Atc', `SELECT 1 FROM pg_database WHERE datname='${database}'`], { env: pg, encoding: 'utf8' });
if (exists.status !== 0) throw new Error('無法連接本機資料庫');
if (exists.stdout.trim() !== '1' && spawnSync('psql', ['-c', `CREATE DATABASE ${database}`], { env: pg, stdio: 'ignore' }).status !== 0) throw new Error('無法建立專用預覽資料庫');
const java = process.env.JAVA_HOME ? `${process.env.JAVA_HOME}/bin/java` : 'java';
const child = spawn(java, ['-jar', 'server/build/libs/minimarket-0.0.1-SNAPSHOT.jar', '--server.address=127.0.0.1', `--server.port=${port}`], {
  env: { ...process.env, DATABASE_URL: `jdbc:postgresql://${target.hostname}:${target.port || '5432'}${target.pathname}`, DATABASE_USERNAME: decodeURIComponent(target.username), DATABASE_PASSWORD: decodeURIComponent(target.password) },
  stdio: 'inherit',
});
for (const signal of ['SIGINT', 'SIGTERM']) process.on(signal, () => child.kill(signal));
child.on('exit', code => process.exit(code ?? 1));
let ready = false;
for (let count = 0; count < 60; count++) {
  try { const response = await fetch(`http://127.0.0.1:${port}/actuator/health`); if (response.ok) { ready = true; break; } } catch {}
  await new Promise(resolve => setTimeout(resolve, 1000));
}
if (!ready) { child.kill(); throw new Error('預覽啟動逾時'); }
const count = spawnSync('psql', ['-X', '-Atc', 'SELECT count(*) FROM products'], {env:{...pg,PGDATABASE:database},encoding:'utf8'});
if(count.status!==0){child.kill();throw new Error('無法讀取商品資料');}
if(count.stdout.trim()==='0') {
 const seed=spawnSync(process.execPath,['scripts/seed-demo.mjs'],{env:process.env,stdio:'inherit'});
 if(seed.status!==0){child.kill();throw new Error('示範資料載入失敗');}
}
console.log(`MiniMarket 預覽：http://127.0.0.1:${port}/`);
