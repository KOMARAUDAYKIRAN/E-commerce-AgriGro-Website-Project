(function(){
  const M=window.Market,form=document.getElementById('auctionForm'),list=document.getElementById('auctionList'),message=document.getElementById('message');let busy=false;
  async function load(){
    const account=await M.api('/account/me');form.hidden=account.role!=='FARMER';
    const auctions=await M.api('/auctions/getAll');list.replaceChildren();
    for(const a of auctions.filter(a=>a.status==='ONGOING'||a.owned)){
      const node=M.card(a);node.append(M.el('p',a.owned?'Your auction · '+a.status:a.status,'market-chip'),
        M.el('p','Starting price: '+M.money.format(a.startingPrice)),M.el('p',(a.hasBids?'Highest bid: ':'Minimum bid: ')+M.money.format(a.highestBid),'market-price'),
        M.el('p','Closes (server time): '+M.date(a.endTime)));
      if(a.leading && a.status==='ONGOING')node.append(M.el('p','You are currently leading.'));
      if(!a.owned&&a.status==='ONGOING'){
        const input=M.el('input');input.type='number';input.min=(a.hasBids?(Math.round(a.highestBid*100)+1)/100:a.startingPrice).toFixed(2);input.step='.01';input.placeholder='Bid amount (₹)';input.setAttribute('aria-label','Bid amount for '+a.title);
        const actions=M.el('div',null,'market-actions');actions.append(input,M.button('Place bid',()=>run(async()=>{if(!input.value||!input.checkValidity())throw new Error('Enter a valid bid at or above the minimum.');if(!window.confirm('Confirm bid of '+M.money.format(input.value)+'?'))return;await M.api('/auctions/bid/'+a.id,M.json('POST',{bidAmount:input.value}));await load();message.textContent='Bid accepted.';})));node.append(actions);
      }
      list.append(node);
    }
    M.empty(list,'No live auctions yet.');message.textContent='Auction list refreshed.';
  }
  async function run(action){if(busy)return;busy=true;document.getElementById('refresh').disabled=true;const submit=form.querySelector('button[type=submit]');submit.disabled=true;try{await action();}catch(error){message.textContent=error.message;document.getElementById('login').hidden=!/sign in/i.test(error.message);}finally{busy=false;submit.disabled=false;document.getElementById('refresh').disabled=false;}}
  form.addEventListener('submit',event=>{event.preventDefault();run(async()=>{await M.api('/auctions/upload',{method:'POST',body:new FormData(form)});form.reset();await load();message.textContent='Auction created.';});});
  document.getElementById('refresh').addEventListener('click',()=>run(load));run(load);
})();
