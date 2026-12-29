import React, { useState, useEffect } from 'react';
import {useModalFocus} from '../../components/useModalFocus';

const ProductModal = ({ product, onSave, onClose }) => {
  const [formData, setFormData] = useState({
    name: '',
    description: '',
    price: 0,
    stock: 0,
    imageUrl: ''
  });
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);
  const {dialog,onKeyDown} = useModalFocus(onClose,loading);

  useEffect(() => {
    if (product) {
      setFormData({
        name: product.name || '',
        description: product.description || '',
        price: product.price || 0,
        stock: product.stock || 0,
        imageUrl: product.imageUrl || ''
      });
    }
  }, [product]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    
    if (!formData.name.trim()) {
      setError('Product name is required');
      return;
    }
    
    if (!Number.isFinite(Number(formData.price)) || Number(formData.price) < 0 || !Number.isInteger(Number(formData.stock)) || Number(formData.stock) < 0) {
      setError('Price and whole-number stock must be nonnegative');
      return;
    }

    try {
      setLoading(true);
      setError(null);
      await onSave({...formData,price:String(formData.price),stock:Number(formData.stock)});
    } catch (err) {
      setError(err.message || 'Failed to save product');
    } finally {
      setLoading(false);
    }
  };

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData(prev => ({
      ...prev,
      [name]: value
    }));
  };

  return (
    <div className="modal-overlay">
      <div className="modal" role="dialog" aria-modal="true" aria-labelledby="product-modal-title" ref={dialog} onKeyDown={onKeyDown}>
        <div className="modal-header">
          <h2 className="modal-title" id="product-modal-title">
            {product ? 'Edit Product' : 'Add New Product'}
          </h2>
          <button type="button" className="modal-close" onClick={onClose} disabled={loading} aria-label="Close">
            ×
          </button>
        </div>

        <form onSubmit={handleSubmit}>
          {error && <div className="error" role="alert">{error}</div>}
          
          <div className="form-group">
            <label className="form-label" htmlFor="product-name">Product Name</label>
            <input
              type="text"
              id="product-name" name="name" maxLength={255}
              className="form-input"
              value={formData.name}
              onChange={handleChange}
              required
            />
          </div>

          <div className="form-group">
            <label className="form-label" htmlFor="product-description">Description</label>
            <textarea
              id="product-description" name="description" maxLength={255}
              className="form-input"
              rows="3"
              value={formData.description}
              onChange={handleChange}
              required
            />
          </div>

          <div className="form-group">
            <label className="form-label" htmlFor="product-price">Price (₹)</label>
            <input
              type="number"
              id="product-price" name="price"
              className="form-input"
              value={formData.price}
              onChange={handleChange}
              min="0"
              step="0.01" max="9999999999.99"
              required
            />
          </div>

          <div className="form-group">
            <label className="form-label" htmlFor="product-stock">Stock Quantity</label>
            <input
              type="number"
              id="product-stock" name="stock" step="1" max="2147483647"
              className="form-input"
              value={formData.stock}
              onChange={handleChange}
              min="0"
              required
            />
          </div>

          <div className="form-group">
            <label className="form-label" htmlFor="product-image">Image URL (optional)</label>
            <input id="product-image" name="imageUrl" className="form-input" maxLength={255} value={formData.imageUrl} onChange={handleChange} placeholder="https://… or /uploads/…"/>
          </div>
          <div className="form-actions">
            <button
              type="button"
              className="btn btn-secondary"
              onClick={onClose}
              disabled={loading}
            >
              Cancel
            </button>
            <button
              type="submit"
              className="btn btn-primary"
              disabled={loading}
            >
              {loading ? 'Saving...' : (product ? 'Update' : 'Add Product')}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};

export default ProductModal;
