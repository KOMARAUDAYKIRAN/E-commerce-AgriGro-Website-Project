(function () {
  const base = (window.AGRIGRO_API_BASE_URL || 'http://localhost:8083').replace(/\/$/, '');
  const currency = new Intl.NumberFormat('en-IN', {style:'currency',currency:'INR'});
  const list = document.getElementById('orders-list');
  const message = document.getElementById('orders-message');
  const pagination = document.getElementById('orders-pagination');
  const prev = document.getElementById('orders-prev');
  const next = document.getElementById('orders-next');
  const refresh = document.getElementById('refresh-orders');
  const login = document.getElementById('orders-login');
  const pageLabel = document.getElementById('orders-page');
  const statusLabels = {pending:'Pending', processing:'Processing', shipped:'Shipped', delivered:'Delivered', unknown:'Unknown (legacy)'};
  let page = 0;
  let busy = false;
  let hasNext = false;
  function element(tag, text, className) {
    const node = document.createElement(tag);
    if (text != null) node.textContent = String(text);
    if (className) node.className = className;
    return node;
  }
  function date(value) {
    if (!value) return 'Date unavailable';
    const parsed = new Date(value);
    return Number.isNaN(parsed.getTime()) ? 'Date unavailable' : parsed.toLocaleString('en-IN');
  }
  function render(order) {
    const card = element('article', null, 'order-card');
    const top = element('div', null, 'order-top');
    const title = element('div');
    title.append(element('h2', 'Order #' + order.id), element('p', date(order.orderDate)));
    const badge = element('span', statusLabels[order.status] || 'Unknown', 'order-chip');
    badge.dataset.status = order.status;
    top.append(title, badge);
    const items = element('ul', null, 'order-items');
    if (order.items?.length) {
      for (const item of order.items) {
        const row = element('li');
        row.append(element('span', item.productName + ' × ' + item.quantity), element('span', currency.format(item.lineTotal)));
        items.append(row);
      }
    } else {
      for (const product of order.products || []) items.append(element('li', product.name));
      items.append(element('li', 'Historical quantities and prices are unavailable.'));
    }
    const bottom = element('div', null, 'order-bottom');
    const totals = element('div');
    totals.append(element('strong', currency.format(order.totalAmount)), element('p', 'Payment: ' + (order.paymentStatus || 'unknown')));
    const link = element('a', 'View details', 'order-link');
    link.href = 'OrderConfirmation.html?id=' + encodeURIComponent(order.id);
    bottom.append(totals, link);
    card.append(top, items, bottom);
    return card;
  }
  function sync() {
    prev.disabled = busy || page === 0;
    next.disabled = busy || !hasNext;
    refresh.disabled = busy;
  }
  async function load(targetPage) {
    if (busy) return;
    busy = true;
    sync();
    list.replaceChildren();
    pagination.hidden = true;
    login.hidden = true;
    message.textContent = 'Loading orders…';
    try {
      const token = localStorage.getItem('jwt');
      if (!token) throw new Error('Sign in to view your order history.');
      const response = await fetch(base + '/api/orders/me?page=' + targetPage + '&size=20', {
        headers:{Authorization:'Bearer ' + token}, cache:'no-store'
      });
      if (response.status === 401 || response.status === 403) throw new Error('Sign in again to access your orders.');
      if (!response.ok) throw new Error('Orders could not be loaded. Try Refresh.');
      const data = await response.json();
      if (!Array.isArray(data.orders) || data.page !== targetPage) throw new Error('Order history response was invalid.');
      page = data.page;
      hasNext = Boolean(data.hasNext);
      for (const order of data.orders) list.append(render(order));
      message.textContent = data.orders.length ? data.totalOrders + ' order(s) in your account.'
        : page === 0 ? 'No orders yet. Browse products to place your first order.' : 'No orders on this page.';
      pageLabel.textContent = 'Page ' + (page + 1);
      pagination.hidden = page === 0 && !hasNext;
    } catch (error) {
      message.textContent = error.message;
      login.hidden = !/sign in/i.test(error.message);
    } finally {
      busy = false;
      sync();
    }
  }
  prev.addEventListener('click', () => load(Math.max(0, page - 1)));
  next.addEventListener('click', () => load(page + 1));
  refresh.addEventListener('click', () => load(0));
  async function showAccount() {
    const label = document.getElementById('orders-account');
    const token = localStorage.getItem('jwt');
    if (!label || !token) return;
    try {
      const response = await fetch(base + '/api/account/me', {
        headers: {Authorization:'Bearer ' + token}, cache:'no-store'
      });
      if (!response.ok || token !== localStorage.getItem('jwt')) return;
      const account = await response.json();
      if (!Number.isSafeInteger(account.id) || account.id < 1 || !account.username) return;
      label.textContent = account.username + ' · Account #' + account.id + ' · ' + account.role;
      label.hidden = false;
    } catch {
      // The order list remains usable if the profile cannot be loaded.
    }
  }
  showAccount();
  load(0);
})();
