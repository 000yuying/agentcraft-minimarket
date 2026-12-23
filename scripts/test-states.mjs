import test from 'node:test';
import assert from 'node:assert/strict';
import {watchConnection} from '../server/src/main/resources/static/states.js';
function setup(refresh,options={}){
 const events={},timers=[],clicks=[];
 const banner={hidden:false,innerHTML:'',classList:{toggle(){}},setAttribute(){},addEventListener:(name,fn)=>clicks.push(fn)};
 const nav={onLine:true};
 const win={addEventListener:(name,fn)=>events[name]=fn,clearTimeout(){},setTimeout:fn=>timers.push(fn)};
 const connection=watchConnection(refresh,{win,nav,doc:{createElement:()=>banner,body:{prepend(){}}},...options});
 const click=()=>clicks[0]({detail:1,target:{closest:()=>({})}});
 return {events,nav,banner,timers,connection,click};
}
test('離線不刷新，成功刷新才提示更新且短暫顯示',async()=>{
 let count=0;const s=setup(async()=>{count++;return true;});
 s.nav.onLine=false;await s.events.offline();assert.match(s.banner.innerHTML,/目前沒有網路/);assert.equal(count,0);
 s.nav.onLine=true;await s.events.online();assert.equal(count,1);assert.match(s.banner.innerHTML,/庫存已更新/);s.timers[0]();assert.equal(s.banner.hidden,true);
});
test('刷新失敗不宣稱庫存更新；舊刷新完成不能蓋掉新的離線狀態',async()=>{
 const failed=setup(async()=>false);await failed.events.online();assert.match(failed.banner.innerHTML,/尚未更新/);assert.equal(failed.timers.length,0);
 let resolve;const pending=setup(()=>new Promise(r=>resolve=r));const request=pending.events.online();pending.nav.onLine=false;await pending.events.offline();resolve(true);await request;assert.match(pending.banner.innerHTML,/目前沒有網路/);
});
test('橫條重試與其他入口重試成功都會清除失敗提示',async()=>{
 let ok=false;const own=setup(async()=>ok);await own.events.online();assert.match(own.banner.innerHTML,/>重試</);
 ok=true;own.click();await new Promise(r=>setImmediate(r));assert.match(own.banner.innerHTML,/已重新連線/);
 const other=setup(async()=>false);await other.events.online();other.connection.resolve();
 assert.match(other.banner.innerHTML,/已重新連線/);other.timers[0]();assert.equal(other.banner.hidden,true);
});
test('沒有失敗時 resolve 不顯示任何提示',()=>{
 const s=setup(async()=>true);s.connection.resolve();assert.equal(s.banner.hidden,true);assert.equal(s.banner.innerHTML,'');
});
