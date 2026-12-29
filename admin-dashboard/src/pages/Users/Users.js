import React, { useState, useEffect } from 'react';
import { userAPI } from '../../services/api';
import UserModal from './UserModal';
import './Users.css';

const Users = () => {
  const [users, setUsers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [showModal, setShowModal] = useState(false);
  const [editingUser, setEditingUser] = useState(null);
  const [searchTerm, setSearchTerm] = useState('');
  const [roleFilter, setRoleFilter] = useState('all');
  const [changing,setChanging] = useState(null);
  const [notice,setNotice] = useState('');

  useEffect(() => {
    fetchUsers();
  }, []);

  const fetchUsers = async () => {
    try {
      setLoading(true);
      setError(null);
      const response = await userAPI.getAllUsers();
      setUsers(response.data);
    } catch (err) {
      setError('Failed to load users');
    } finally {
      setLoading(false);
    }
  };

  const handleAddUser = () => {
    setEditingUser(null);
    setShowModal(true);
  };

  const handleEditUser = (user) => {
    setEditingUser(user);
    setShowModal(true);
  };

  const handleToggleStatus = async (user) => {
    if (changing!==null || user.role?.toUpperCase()==='ADMIN') return;
    const blocked = user.status==='active';
    if (!window.confirm((blocked?'Block ':'Unblock ')+user.username+'? Existing sessions will be invalidated.')) return;
    setChanging(user.id);
    setNotice('');
    try {
      const {data} = await userAPI.updateStatus(user.id,blocked,user.version);
      setUsers(previous=>previous.map(item=>item.id===data.id?data:item));
      setNotice('Account '+data.status+'.');
    } catch (err) {
      await fetchUsers();
      setNotice('Status could not be updated. Review refreshed account details.');
    } finally {setChanging(null);}
  };

  const handleSaveUser = async (userData) => {
    try {
      if (editingUser) {
        const response = await userAPI.updateUser(editingUser.id,{...userData,expectedVersion:editingUser.version});
        setUsers(previous=>previous.map(user => 
          user.id === editingUser.id ? response.data : user
        ));
      } else {
        const response = await userAPI.createUser(userData);
        setUsers(previous=>[response.data,...previous]);
      }
      setShowModal(false);
      setNotice('Account saved.');
    } catch (err) {
      throw new Error(err.response?.status===409?'Username/email already exists, account changed, or account is protected. Review the details; refresh if needed.':err.response?.status===400?'Check username, email, role and password requirements.':'Account save could not be confirmed. Refresh before retrying.');
    }
  };

  const filteredUsers = users.filter(user => {
    const matchesSearch = user.username?.toLowerCase().includes(searchTerm.toLowerCase()) ||
                         user.email?.toLowerCase().includes(searchTerm.toLowerCase());
    const matchesRole = roleFilter === 'all' || user.role?.toLowerCase() === roleFilter.toLowerCase();
    return matchesSearch && matchesRole;
  });

  if (loading) {
    return <div className="loading">Loading users...</div>;
  }

  if (error) {
    return <div className="error">{error} <button className="btn" onClick={fetchUsers}>Retry</button></div>;
  }

  return (
    <div className="users-page">
      <div className="page-header">
        <h1 className="page-title">Users</h1>
        <p className="page-subtitle">Manage customer and farmer accounts. Blocking preserves purchase history.</p>
      </div>

      {notice && <p role="status">{notice}</p>}
      <div className="actions-bar">
        <input
          type="text"
          placeholder="Search users..." aria-label="Search users"
          className="search-input"
          value={searchTerm}
          onChange={(e) => setSearchTerm(e.target.value)}
        />
        <select
          className="form-select" aria-label="Filter by role"
          value={roleFilter}
          onChange={(e) => setRoleFilter(e.target.value)}
        >
          <option value="all">All Roles</option>
          <option value="buyer">Buyer</option>
          <option value="farmer">Farmer</option>
          <option value="admin">Admin</option>
        </select>
        <button className="btn" onClick={fetchUsers} disabled={changing!==null}>Refresh</button>
        <button className="btn btn-primary" onClick={handleAddUser} disabled={changing!==null}>
          Add User
        </button>
      </div>

      {filteredUsers.length > 0 ? (
        <div className="table-container">
          <table className="table">
            <thead>
              <tr>
                <th>Username</th>
                <th>Email</th>
                <th>Role</th>
                <th>Status</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {filteredUsers.map((user) => (
                <tr key={user.id}>
                  <td>{user.username}</td>
                  <td>{user.email}</td>
                  <td>
                    <span className="role-badge">
                      {user.role}
                    </span>
                  </td>
                  <td>
                    <span className={`status-badge ${user.status === 'active' ? 'status-active' : 'status-blocked'}`}>
                      {user.status}
                    </span>
                  </td>
                  <td>
                    {user.role?.toUpperCase()==="ADMIN" ? <span>Protected account</span> : <div className="action-buttons">
                      <button
                        className="btn btn-secondary btn-small"
                        onClick={() => handleEditUser(user)} disabled={changing!==null}
                      >
                        Edit
                      </button>
                      <button
                        className={`btn btn-small ${user.status === 'active' ? 'btn-warning' : 'btn-success'}`}
                        onClick={() => handleToggleStatus(user)} disabled={changing!==null}
                      >
                        {changing===user.id?'Updating…':user.status==='active'?'Block':'Unblock'}
                      </button>
                    </div>}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : (
        <div className="empty-state">
          <h3>No users found</h3>
          <p>
            {searchTerm || roleFilter !== 'all'
              ? 'No users match your search criteria.'
              : 'Users will appear here once they register on the platform.'
            }
          </p>
        </div>
      )}

      {showModal && (
        <UserModal
          user={editingUser}
          onSave={handleSaveUser}
          onClose={() => setShowModal(false)}
        />
      )}
    </div>
  );
};

export default Users;
