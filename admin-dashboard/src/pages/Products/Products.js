import React, { useState, useEffect } from 'react';
import { productAPI } from '../../services/api';
import ProductModal from './ProductModal';
import './Products.css';

const Products = () => {
  const [products, setProducts] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [showModal, setShowModal] = useState(false);
  const [editingProduct, setEditingProduct] = useState(null);
  const [searchTerm, setSearchTerm] = useState('');
  const [notice,setNotice] = useState('');
  const [deleting,setDeleting] = useState(null);

  useEffect(() => {
    fetchProducts();
  }, []);

  const fetchProducts = async () => {
    try {
      setLoading(true);
      setError(null);
      const response = await productAPI.getAllProducts();
      setProducts(response.data);
    } catch (err) {
      setError('Failed to load products');
    } finally {
      setLoading(false);
    }
  };

  const handleAddProduct = () => {
    setEditingProduct(null);
    setShowModal(true);
  };

  const handleEditProduct = (product) => {
    setEditingProduct(product);
    setShowModal(true);
  };

  const handleDeleteProduct = async (product) => {
    if (deleting !== null || !window.confirm('Permanently delete "' + product.name + '"? Linked products cannot be deleted.')) return;
    setDeleting(product.id);
    setNotice('');
    try {
      await productAPI.deleteProduct(product.id,product.version);
      setProducts(previous=>previous.filter(item=>item.id!==product.id));
      setNotice('Product deleted.');
    } catch (err) {
      await fetchProducts();
      setNotice(err.response?.status===409?'Product changed or is linked to existing purchases or carts. Review current stock; set stock to zero instead if needed.':'Delete could not be confirmed. Review the refreshed list.');
    } finally {setDeleting(null);}
  };

  const handleSaveProduct = async (productData) => {
    try {
      if (editingProduct) {
        const response = await productAPI.updateProduct(editingProduct.id, {...productData,expectedVersion:editingProduct.version});
        setProducts(previous=>previous.map(product => 
          product.id === editingProduct.id ? response.data : product
        ));
      } else {
        const response = await productAPI.createProduct(productData);
        setProducts(previous=>[response.data,...previous]);
      }
      setShowModal(false);
      setNotice('Product saved.');
    } catch (err) {
      throw new Error(err.response?.status===409 ? 'Product changed. Cancel and refresh to review current stock before saving.' : err.response?.status===400 ? 'Check required fields, price, stock and image URL.' : 'Product save could not be confirmed. Refresh before retrying.');
    }
  };

  const filteredProducts = products.filter(product =>
    product.name?.toLowerCase().includes(searchTerm.toLowerCase()) ||
    product.description?.toLowerCase().includes(searchTerm.toLowerCase())
  );

  if (loading) {
    return <div className="loading">Loading products...</div>;
  }

  if (error) {
    return <div className="error">{error} <button className="btn" onClick={fetchProducts}>Retry</button></div>;
  }

  return (
    <div className="products-page">
      <div className="page-header">
        <h1 className="page-title">Products</h1>
        <p className="page-subtitle">Manage live catalog details, prices and stock.</p>
      </div>

      {notice && <p role="status">{notice}</p>}
      <div className="actions-bar">
        <input
          type="text"
          placeholder="Search products..." aria-label="Search products"
          className="search-input"
          value={searchTerm}
          onChange={(e) => setSearchTerm(e.target.value)}
        />
        <button className="btn" onClick={fetchProducts} disabled={deleting!==null}>Refresh</button>
        <button className="btn btn-primary" onClick={handleAddProduct} disabled={deleting!==null}>
          Add Product
        </button>
      </div>

      {filteredProducts.length > 0 ? (
        <div className="table-container">
          <table className="table">
            <thead>
              <tr>
                <th>Name</th>
                <th>Description</th>
                <th>Price</th>
                <th>Stock</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {filteredProducts.map((product) => (
                <tr key={product.id}>
                  <td>{product.name}</td>
                  <td>{product.description}</td>
                  <td>₹{product.price}</td>
                  <td>
                    <span className={`stock-badge ${product.stock > 10 ? 'stock-good' : product.stock > 0 ? 'stock-low' : 'stock-out'}`}>
                      {product.stock}
                    </span>
                  </td>
                  <td>
                    <div className="action-buttons">
                      <button
                        className="btn btn-secondary btn-small"
                        onClick={() => handleEditProduct(product)} disabled={deleting!==null}
                      >
                        Edit
                      </button>
                      <button
                        className="btn btn-danger btn-small"
                        onClick={() => handleDeleteProduct(product)} disabled={deleting!==null}
                      >
                        {deleting===product.id?'Deleting…':'Delete'}
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : (
        <div className="empty-state">
          <h3>No products found</h3>
          <p>
            {searchTerm
              ? 'No products match your search criteria.'
              : 'Start by adding your first product to the catalog.'
            }
          </p>
        </div>
      )}

      {showModal && (
        <ProductModal
          product={editingProduct}
          onSave={handleSaveProduct}
          onClose={() => setShowModal(false)}
        />
      )}
    </div>
  );
};

export default Products;
