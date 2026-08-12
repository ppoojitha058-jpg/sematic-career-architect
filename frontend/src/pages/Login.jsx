import { useState } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import axios from 'axios';

export default function Login({ setAuth }) {
  const [email, setEmail]       = useState('');
  const [password, setPassword] = useState('');
  const [error, setError]       = useState('');
  const [loading, setLoading]   = useState(false);
  const navigate = useNavigate();

  const handleLogin = async (e) => {
    e.preventDefault();
    setError('');
    const normalizedEmail = email.trim().toLowerCase();
    if (!normalizedEmail || !password) {
      setError('Please enter both email and password.');
      return;
    }
    setLoading(true);
    try {
      const response = await axios.post('/api/auth/login', { email: normalizedEmail, password });
      const userData = response.data;
      // Store token and user info
      localStorage.setItem('token', userData.token);
      localStorage.setItem('user', JSON.stringify(userData));
      // Set default Authorization header for all future requests
      axios.defaults.headers.common['Authorization'] = `Bearer ${userData.token}`;
      setAuth(userData);
      navigate('/profile');
    } catch (err) {
      if (err.response?.status === 401) {
        setError(err.response.data?.error || 'Invalid email or password.');
      } else {
        setError('Login failed. Please check your connection and try again.');
      }
    } finally {
      setLoading(false);
    }
  };

  return (
    <div style={styles.page}>
      <div style={styles.card}>
        {/* Logo / Brand */}
        <div style={styles.brand}>
          <div style={styles.brandIcon}>🎯</div>
          <h1 style={styles.brandName}>Career Architect</h1>
          <p style={styles.brandSub}>AI-Powered Interview Coach</p>
        </div>

        <h2 style={styles.title}>Welcome Back</h2>
        <p style={styles.subtitle}>Sign in to continue your journey</p>

        {error && <div style={styles.errorBox}>{error}</div>}

        <form onSubmit={handleLogin} style={styles.form}>
          <div style={styles.fieldGroup}>
            <label style={styles.label}>Email Address</label>
            <input
              id="login-email"
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="you@example.com"
              style={styles.input}
              required
            />
          </div>
          <div style={styles.fieldGroup}>
            <label style={styles.label}>Password</label>
            <input
              id="login-password"
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="••••••••"
              style={styles.input}
              required
            />
          </div>
          <button
            id="login-submit"
            type="submit"
            disabled={loading}
            style={loading ? { ...styles.btn, opacity: 0.6 } : styles.btn}
          >
            {loading ? 'Signing in…' : 'Sign In →'}
          </button>
        </form>

        <p style={styles.footerText}>
          Don't have an account?{' '}
          <Link to="/signup" style={styles.link}>Create one free</Link>
        </p>
      </div>
    </div>
  );
}

const styles = {
  page: {
    minHeight: '100vh',
    background: 'linear-gradient(135deg, #0f0c29, #302b63, #24243e)',
    display: 'flex',
    alignItems: 'center',
    justifyContent: 'center',
    padding: '24px',
    fontFamily: "'Inter', sans-serif",
  },
  card: {
    background: 'rgba(255,255,255,0.05)',
    backdropFilter: 'blur(20px)',
    border: '1px solid rgba(255,255,255,0.1)',
    borderRadius: '24px',
    padding: '48px 40px',
    width: '100%',
    maxWidth: '440px',
    boxShadow: '0 25px 60px rgba(0,0,0,0.5)',
  },
  brand: { textAlign: 'center', marginBottom: '32px' },
  brandIcon: { fontSize: '40px', marginBottom: '8px' },
  brandName: { fontSize: '20px', fontWeight: 700, color: '#a78bfa', margin: 0 },
  brandSub: { fontSize: '13px', color: '#64748b', marginTop: '4px' },
  title: { fontSize: '26px', fontWeight: 700, color: '#f1f5f9', margin: '0 0 4px 0', textAlign: 'center' },
  subtitle: { fontSize: '14px', color: '#94a3b8', textAlign: 'center', marginBottom: '28px' },
  errorBox: {
    background: 'rgba(239,68,68,0.15)',
    border: '1px solid rgba(239,68,68,0.4)',
    color: '#f87171',
    borderRadius: '12px',
    padding: '12px 16px',
    fontSize: '14px',
    marginBottom: '20px',
  },
  form: { display: 'flex', flexDirection: 'column', gap: '20px' },
  fieldGroup: { display: 'flex', flexDirection: 'column', gap: '8px' },
  label: { fontSize: '13px', fontWeight: 600, color: '#cbd5e1' },
  input: {
    background: 'rgba(255,255,255,0.07)',
    border: '1px solid rgba(255,255,255,0.15)',
    borderRadius: '12px',
    padding: '14px 16px',
    fontSize: '15px',
    color: '#f1f5f9',
    outline: 'none',
    transition: 'border-color 0.2s',
  },
  btn: {
    background: 'linear-gradient(135deg, #7c3aed, #4f46e5)',
    color: '#fff',
    border: 'none',
    borderRadius: '14px',
    padding: '16px',
    fontSize: '16px',
    fontWeight: 700,
    cursor: 'pointer',
    marginTop: '8px',
    transition: 'transform 0.1s, box-shadow 0.2s',
    boxShadow: '0 4px 20px rgba(124,58,237,0.4)',
  },
  footerText: { textAlign: 'center', color: '#64748b', fontSize: '14px', marginTop: '24px' },
  link: { color: '#a78bfa', fontWeight: 600, textDecoration: 'none' },
};
