(async function(){
  const M=window.Market,list=document.getElementById('wonList'),message=document.getElementById('message');
  try{
    const wins=await M.api('/auctions/won');
    for(const a of wins){const node=M.card(a);node.append(M.el('p','Winning bid: '+M.money.format(a.highestBid),'market-price'),M.el('p','Closed (server time): '+M.date(a.endTime)),M.el('p','Payment not available.','market-chip'));list.append(node);}
    M.empty(list,'You have not won any auctions yet.');message.textContent=wins.length+' winning auction(s).';
  }catch(error){message.textContent=error.message;document.getElementById('login').hidden=!/sign in/i.test(error.message);}
})();
