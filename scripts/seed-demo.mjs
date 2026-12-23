import {spawnSync} from 'node:child_process';
import {createHash} from 'node:crypto';
import {readFileSync} from 'node:fs';
let target;
try {target=new URL(process.env.MINI_DATABASE_URL || '');} catch {throw new Error('請設定本機專用 MINI_DATABASE_URL');}
if(!['postgres:', 'postgresql:'].includes(target.protocol)||!['localhost','127.0.0.1'].includes(target.hostname)||!['/agentcraft_mini_s004_preview','/agentcraft_mini_s006_preview'].includes(target.pathname)||target.search||target.hash) throw new Error('只允許 MiniMarket 本機專用預覽資料庫');
const products=JSON.parse(readFileSync(new URL('../server/src/main/resources/demo/catalog.json',import.meta.url),'utf8'));
const literal=value=>"'"+String(value).replaceAll("'","''")+"'";
const sql=['BEGIN;', 'DELETE FROM guest_order_lines;', 'DELETE FROM order_status_events;', 'DELETE FROM guest_orders;', 'DELETE FROM order_number_counters;', 'DELETE FROM products;'];
for(const p of products) sql.push(`INSERT INTO products(id,name,unit_price,stock,category,illustration) VALUES (${p.id},${literal(p.name)},${p.price},${p.stock},${literal(p.category)},${literal(p.illustration)});`);
// 固定識別碼（由序號雜湊產生，前 8 碼各不相同，重跑結果一致）、每日分布及真實商品快照；歷史示範訂單不扣庫存。
for(let n=0;n<40;n++) {
 const h=createHash('sha256').update(`minimarket-demo-order-${n+1}`).digest('hex');
 const id=`${h.slice(0,8)}-${h.slice(8,12)}-4${h.slice(13,16)}-8${h.slice(17,20)}-${h.slice(20,32)}`;
 const lines=Array.from({length:1+n%4},(_,j)=>({product:products[(n*3+j*5)%products.length],quantity:1+(n+j)%3}));
 const total=lines.reduce((sum,l)=>sum+l.product.price*l.quantity,0);
 const status=['NEW','PREPARING','COMPLETED'][n%3];
 sql.push(`INSERT INTO guest_orders(id,request_key,fingerprint,total,status,created_at) VALUES (${literal(id)},${literal(id)},${literal(lines.map(l=>`${l.product.id}:${l.quantity}`).sort().join(','))},${total},${literal(status)},CURRENT_TIMESTAMP - interval '${n%14} days' - interval '${n%12} hours');`);
 for(const {product:p,quantity:q} of lines) sql.push(`INSERT INTO guest_order_lines(order_id,product_id,name,unit_price,quantity,subtotal) VALUES (${literal(id)},${p.id},${literal(p.name)},${p.price},${q},${p.price*q});`);
}
sql.push('COMMIT;');
const result=spawnSync('psql',['-X','-v','ON_ERROR_STOP=1'],{env:{...process.env,PGHOST:target.hostname,PGPORT:target.port||'5432',PGUSER:decodeURIComponent(target.username),PGPASSWORD:decodeURIComponent(target.password),PGDATABASE:target.pathname.slice(1),PGCONNECT_TIMEOUT:'5'},input:sql.join('\n'),stdio:['pipe','ignore','ignore']});
if(result.status!==0) throw new Error('示範資料載入失敗，交易已回滾。請確認 Migration 已完成及 psql 可用。');
console.log('已載入 6 分類、24 商品與 40 筆示範訂單；既有商店帳號保留。');
