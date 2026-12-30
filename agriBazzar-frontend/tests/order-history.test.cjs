const {test} = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const script = fs.readFileSync(path.join(__dirname,'../js/MyOrders.js'),'utf8');
function node() {
  return {textContent:'',children:[],dataset:{},listeners:{},append(...items){this.children.push(...items);},
    replaceChildren(){this.children=[];},addEventListener(name,callback){this.listeners[name]=callback;}};
}
const wait = () => new Promise(resolve=>setImmediate(resolve));
function start(token, fetch, profile = false) {
  const ids = Object.fromEntries(['orders-list','orders-message','orders-pagination','orders-prev','orders-next','refresh-orders','orders-login','orders-page'].map(id=>[id,node()]));
  if (profile) ids['orders-account'] = node();
  vm.runInNewContext(script,{window:{AGRIGRO_API_BASE_URL:'http://test'},document:{getElementById:id=>ids[id],createElement:node},localStorage:{getItem:()=>token},fetch,Intl,Date,Number,Error});
  return ids;
}
test('loads owner endpoint and safely renders real status and item details',async()=>{
  let url,options;
  const ids=start('test-token',async(u,o)=>{url=u;options=o;return {ok:true,json:async()=>({
    page:0,hasNext:true,totalOrders:22,orders:[{id:42,status:'processing',orderDate:'2026-12-29T10:00:00',totalAmount:15,paymentStatus:'unpaid',items:[{productName:'<script>unsafe</script>',quantity:1,lineTotal:15}]}]
  })};});
  await wait();
  assert.equal(url,'http://test/api/orders/me?page=0&size=20');
  assert.equal(options.headers.Authorization,'Bearer test-token');
  const card=ids['orders-list'].children[0];
  assert.equal(card.children[0].children[1].textContent,'Processing');
  assert.equal(card.children[1].children[0].children[0].textContent,'<script>unsafe</script> × 1');
  assert.equal(card.children[2].children[1].href,'OrderConfirmation.html?id=42');
  assert.equal(ids['orders-next'].disabled,false);
  ids['orders-next'].listeners.click();
  await wait();
  assert.equal(url,'http://test/api/orders/me?page=1&size=20');
});
test('signed-out history does not contact the protected API',async()=>{
  let called=false;
  const ids=start(null,async()=>{called=true;});
  await wait();
  assert.equal(called,false);
  assert.equal(ids['orders-login'].hidden,false);
  assert.match(ids['orders-message'].textContent,/Sign in/);
});
test('server rejection does not show fake order data',async()=>{
  const ids=start('expired',async()=>({status:403,ok:false}));
  await wait();
  assert.equal(ids['orders-list'].children.length,0);
  assert.equal(ids['orders-login'].hidden,false);
});

test('account identity comes from the signed-in profile even with no orders',async()=>{
  const ids = start('session',async(url,options)=>{
    assert.equal(options.headers.Authorization,'Bearer session');
    return {ok:true,json:async()=>url.endsWith('/api/account/me')
      ? {id:37,username:'Garden',role:'BUYER'}
      : {orders:[],page:0,hasNext:false,totalOrders:0}};
  },true);
  await wait();
  assert.equal(ids['orders-account'].textContent,'Garden · Account #37 · BUYER');
  assert.equal(ids['orders-account'].hidden,false);
  assert.match(ids['orders-message'].textContent,/No orders yet/);
});
