import { baseUrl } from './local-env.mjs';
import { spawnSync } from 'node:child_process';

const [collection = 'guest-checkout', ...args] = process.argv.slice(2);
if (!['guest-checkout', 'local-login'].includes(collection)) throw new Error('請指定 guest-checkout 或 local-login');
const result = spawnSync('postman', ['collection', 'run', `postman/collections/${collection}`, '--env-var', `base_url=${baseUrl.replace(/\/$/, '')}`, ...args], {stdio:'inherit'});
if (result.error) console.error('無法啟動 Postman CLI');
process.exit(result.status ?? 1);
