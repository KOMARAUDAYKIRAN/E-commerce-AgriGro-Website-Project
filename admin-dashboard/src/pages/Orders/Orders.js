import React, { useState, useEffect, useCallback } from 'react';
import { orderAPI } from '../../services/api';
import './Orders.css';

const nextStatus = {pending:'processing', processing:'shipped', shipped:'delivered'};
const statusLabels = {pending:'Pending',processing:'Processing',shipped:'Shipped',delivered:'Delivered',unknown:'Unknown (legacy)'};
const money = new Intl.NumberFormat('en-IN',{style:'currency',currency:'INR'});

const Orders = () => {
  const [orders,setOrders] = useState([]);
  const [loading,setLoading] = useState(true);
  const [error,setError] = useState('');
  const [notice,setNotice] = useState('');
  const [searchTerm,setSearchTerm] = useState('');
  const [statusFilter,setStatusFilter] = useState('all');
  const [saving,setSaving] = useState(null);

  const fetchOrders = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const response = await orderAPI.getAllOrders();
      setOrders(response.data);
    } catch (err) {
      setOrders([]);
      setError('Failed to load live orders. Check the backend connection and try Refresh.');
    } finally {setLoading(false);}
  },[]);
  useEffect(()=>{fetchOrders();},[fetchOrders]);

  async function advance(order) {
    const target = nextStatus[order.status];
    if (!target || saving !== null) return;
    if (!window.confirm('Update order #' + order.id + ' to ' + statusLabels[target] + '?')) return;
    setSaving(order.id);
    setNotice('');
    try {
      const {data} = await orderAPI.updateOrderStatus(order.id,order.status,target);
      setOrders(previous=>previous.map(item=>item.id===data.id?data:item));
      setNotice('Order #' + data.id + ' updated to ' + statusLabels[data.status] + '.');
    } catch (err) {
      await fetchOrders();
      setNotice(err.response?.status === 409
        ? 'This order changed or the transition is invalid. Review the refreshed list.'
        : 'Status could not be confirmed. Review the refreshed list.');
    } finally {setSaving(null);}
  }

  const filtered = orders.filter(order =>
    (String(order.id).includes(searchTerm) || String(order.orderDate || '').includes(searchTerm)
      || String(order.user?.username || '').toLowerCase().includes(searchTerm.toLowerCase()))
    && (statusFilter === 'all' || order.status === statusFilter));

  return <div className="orders-page">
    <div className="page-header"><h1 className="page-title">Orders</h1><p className="page-subtitle">Track live fulfillment. Updates do not record payment.</p></div>
    <div className="actions-bar">
      <input className="search-input" aria-label="Search orders" placeholder="Search order ID, customer or date" value={searchTerm} onChange={e=>setSearchTerm(e.target.value)}/>
      <select className="form-select" aria-label="Filter by fulfillment status" value={statusFilter} onChange={e=>setStatusFilter(e.target.value)}>
        <option value="all">All statuses</option>
        {Object.entries(statusLabels).map(([key,label])=><option key={key} value={key}>{label}</option>)}
      </select>
      <button className="btn" disabled={loading || saving!==null} onClick={fetchOrders}>Refresh</button>
    </div>
    {notice && <p role="status">{notice}</p>}
    {loading ? <div className="loading">Loading orders…</div> : error ? <div role="alert" className="error">{error}</div> : filtered.length ? (
      <div className="table-container"><table className="table">
        <thead><tr><th>Order ID</th><th>Customer</th><th>Date</th><th>Amount</th><th>Status</th><th>Payment</th><th>Next action</th></tr></thead>
        <tbody>{filtered.map(order=><tr key={order.id}>
          <td>#{order.id}</td><td>{order.user?.username || 'Unknown'}</td><td>{order.orderDate ? new Date(order.orderDate).toLocaleString():'—'}</td>
          <td>{money.format(order.totalAmount)}</td>
          <td><span className={'status-badge status-'+order.status}>{statusLabels[order.status] || 'Unknown'}</span></td>
          <td>{order.paymentStatus || 'unknown'}</td>
          <td>{nextStatus[order.status] ? <button className="btn btn-small" disabled={saving!==null} onClick={()=>advance(order)}>
            {saving===order.id?'Saving…':'Mark '+statusLabels[nextStatus[order.status]]}
          </button> : '—'}</td>
        </tr>)}</tbody>
      </table></div>
    ) : <div className="empty-state"><h3>No orders found</h3><p>{searchTerm || statusFilter!=='all'?'No matching orders.':'Orders appear here when customers place them.'}</p></div>}
  </div>;
};
export default Orders;
