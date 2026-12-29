(function(){
  const M=window.Market,form=document.getElementById('uploadForm'),list=document.getElementById('productList'),mine=document.getElementById('preorderList'),message=document.getElementById('message');
  let actor,busy=false;
  function renderDetails(node,p){node.append(M.el('p',p.description),M.el('p',M.money.format(p.expectedPrice),'market-price'),M.el('p','Harvest: '+M.date(p.expectedHarvestDate)));}
  async function load(){
    actor=await M.api('/account/me');form.hidden=actor.role!=='FARMER';
    const [products,reservations]=await Promise.all([M.api('/products'),M.api('/preorders')]);
    list.replaceChildren();mine.replaceChildren();
    const reserved=new Set(reservations.map(r=>r.product?.id));
    const today=new Intl.DateTimeFormat('en-CA',{timeZone:'Asia/Kolkata',year:'numeric',month:'2-digit',day:'2-digit'}).format(new Date());
    for(const p of products.filter(p=>p.expectedHarvestDate)){
      const owner=actor.role==='FARMER'&&actor.id===p.farmer?.id;
      if(!owner&&(p.expectedHarvestDate<=today||reserved.has(p.id)))continue;
      const node=M.card(p);renderDetails(node,p);const actions=M.el('div',null,'market-actions');
      if(owner){
        node.append(M.el('p','Your harvest listing','market-chip'));
        const edit=M.el('input');edit.type='date';edit.value=p.expectedHarvestDate;edit.setAttribute('aria-label','New harvest date');
        actions.append(edit,M.button('Update harvest',()=>run(async()=>{await M.api('/preorders/updateHarvestDate/'+p.id,M.json('PATCH',{harvestDate:edit.value,expectedVersion:p.version}));await load();message.textContent='Harvest date updated.';}),'secondary'),
          M.button('Withdraw',()=>run(async()=>{if(!window.confirm('Withdraw this listing? Existing reservations will prevent withdrawal.'))return;await M.api('/preorders/deleteByUploader/'+p.id+'/'+actor.id+'?expectedVersion='+p.version,{method:'DELETE'});await load();message.textContent='Listing withdrawn.';}),'danger'));
      }else actions.append(M.button('Reserve',()=>run(async()=>{await M.api('/preorders/submitPreorder',M.json('POST',{productId:p.id}));await load();message.textContent='Reservation confirmed. No payment collected.';})));
      node.append(actions);list.append(node);
    }
    M.empty(list,'No available harvest listings.');
    for(const r of reservations){if(!r.product)continue;const node=M.card(r.product);renderDetails(node,r.product);node.append(M.el('p','Reserved · unpaid','market-chip'),M.button('Cancel reservation',()=>run(async()=>{if(!window.confirm('Cancel this reservation?'))return;await M.api('/preorders/cancel/'+r.product.id+'/'+actor.id,{method:'DELETE'});await load();message.textContent='Reservation cancelled.';}),'secondary'));mine.append(node);}
    M.empty(mine,'You have no reservations.');message.textContent='Listings refreshed.';
  }
  async function run(action){if(busy)return;busy=true;document.getElementById('refresh').disabled=true;const submit=form.querySelector('button[type=submit]');submit.disabled=true;try{await action();}catch(error){message.textContent=error.message;document.getElementById('login').hidden=!/sign in/i.test(error.message);}finally{busy=false;submit.disabled=false;document.getElementById('refresh').disabled=false;}}
  form.addEventListener('submit',e=>{e.preventDefault();run(async()=>{await M.api('/products/preOrderUpload',{method:'POST',body:new FormData(form)});form.reset();await load();message.textContent='Harvest listing published.';});});
  document.getElementById('refresh').addEventListener('click',()=>run(load));run(load);
})();
