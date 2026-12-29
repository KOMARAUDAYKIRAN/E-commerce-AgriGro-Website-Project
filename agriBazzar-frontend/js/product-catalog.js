document.addEventListener('DOMContentLoaded', () => {
  const grid = document.getElementById('product-grid');
  const search = document.getElementById('search-input');
  const status = document.getElementById('catalog-status');
  const apiBase = (window.AGRIGRO_API_BASE_URL || 'http://localhost:8083').replace(/\/$/, '');
  let products = [];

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
      showMessage('No matching products yet. Try another search.');
      return;
    }
    for (const item of filtered) {
      const card = document.createElement('article');
      card.className = 'product-card';
      const image = document.createElement('img');
      image.className = 'product-image';
      image.alt = item.name ? String(item.name) : 'Agricultural product';
      image.loading = 'lazy';
      const imageUrl = item.imageUrl || item.imageURL;
      if (typeof imageUrl === 'string' && /^(https?:\/\/|\/)/i.test(imageUrl)) {
        image.src = imageUrl;
      } else {
        image.classList.add('product-image-placeholder');
        image.alt = '';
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
      products = data;
      render();
    })
    .catch(error => {
      console.error('Catalog request failed:', error);
      status.textContent = 'Products unavailable';
      showMessage('We could not load the catalog. Please try again when the service is available.', 'error-message');
    });
});
