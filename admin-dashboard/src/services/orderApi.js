import axios from 'axios';

const tokenKey = 'agrigro.admin.jwt';
const baseURL = (process.env.REACT_APP_API_BASE_URL || 'http://localhost:8083/api').replace(/\/$/, '');
const client = axios.create({baseURL, timeout:15000, headers:{'Content-Type':'application/json'}});

export function getAdminToken() { return sessionStorage.getItem(tokenKey); }
export function clearAdminSession() { sessionStorage.removeItem(tokenKey); }
function authorization(token) { return {headers:{Authorization:'Bearer ' + token}}; }

export async function verifyAdmin(token) {
  const {data} = await client.get('/orders/admin/session', authorization(token));
  if (!data?.username) throw new Error('Admin verification failed');
  return data.username;
}

export async function signInAdmin(username, password) {
  const {data} = await client.post('/login', {username,password});
  if (!data?.jwt) throw new Error('Sign-in failed');
  const verifiedName = await verifyAdmin(data.jwt);
  sessionStorage.setItem(tokenKey, data.jwt);
  return verifiedName;
}

export async function request(method, path, body) {
  const token = getAdminToken();
  if (!token) {
    window.dispatchEvent(new Event('agrigro-admin-session-expired'));
    throw new Error('Admin sign-in required');
  }
  try {
    return await client.request({method,url:path,data:body,...authorization(token)});
  } catch (error) {
    if ((error.response?.status === 401 || error.response?.status === 403) && getAdminToken() === token) {
      clearAdminSession();
      window.dispatchEvent(new Event('agrigro-admin-session-expired'));
    }
    throw error;
  }
}
export const orderAPI = {
  getAllOrders: () => request('GET','/orders'),
  getOrderById: id => request('GET','/orders/' + encodeURIComponent(id)),
  placeOrder: (userId, productIds) => request('POST','/orders/place?userId=' + encodeURIComponent(userId),productIds),
  updateOrderStatus: (id, expectedStatus, status) => request('PUT','/orders/' + encodeURIComponent(id) + '/status',{expectedStatus,status})
};
