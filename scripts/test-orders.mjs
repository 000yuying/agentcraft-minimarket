import { spawnSync } from 'node:child_process';

// Set MINI_DATABASE_URL to a local PostgreSQL URL through your own environment.
const target = new URL(process.env.MINI_DATABASE_URL || '');
if (!['127.0.0.1', 'localhost'].includes(target.hostname) || !target.pathname.endsWith('/agentcraft_mini_s004_test')) {
  throw new Error('只允許本機專用 agentcraft_mini_s004_test 資料庫');
}
const env = { ...process.env,
  MINI_TEST_DATABASE_URL: `jdbc:postgresql://${target.hostname}:${target.port || '5432'}${target.pathname}`,
  MINI_TEST_DATABASE_USERNAME: decodeURIComponent(target.username),
  MINI_TEST_DATABASE_PASSWORD: decodeURIComponent(target.password),
};
const result = spawnSync('./gradlew', ['--offline', 'test', '-PexternalDatabase', 'build', '--no-daemon'], { cwd: 'server', env, stdio: 'inherit', timeout: 240000 });
process.exit(result.status ?? 1);
