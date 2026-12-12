import { test } from 'node:test';
import assert from 'node:assert/strict';
import { loadDemo } from '../server/src/main/resources/static/demo.js';
test('示範 API 失敗、404、資料無效均回復一般模式', async () => {
 for (const fetcher of [async()=>{throw Error('offline')}, async()=>({ok:false}), async()=>({ok:true,json:async()=>({})})]) assert.equal(await loadDemo(fetcher),null);
});
test('示範 API 正常回傳設定且不快取', async () => {
 const info = {reset_minutes:60,accounts:[],password:null};
 assert.deepEqual(await loadDemo(async(url, options)=>{assert.equal(url,'/api/demo');assert.equal(options.cache,'no-store');return {ok:true,json:async()=>info}}),info);
});
