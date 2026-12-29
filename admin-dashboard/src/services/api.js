import {request} from './orderApi';

export {orderAPI} from './orderApi';

export const productAPI = {
  getAllProducts: () => request('GET','/products'),
  getProductById: id => request('GET','/products/' + encodeURIComponent(id)),
  createProduct: product => request('POST','/products',product),
  updateProduct: (id, product) => request('PUT','/products/' + encodeURIComponent(id),product),
  deleteProduct: (id, version) => request('DELETE','/products/' + encodeURIComponent(id) + '?expectedVersion=' + encodeURIComponent(version))
};

export const userAPI = {
  getAllUsers: () => request('GET','/users'),
  getUserById: id => request('GET','/users/' + encodeURIComponent(id)),
  createUser: user => request('POST','/users',user),
  updateUser: (id, user) => request('PUT','/users/' + encodeURIComponent(id),user),
  updateStatus: (id, blocked, expectedVersion) => request('PUT','/users/' + encodeURIComponent(id) + '/status',{blocked,expectedVersion})
};
