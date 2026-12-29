(async function () {
  const id = new URLSearchParams(window.location.search).get('id');
  const token = localStorage.getItem('jwt');
  const status = document.getElementById('status');
  const money = new Intl.NumberFormat('en-IN', {style:'currency',currency:'INR'});
  const base = (window.AGRIGRO_API_BASE_URL || 'http://localhost:8083').replace(/\/$/, '');
  try {
    if (!token || !id || !/^\d+$/.test(id)) throw new Error('Sign in to view a valid order.');
    const response = await fetch(base + '/api/orders/' + encodeURIComponent(id), {
      headers:{Authorization:'Bearer ' + token}, cache:'no-store'
    });
    if (!response.ok) throw new Error(response.status === 401 || response.status === 403
      ? 'Sign in again to view this order.' : 'Order could not be retrieved.');
    const order = await response.json();
    if (String(order.id) !== id) throw new Error('Order could not be verified.');
    document.getElementById('heading').textContent = 'Order #' + order.id;
    status.textContent = order.status === 'pending' ? 'Order placed successfully.' : 'Order details retrieved.';
    document.getElementById('order-number').textContent = 'Order reference: #' + order.id;
    document.getElementById('payment-status').textContent = order.paymentStatus === 'unpaid'
      ? 'Payment status: unpaid. No online payment was collected.' : 'Payment status: unknown.';
    const body = document.getElementById('order-items');
    for (const item of order.items || []) {
      const row = body.insertRow();
      for (const value of [item.productName,item.quantity,money.format(item.unitPrice),money.format(item.lineTotal)]) {
        row.insertCell().textContent = String(value);
      }
    }
    if (!order.items?.length) {
      const cell = body.insertRow().insertCell();
      cell.colSpan = 4;
      cell.textContent = 'Historical item quantities and prices are not available.';
    }
    document.getElementById('order-total').textContent = money.format(order.totalAmount);
    document.getElementById('receipt').hidden = false;
  } catch (error) {
    status.textContent = error.message;
  }
})();
