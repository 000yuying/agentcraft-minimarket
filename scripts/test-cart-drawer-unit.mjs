import test from 'node:test';
import assert from 'node:assert/strict';
import {initCartDrawer} from '../server/src/main/resources/static/cart-drawer.js';
function fixture(){
 const listeners={},events={},classes=new Set();
 const close={focus(){this.focused=true}};
 const dialog={open:false,querySelector:()=>close,showModal(){this.open=true;this.calls=(this.calls||0)+1},close(){this.open=false;events.close()},contains:el=>el.inside,addEventListener:(name,fn)=>events[name]=fn,getBoundingClientRect:()=>({left:100,right:200,top:0,bottom:900})};
 globalThis.document={addEventListener:(name,fn)=>listeners[name]=fn,documentElement:{classList:{add:c=>classes.add(c),remove:c=>classes.delete(c)}},querySelector:()=>null};
 const successDialog={open:false};
 const drawer=initCartDrawer({dialog,successDialog});
 const trigger={isConnected:true,focus(){this.focused=true}};
 return {dialog,close,events,classes,drawer,trigger,successDialog,listeners};
}
test('開啟焦點、重複開啟、關閉還原及捲動鎖定',()=>{
 const f=fixture();f.drawer.open(f.trigger);f.drawer.open(f.trigger);
 assert.equal(f.dialog.calls,1);assert.equal(f.close.focused,true);assert.equal(f.classes.has('cart-modal-open'),true);
 f.dialog.close();assert.equal(f.trigger.focused,true);assert.equal(f.classes.size,0);
});
test('訂單成功切換與已移除的觸發鈕不搶焦點',()=>{
 const f=fixture();f.drawer.open(f.trigger);f.successDialog.open=true;f.dialog.close();assert.equal(f.trigger.focused,undefined);
 f.successDialog.open=false;f.trigger.isConnected=false;f.drawer.open(f.trigger);f.dialog.close();assert.equal(f.trigger.focused,undefined);
});
test('只有點擊抽屜邊界外才關閉，內部空白維持開啟',()=>{
 const f=fixture();f.drawer.open(f.trigger);
 f.events.click({target:f.dialog,clientX:150,clientY:100});assert.equal(f.dialog.open,true);
 f.events.click({target:f.dialog,clientX:50,clientY:100});assert.equal(f.dialog.open,false);
});
test('動態多入口使用實際觸發鈕並阻止連結跳頁',()=>{
 const f=fixture();let prevented=false;
 f.listeners.click({target:{closest:()=>f.trigger},preventDefault(){prevented=true}});
 assert.equal(f.dialog.open,true);assert.equal(prevented,true);f.dialog.close();assert.equal(f.trigger.focused,true);
});
