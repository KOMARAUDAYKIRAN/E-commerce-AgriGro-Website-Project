import {productAPI,userAPI} from './api';
import {request} from './orderApi';
jest.mock('./orderApi',()=>({request:jest.fn(),orderAPI:{}}));

beforeEach(()=>request.mockReset());
test('product CRUD uses live authenticated request with version',async()=>{
  request.mockResolvedValue({data:{id:5,version:7}});
  const record={name:'Crop',price:'12.50',stock:2,expectedVersion:7};
  await productAPI.getAllProducts();
  await productAPI.createProduct({name:'Crop'});
  await productAPI.updateProduct(5,record);
  await productAPI.deleteProduct(5,7);
  expect(request.mock.calls).toEqual([
    ['GET','/products'],['POST','/products',{name:'Crop'}],
    ['PUT','/products/5',record],['DELETE','/products/5?expectedVersion=7']
  ]);
});
test('user updates and account blocking send server-side version',async()=>{
  request.mockResolvedValue({data:{id:4,status:'blocked'}});
  await userAPI.getAllUsers();
  const record={username:'farmer',role:'FARMER',expectedVersion:1};
  await userAPI.updateUser(4,record);
  await userAPI.updateStatus(4,true,2);
  expect(request.mock.calls).toEqual([
    ['GET','/users'],['PUT','/users/4',record],['PUT','/users/4/status',{blocked:true,expectedVersion:2}]
  ]);
});
test('backend errors are not replaced by demo data',async()=>{
  request.mockRejectedValue(new Error('Backend unavailable'));
  await expect(productAPI.getAllProducts()).rejects.toThrow('Backend unavailable');
  await expect(userAPI.getAllUsers()).rejects.toThrow('Backend unavailable');
});
