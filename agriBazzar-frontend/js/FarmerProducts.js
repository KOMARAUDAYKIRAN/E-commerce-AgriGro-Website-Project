(function(){
  const M=window.Market,form=document.getElementById('product-form'),list=document.getElementById('products'),message=document.getElementById('message');
  const area=document.getElementById('farmer-area'),login=document.getElementById('login'),refresh=document.getElementById('refresh');
  let editing=null,busy=false;
  function reset(){editing=null;form.reset();document.getElementById('form-title').textContent='Add product';document.getElementById('cancel-edit').hidden=true;}
  function edit(product){editing=product;for(const key of ['name','description','price','stock','imageUrl'])form.elements[key].value=product[key]??'';document.getElementById('form-title').textContent='Edit '+product.name;document.getElementById('cancel-edit').hidden=false;form.scrollIntoView({block:'start'});}
  async function load(){
    const account=await M.api('/account/me');
    if(account.role!=='FARMER'){area.hidden=true;message.textContent='A farmer account is required. Contact the marketplace administrator.';return;}
    const products=await M.api('/farmer/products');area.hidden=false;list.replaceChildren();
    for(const product of products.filter(p=>!p.expectedHarvestDate)){
      const node=M.card(product);node.append(M.el('p',product.description),M.el('p',M.money.format(product.price),'market-price'),M.el('p','Stock: '+product.stock));
      const actions=M.el('div',null,'market-actions');
      actions.append(M.button('Edit',()=>{if(!busy)edit(product);},'secondary'),M.button('Delete',()=>run(async()=>{if(!window.confirm('Delete this product? Linked records will be protected.'))return;await M.api('/farmer/products/'+product.id+'?expectedVersion='+product.version,{method:'DELETE'});reset();await load();message.textContent='Product deleted.';}),'danger'));
      node.append(actions);list.append(node);
    }
    M.empty(list,'No listings yet. Add a product to get started.');
    message.textContent='Your products are up to date.';
  }
  async function run(action){if(busy)return;busy=true;refresh.disabled=true;const submit=form.querySelector('button[type=submit]');submit.disabled=true;try{await action();}catch(error){message.textContent=error.message;login.hidden=!/sign in/i.test(error.message);}finally{busy=false;refresh.disabled=false;submit.disabled=false;}}
  form.addEventListener('submit',event=>{event.preventDefault();run(async()=>{const data=Object.fromEntries(new FormData(form));data.stock=Number(data.stock);if(editing)data.expectedVersion=editing.version;await M.api('/farmer/products'+(editing?'/'+editing.id:''),M.json(editing?'PUT':'POST',data));reset();await load();message.textContent='Product saved.';});});
  document.getElementById('cancel-edit').addEventListener('click',reset);
  refresh.addEventListener('click',()=>run(async()=>{reset();await load();}));
  run(load);
})();
