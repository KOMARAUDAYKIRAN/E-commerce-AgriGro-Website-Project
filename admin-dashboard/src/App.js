import React, {useEffect, useState} from 'react';
import { BrowserRouter as Router, Routes, Route } from 'react-router-dom';
import Layout from './components/Layout/Layout';
import Dashboard from './pages/Dashboard/Dashboard';
import Products from './pages/Products/Products';
import Orders from './pages/Orders/Orders';
import Users from './pages/Users/Users';
import { clearAdminSession, getAdminToken, signInAdmin, verifyAdmin } from './services/orderApi';
import './App.css';

function AdminLogin({onSignIn}) {
  const [username,setUsername] = useState('');
  const [password,setPassword] = useState('');
  const [busy,setBusy] = useState(false);
  const [error,setError] = useState('');
  async function submit(event) {
    event.preventDefault();
    if (busy) return;
    setBusy(true);
    setError('');
    try {
      onSignIn(await signInAdmin(username.trim(),password));
    } catch (err) {
      setError(err.response?.status === 429 ? 'Too many attempts. Wait a minute and try again.'
        : err.response?.status === 403 ? 'This account is not authorized as an administrator.'
        : err.response?.status === 400 || err.response?.status === 401 ? 'Invalid username or password.'
        : 'Could not sign in. Check that the backend is running and reachable.');
    } finally {
      setPassword('');
      setBusy(false);
    }
  }
  return <main className="admin-signin">
    <form onSubmit={submit}>
      <h1>AgriBazaar Admin</h1>
      <p>Sign in with your administrator account to manage live orders.</p>
      <label htmlFor="admin-username">Username</label>
      <input id="admin-username" autoComplete="username" required value={username} onChange={e=>setUsername(e.target.value)}/>
      <label htmlFor="admin-password">Password</label>
      <input id="admin-password" type="password" autoComplete="current-password" required value={password} onChange={e=>setPassword(e.target.value)}/>
      {error && <p role="alert" className="signin-error">{error}</p>}
      <button type="submit" disabled={busy}>{busy?'Signing in…':'Sign in'}</button>
    </form>
  </main>;
}

function App() {
  const [username,setUsername] = useState(null);
  const [checking,setChecking] = useState(true);
  function signOut(){clearAdminSession();setUsername(null);}
  useEffect(() => {
    let active = true;
    const expired = () => {if(active)setUsername(null);};
    window.addEventListener('agrigro-admin-session-expired',expired);
    const token = getAdminToken();
    if (token) {
      verifyAdmin(token).then(name=>{if(active)setUsername(name);})
        .catch(()=>{if(active)clearAdminSession();})
        .finally(()=>{if(active)setChecking(false);});
    } else setChecking(false);
    return ()=>{active=false;window.removeEventListener('agrigro-admin-session-expired',expired);};
  },[]);
  if(checking) return <div className="loading">Checking admin access…</div>;
  if(!username) return <AdminLogin onSignIn={setUsername}/>;
  return (
    <Router>
      <div className="App">
        <Layout username={username} onSignOut={signOut}>
          <Routes>
            <Route path="/" element={<Dashboard />} />
            <Route path="/products" element={<Products />} />
            <Route path="/orders" element={<Orders />} />
            <Route path="/users" element={<Users />} />
          </Routes>
        </Layout>
      </div>
    </Router>
  );
}
export default App;
