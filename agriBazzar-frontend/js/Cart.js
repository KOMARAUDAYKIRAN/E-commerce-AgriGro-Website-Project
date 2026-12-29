// Set window.AGRIGRO_API_BASE_URL before this script for hosted deployments.
const cartApiBase = (window.AGRIGRO_API_BASE_URL || 'http://localhost:8083').replace(/\/$/, '');
const currency = new Intl.NumberFormat('en-IN', {style:'currency',currency:'INR'});
let currentCart = null;
let busy = false;
let reviewedCart = null;

function syncCheckoutButton() {
  const button = document.getElementById('checkout-button');
  if (button) button.disabled = busy || !reviewedCart;
  document.querySelectorAll('#cart-items button').forEach(control => { control.disabled = busy; });
  const retry = document.getElementById('cart-retry'); if (retry) retry.disabled = busy;
}

function cartMessage(message) {
  const status = document.getElementById('cart-status');
  if (status) status.textContent = message;
}
function cartFetch(path, options = {}) {
  const token = localStorage.getItem('jwt');
  if (!token) return Promise.reject(new Error('Please log in to use your cart.'));
  return fetch(cartApiBase + path, {
    ...options,
    headers: {...options.headers, Authorization: 'Bearer ' + token}
  }).then(response => {
    if (!response.ok) throw new Error(response.status === 401 || response.status === 403
      ? 'Your session is not authorized. Please sign in again.'
      : response.status === 409 ? 'Your cart, prices or available stock changed. Please review again.'
      : 'Request failed (HTTP ' + response.status + ').');
    return response;
  });
}
function getUserId() {
  const id = localStorage.getItem('userId');
  if (!id || !/^\d+$/.test(id)) throw new Error('Please log in to use your cart.');
  return id;
}
async function fetchCartByUserId(id) {
  const response = await cartFetch('/api/cart/' + encodeURIComponent(id));
  return response.json();
}
function renderCart(cart) {
  currentCart = cart;
  const body = document.getElementById('cart-items');
  const items = Array.isArray(cart.items) ? cart.items : [];
  const badge = document.querySelector('.cart-badge');
  if (badge) badge.textContent = String(items.length);
  if (!body) return;
  body.replaceChildren();
  let totalCents = 0;
  const quantities = {};
  let valid = items.length > 0;
  for (const item of items) {
    const product = item.product || {};
    const qty = Number(item.quantity);
    const price = Number(product.price);
    const id = String(product.id ?? '');
    const unitCents = Math.round((price + Number.EPSILON) * 100);
    const lineCents = unitCents * qty;
    if (!/^\d+$/.test(id) || id === '0' || !Number.isSafeInteger(qty) || qty < 1 ||
        !Number.isSafeInteger(unitCents) || unitCents < 0 || !Number.isSafeInteger(lineCents)) {
      valid = false;
    } else {
      quantities[id] = (quantities[id] || 0) + qty;
      totalCents += lineCents;
      if (!Number.isSafeInteger(totalCents) || quantities[id] > 2147483647) valid = false;
    }
    const lineTotal = Number.isFinite(lineCents) ? lineCents / 100 : 0;
    const row = document.createElement('tr');
    const imageCell = row.insertCell();
    const url = product.imageUrl || product.imageURL;
    if (typeof url === 'string' && /^(https?:\/\/|\/)/i.test(url)) {
      const img = document.createElement('img');
      img.src = url.startsWith('/') && !url.startsWith('//') ? cartApiBase + url : url;
      img.alt = String(product.name || 'Product');
      img.width = 76;
      img.height = 76;
      img.loading = 'lazy';
      imageCell.append(img);
    } else {
      imageCell.textContent = '🌿';
    }
    row.insertCell().textContent = String(product.name || 'Product');
    row.insertCell().textContent = Number.isFinite(price) ? currency.format(unitCents / 100) : '—';
    const quantityCell = row.insertCell();
    const decrease = document.createElement('button');
    decrease.className = 'changequantity';
    decrease.type = 'button';
    decrease.textContent = '−';
    decrease.setAttribute('aria-label', 'Decrease ' + String(product.name || 'product') + ' quantity');
    decrease.addEventListener('click', () => changeQuantity(item.id, -1));
    const count = document.createElement('span');
    count.className = 'quantity-value';
    count.textContent = String(item.quantity);
    const increase = document.createElement('button');
    increase.className = 'changequantity';
    increase.type = 'button';
    increase.textContent = '+';
    increase.setAttribute('aria-label', 'Increase ' + String(product.name || 'product') + ' quantity');
    increase.addEventListener('click', () => changeQuantity(item.id, 1));
    quantityCell.append(decrease, count, increase);
    row.insertCell().textContent = currency.format(lineTotal);
    const removeCell = row.insertCell();
    const remove = document.createElement('button');
    remove.type = 'button';
    remove.className = 'remove';
    remove.textContent = 'Remove';
    remove.addEventListener('click', () => removeFromCart(item.id));
    removeCell.append(remove);
    ['Image','Name','Price','Quantity','Total','Remove'].forEach((label,index)=>{row.cells[index].dataset.label=label;});
    body.append(row);
  }
  document.getElementById('total-amount').textContent = currency.format(totalCents / 100);
  reviewedCart = valid ? {quantities, expectedTotal:(totalCents / 100).toFixed(2)} : null;
  syncCheckoutButton();
  cartMessage(items.length ? (valid ? items.length + ' item(s) in your cart.' : 'Some cart details are invalid. Refresh or remove the affected items.') : 'Your cart is empty. Browse products to get started.');
}
async function loadCart() {
  try {
    const cart = await fetchCartByUserId(getUserId());
    renderCart(cart);
    const login = document.getElementById('cart-login'); if (login) login.hidden = true;
  } catch (error) {
    console.error('Cart loading failed:', error);
    currentCart = null;
    document.getElementById('cart-items')?.replaceChildren();
    const total = document.getElementById('total-amount');
    if (total) total.textContent = currency.format(0);
    reviewedCart = null;
    syncCheckoutButton();
    cartMessage(error.message);
    const login = document.getElementById('cart-login'); if (login) login.hidden = !/sign in|log in|session/i.test(error.message);
  }
}
async function mutateCart(operation) {
  if (busy) return;
  busy = true;
  syncCheckoutButton();
  cartMessage('Updating your cart…');
  try {
    await operation();
    await loadCart();
  } catch (error) {
    console.error('Cart update failed:', error);
    cartMessage(error.message);
  } finally {
    busy = false;
    syncCheckoutButton();
  }
}
async function changeQuantity(itemId, delta) {
  await mutateCart(async () => {
    const item = currentCart?.items?.find(entry => Number(entry.id) === Number(itemId));
    if (!item) throw new Error('Cart item not found. Refresh your cart.');
    const next = Number(item.quantity) + delta;
    if (next < 1) {
      await cartFetch('/api/cart/remove/' + encodeURIComponent(itemId), {method:'DELETE'});
    } else {
      await cartFetch('/api/cart-items/update/' + encodeURIComponent(itemId), {
        method:'PUT',headers:{'Content-Type':'application/json'},
        body:JSON.stringify({quantity:next})
      });
    }
  });
}
async function removeFromCart(itemId) {
  await mutateCart(() => cartFetch('/api/cart/remove/' + encodeURIComponent(itemId), {method:'DELETE'}));
}
async function addToCart(productId) {
  await mutateCart(async () => {
    const userId = getUserId();
    const cart = await fetchCartByUserId(userId);
    const item = (cart.items || []).find(entry => Number(entry.product?.id) === Number(productId));
    if (item) {
      await cartFetch('/api/cart-items/update/' + encodeURIComponent(item.id), {
        method:'PUT',headers:{'Content-Type':'application/json'},
        body:JSON.stringify({quantity:Number(item.quantity) + 1})
      });
    } else {
      await cartFetch('/api/cart/add/' + encodeURIComponent(userId) +
        '?productId=' + encodeURIComponent(productId) + '&quantity=1', {method:'POST'});
    }
  });
}
async function updateCartBadge() {
  try {
    const cart = await fetchCartByUserId(getUserId());
    const badge = document.querySelector('.cart-badge');
    if (badge) badge.textContent = String((cart.items || []).length);
  } catch (error) { console.warn('Cart badge unavailable:', error.message); }
}
async function checkout() {
  if (busy || !reviewedCart) return;
  if (!window.confirm('Place this unpaid order for ' + currency.format(Number(reviewedCart.expectedTotal)) + '? No online payment will be collected.')) return;
  busy = true;
  syncCheckoutButton();
  cartMessage('Placing your order…');
  try {
    const response = await cartFetch('/api/orders/checkout', {
      method:'POST', headers:{'Content-Type':'application/json'},
      body:JSON.stringify(reviewedCart)
    });
    const receipt = await response.json();
    if (!Number.isSafeInteger(receipt.id) || receipt.id <= 0) throw new Error('Order response could not be confirmed.');
    window.location.assign('OrderConfirmation.html?id=' + encodeURIComponent(receipt.id));
  } catch (error) {
    reviewedCart = null;
    await loadCart();
    cartMessage('Checkout could not be confirmed. Review the refreshed cart. If it is empty, the order may already have been placed. ' + error.message);
  } finally {
    busy = false;
    syncCheckoutButton();
  }
}

document.addEventListener('DOMContentLoaded', () => {
  document.getElementById('checkout-button')?.addEventListener('click', checkout);
  document.getElementById('cart-retry')?.addEventListener('click',()=>mutateCart(async()=>{}));
  loadCart();
});
