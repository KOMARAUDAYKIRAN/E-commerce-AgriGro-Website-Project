import React, { useState, useEffect } from 'react';
import {useModalFocus} from '../../components/useModalFocus';

const UserModal = ({ user, onSave, onClose }) => {
  const [formData, setFormData] = useState({
    username: '',
    email: '',
    password: '',
    role: 'BUYER'
  });
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);
  const {dialog,onKeyDown} = useModalFocus(onClose,loading);

  useEffect(() => {
    if (user) {
      setFormData({
        username: user.username || '',
        email: user.email || '',
        password: '', // Don't show existing password
        role: user.role || 'BUYER'
      });
    }
  }, [user]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    
    if (!formData.username.trim()) {
      setError('Username is required');
      return;
    }
    
    if (!formData.email.trim()) {
      setError('Email is required');
      return;
    }

    if ((!user || formData.password) && (formData.password.length<12 || new TextEncoder().encode(formData.password).length>72)) {
      setError('Use at least 12 characters and no more than 72 UTF-8 bytes');
      return;
    }

    try {
      setLoading(true);
      setError(null);
      
      const userData = { ...formData };
      if (user && !formData.password) {
        // Don't update password if it's empty for existing users
        delete userData.password;
      }
      
      await onSave(userData);
    } catch (err) {
      setError(err.message || 'Failed to save user');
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
      <div className="modal" role="dialog" aria-modal="true" aria-labelledby="user-modal-title" ref={dialog} onKeyDown={onKeyDown}>
        <div className="modal-header">
          <h2 className="modal-title" id="user-modal-title">
            {user ? 'Edit User' : 'Add New User'}
          </h2>
          <button type="button" className="modal-close" aria-label="Close" disabled={loading} onClick={onClose}>
            ×
          </button>
        </div>

        <form onSubmit={handleSubmit}>
          {error && <div className="error" role="alert">{error}</div>}
          
          <div className="form-group">
            <label className="form-label" htmlFor="user-username">Username</label>
            <input
              type="text"
              id="user-username" name="username" minLength={3} maxLength={100} autoComplete="username"
              className="form-input"
              value={formData.username}
              onChange={handleChange}
              required
            />
          </div>

          <div className="form-group">
            <label className="form-label" htmlFor="user-email">Email</label>
            <input
              type="email"
              id="user-email" name="email"
              className="form-input"
              value={formData.email}
              onChange={handleChange}
              required
            />
          </div>

          <div className="form-group">
            <label className="form-label" htmlFor="user-password">
              Password {user && '(leave blank to keep current)'}
            </label>
            <input
              type="password"
              id="user-password" name="password" autoComplete="new-password"
              className="form-input"
              value={formData.password}
              onChange={handleChange}
              required={!user}
            />
          </div>

          <div className="form-group">
            <label className="form-label" htmlFor="user-role">Role</label>
            <select
              id="user-role" name="role"
              className="form-select"
              value={formData.role}
              onChange={handleChange}
              required
            >
              <option value="BUYER">Buyer</option>
              <option value="FARMER">Farmer</option>
            </select>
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
              {loading ? 'Saving...' : (user ? 'Update' : 'Add User')}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};

export default UserModal;
