document.addEventListener('DOMContentLoaded', () => {
  const grid = document.getElementById('product-grid');
  const search = document.getElementById('search-input');
  const status = document.getElementById('catalog-status');
  const apiBase = (window.AGRIGRO_API_BASE_URL || 'http://localhost:8083').replace(/\/$/, '');
  let products = [];
  search.value = new URLSearchParams(window.location.search).get('q')?.slice(0, 100) || '';
  const cartStatus = document.getElementById('catalog-cart-status');
  const cartLink = document.getElementById('catalog-cart-link');
  const authenticated = () => Boolean(localStorage.getItem('jwt') && /^\d+$/.test(localStorage.getItem('userId') || ''));
  if (cartLink) cartLink.hidden = !authenticated();
  const loginLink = document.getElementById('catalog-login-link');
  if (loginLink) loginLink.hidden = authenticated();
  const announce = message => { if (cartStatus) cartStatus.textContent = message; };

  const addProductToCart = async (item, button) => {
    if (!authenticated()) {
      announce('Please sign in before adding products to your cart.');
      window.location.href = 'login.html';
      return;
    }
    const userId = localStorage.getItem('userId');
    button.disabled = true;
    button.textContent = 'Adding…';
    try {
      const headers = { Authorization: 'Bearer ' + localStorage.getItem('jwt') };
      const cartResponse = await fetch(apiBase + '/api/cart/' + encodeURIComponent(userId), {headers});
      if (!cartResponse.ok) throw new Error(cartResponse.status === 401 || cartResponse.status === 403 ? 'Session expired. Please sign in again.' : 'Could not access your cart.');
      const cart = await cartResponse.json();
      const existing = (cart.items || []).find(entry => Number(entry.product?.id) === Number(item.id));
      let response;
      if (existing) {
        response = await fetch(apiBase + '/api/cart-items/update/' + encodeURIComponent(existing.id), {
          method: 'PUT', headers: {...headers, 'Content-Type': 'application/json'},
          body: JSON.stringify({quantity: Number(existing.quantity) + 1})
        });
      } else {
        response = await fetch(apiBase + '/api/cart/add/' + encodeURIComponent(userId) + '?productId=' + encodeURIComponent(item.id) + '&quantity=1', {method:'POST', headers});
      }
      if (!response.ok) throw new Error(response.status === 401 || response.status === 403 ? 'Session expired. Please sign in again.' : 'Could not add this product. Please try again.');
      announce(String(item.name || 'Product') + ' added to cart.');
      button.textContent = 'Added ✓';
      if (cartLink) cartLink.hidden = false;
    } catch (error) {
      announce(error.message);
      if (/sign in/i.test(error.message) && loginLink) loginLink.hidden = false;
      button.textContent = 'Add to Cart';
    } finally { button.disabled = false; }
  };

  const showMessage = (message, className = 'catalog-message') => {
    grid.replaceChildren();
    const paragraph = document.createElement('p');
    paragraph.className = className;
    paragraph.textContent = message;
    grid.append(paragraph);
  };

  const render = () => {
    const term = search.value.trim().toLocaleLowerCase();
    const filtered = products.filter(item =>
      String(item.name || '').toLocaleLowerCase().includes(term) ||
      String(item.description || '').toLocaleLowerCase().includes(term)
    );
    status.textContent = filtered.length + ' product' + (filtered.length === 1 ? '' : 's') + ' found';
    grid.replaceChildren();
    if (!filtered.length) {
      showMessage(products.length === 0 ? 'No products have been published yet. Check back after farmer or administrator listings are added.' : 'No matching products. Try another search.');
      return;
    }
    for (const item of filtered) {
      const card = document.createElement('article');
      card.className = 'product-card';
      let image = document.createElement('img');
      image.className = 'product-image';
      image.alt = item.name ? String(item.name) : 'Agricultural product';
      image.loading = 'lazy';
      const imageUrl = item.imageUrl || item.imageURL;
      if (typeof imageUrl === 'string' && /^(https?:\/\/|\/)/i.test(imageUrl)) {
        image.src = imageUrl.startsWith('/') && !imageUrl.startsWith('//') ? apiBase + imageUrl : imageUrl;
      } else {
        image = document.createElement('div');
        image.className = 'product-image product-image-placeholder';
        image.setAttribute('aria-hidden','true');
        const symbols = [
          [/tomatoes/i,'🍅'], [/carrots/i,'🥕'], [/okra/i,'🌱'], [/coriander/i,'🌿'],
          [/compost/i,'🪴'], [/neem/i,'🍃'], [/trowel/i,'🧑‍🌾'], [/watering/i,'💧']
        ];
        image.textContent = symbols.find(([pattern]) => pattern.test(item.name))?.[1] || '🌾';
      }
      const info = document.createElement('div');
      info.className = 'product-info';
      const title = document.createElement('h3');
      title.className = 'product-name';
      title.textContent = item.name || 'Unnamed product';
      const description = document.createElement('p');
      description.className = 'product-description';
      description.textContent = item.description || 'Details coming soon.';
      const price = document.createElement('p');
      price.className = 'product-price';
      const amount = Number(item.price);
      price.textContent = item.price != null && Number.isFinite(amount)
        ? new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' }).format(amount)
        : 'Price on request';
      info.append(title, description, price);
      if (item.id != null) {
        const add = document.createElement('button');
        add.type = 'button';
        add.className = 'catalog-add-button';
        add.textContent = Number(item.stock) > 0 ? 'Add to Cart' : 'Out of stock';
        add.disabled = Number(item.stock) <= 0;
        add.setAttribute('aria-label', 'Add ' + String(item.name || 'product') + ' to cart');
        add.addEventListener('click', () => addProductToCart(item, add));
        info.append(add);
      }
      card.append(image, info);
      grid.append(card);
    }
  };

  search.addEventListener('input', render);
  showMessage('Loading available products…', 'loading-message');
  fetch(apiBase + '/api/products')
    .then(response => {
      if (!response.ok) throw new Error('HTTP ' + response.status);
      return response.json();
    })
    .then(data => {
      if (!Array.isArray(data)) throw new Error('Unexpected product response');
      products = data.filter(item => !item.expectedHarvestDate);
      render();
    })
    .catch(error => {
      console.error('Catalog request failed:', error);
      status.textContent = 'Products unavailable';
      showMessage('We could not load the catalog. Please try again when the service is available.', 'error-message');
    });
});
