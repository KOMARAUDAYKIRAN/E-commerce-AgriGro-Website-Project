import React, { useState, useRef, useEffect } from 'react';
import { Link, useLocation } from 'react-router-dom';
import './Layout.css';

const Layout = ({ children, username, onSignOut }) => {
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const location = useLocation();
  const menuButton = useRef(null);
  const closeButton = useRef(null);
  useEffect(() => {
    if (sidebarOpen) closeButton.current?.focus();
  }, [sidebarOpen]);
  useEffect(() => {
    function handleEscape(event) {
      if (event.key === 'Escape' && sidebarOpen) {
        setSidebarOpen(false); menuButton.current?.focus();
      }
    }
    document.addEventListener('keydown',handleEscape);
    return () => document.removeEventListener('keydown',handleEscape);
  }, [sidebarOpen]);

  const menuItems = [
    { path: '/', name: 'Dashboard', icon: '📊' },
    { path: '/products', name: 'Products', icon: '🌾' },
    { path: '/orders', name: 'Orders', icon: '📦' },
    { path: '/users', name: 'Users', icon: '👥' },
  ];

  const toggleSidebar = () => {
    setSidebarOpen(!sidebarOpen);
  };

  return (
    <div className="layout">
      <aside id="admin-navigation" className={`sidebar ${sidebarOpen ? 'sidebar-open' : ''}`}>
        <div className="sidebar-header">
          <h2>AgriBazaar Admin</h2>
          <button type="button" className="sidebar-close" aria-label="Close navigation" ref={closeButton} onClick={() => {setSidebarOpen(false); menuButton.current?.focus();}}>
            ×
          </button>
        </div>
        <nav className="sidebar-nav" aria-label="Admin navigation">
          {menuItems.map((item) => (
            <Link
              key={item.path}
              to={item.path}
              className={`nav-item ${location.pathname === item.path ? 'active' : ''}`}
              aria-current={location.pathname === item.path ? "page" : undefined}
              onClick={() => setSidebarOpen(false)}
            >
              <span className="nav-icon">{item.icon}</span>
              <span className="nav-text">{item.name}</span>
            </Link>
          ))}
        </nav>
      </aside>

      <div className="main-layout">
        <header className="header">
          <button type="button" className="menu-toggle" aria-label="Open navigation" aria-expanded={sidebarOpen} aria-controls="admin-navigation" ref={menuButton} onClick={toggleSidebar}>
            ☰
          </button>
          <h1 className="header-title">Admin Dashboard</h1>
          <div className="header-actions">
            <span className="admin-info" title={username}>{username}</span>
            <button className="btn btn-small" onClick={onSignOut}>Sign out</button>
          </div>
        </header>

        <main className="main-content">
          {children}
        </main>
      </div>

      {sidebarOpen && <div className="sidebar-overlay" onClick={toggleSidebar}></div>}
    </div>
  );
};

export default Layout;
