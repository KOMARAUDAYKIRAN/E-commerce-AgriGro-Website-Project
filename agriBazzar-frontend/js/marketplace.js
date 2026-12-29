(function(){
  const base=(window.AGRIGRO_API_BASE_URL || 'http://localhost:8083').replace(/\/$/,'');
  const money=new Intl.NumberFormat('en-IN',{style:'currency',currency:'INR'});
  function el(tag,text,className){const node=document.createElement(tag);if(text!=null)node.textContent=String(text);if(className)node.className=className;return node;}
  function button(text,action,className){const node=el('button',text,className);node.type='button';node.addEventListener('click',action);return node;}
  function image(url,title){if(typeof url!=='string')return null;let src;if(/^https?:\/\//i.test(url))src=url;else if(url.startsWith('/')&&!url.startsWith('//')&&!url.includes('\\'))src=base+url;if(!src)return null;const node=el('img');node.src=src;node.alt=String(title||'Produce');node.loading='lazy';return node;}
  async function api(path,options={}){
    const jwt=localStorage.getItem('jwt');
    if(!jwt)throw new Error('Sign in to use this feature.');
    const response=await fetch(base+'/api'+path,{...options,headers:{...options.headers,Authorization:'Bearer '+jwt},cache:'no-store'});
    if(!response.ok) {
      const text=response.status===401||response.status===403?'Sign in again or check your account permissions.':response.status===409?'This action conflicts with current data. Refresh and review availability, ownership or status.':response.status===413?'Image is too large. Choose a file under 5 MB.':response.status===400?'Check the required fields, date, amount or image.':'Request failed. Please refresh and try again.';
      const error=new Error(text);error.status=response.status;throw error;
    }
    return response.status===204?null:response.json();
  }
  const json=(method,data)=>({method,headers:{'Content-Type':'application/json'},body:JSON.stringify(data)});
  function card(product){const node=el('article',null,'market-card');const img=image(product.imageUrl,product.name||product.title);if(img)node.append(img);node.append(el('h3',product.name||product.title||'Untitled'));return node;}
  function empty(list,message){if(!list.children.length)list.append(el('p',message,'market-empty'));}
  function date(value){return value?String(value).replace('T',' ').slice(0,19):'Unavailable';}
  window.Market={api,json,el,button,image,card,empty,date,money};
})();
