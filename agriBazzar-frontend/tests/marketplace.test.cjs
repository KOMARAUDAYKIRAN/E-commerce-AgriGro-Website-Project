const {test}=require('node:test');
const assert=require('node:assert/strict');
const vm=require('node:vm');
const fs=require('node:fs');
const path=require('node:path');
const source=fs.readFileSync(path.join(__dirname,'../js/marketplace.js'),'utf8');
function setup(jwt,fetch){
 const context={window:{AGRIGRO_API_BASE_URL:'http://backend:8083'},localStorage:{getItem:()=>jwt},fetch,document:{createElement:tag=>({tagName:tag,addEventListener(){}})},Intl,Error};
 vm.runInNewContext(source,context);
 return context.window.Market;
}
test('marketplace requests use the JWT and correct deployment base',async()=>{
 let actual;
 const M=setup('test-token',async(url,options)=>{actual={url,options};return {ok:true,status:201,json:async()=>({id:1})};});
 await M.api('/auctions/bid/3',M.json('POST',{bidAmount:'20.00'}));
 assert.equal(actual.url,'http://backend:8083/api/auctions/bid/3');
 assert.equal(actual.options.headers.Authorization,'Bearer test-token');
 assert.deepEqual(JSON.parse(actual.options.body),{bidAmount:'20.00'});
});
test('signed out requests stop before the network, and conflicts are not treated as success',async()=>{
 let called=false;
 const loggedOut=setup(null,async()=>{called=true});
 await assert.rejects(loggedOut.api('/preorders'),/Sign in/);assert.equal(called,false);
 const M=setup('token',async()=>({ok:false,status:409}));
 await assert.rejects(M.api('/preorders/submitPreorder'),/conflicts/);
});
test('image handling uses a safe backend-relative path and rejects executable URLs',()=>{
 const M=setup('token',()=>{});
 assert.equal(M.image('/uploads/example.png','crop').src,'http://backend:8083/uploads/example.png');
 assert.equal(M.image('javascript:alert(1)','bad'),null);
 assert.equal(M.image('//untrusted.test/x','bad'),null);
 assert.equal(M.el('p','<script>bad</script>').textContent,'<script>bad</script>');
});
