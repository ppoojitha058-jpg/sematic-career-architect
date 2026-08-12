import { useState, useEffect } from 'react';
import { BrowserRouter as Router, Routes, Route, Navigate } from 'react-router-dom';
import axios from 'axios';
import Layout from './components/Layout';
import Dashboard from './pages/Dashboard';
import MockInterview from './pages/MockInterview';
import RoadmapGenerator from './pages/RoadmapGenerator';
import RoadmapDetail from './pages/RoadmapDetail';
import ResumeAnalyzer from './pages/ResumeAnalyzer';
import Login from './pages/Login';
import Signup from './pages/Signup';
import Jobs from './pages/Jobs';
import Profile from './pages/Profile';
import SkillGap from './pages/SkillGap';
import SavedJobs from './pages/SavedJobs';

function App() {
  const [auth, setAuth] = useState(() => {
    const stored = localStorage.getItem('user');
    return stored ? JSON.parse(stored) : null;
  });

  // Set up axios interceptor for JWT token on every request
  useEffect(() => {
    const token = localStorage.getItem('token');
    if (token) {
      axios.defaults.headers.common['Authorization'] = `Bearer ${token}`;
    }

    // Add response interceptor to handle 401 (expired/invalid token)
    const interceptor = axios.interceptors.response.use(
      (response) => response,
      (error) => {
        if (error.response?.status === 401) {
          // Token expired or invalid - log out
          localStorage.removeItem('token');
          localStorage.removeItem('user');
          delete axios.defaults.headers.common['Authorization'];
          setAuth(null);
          window.location.href = '/login';
        }
        return Promise.reject(error);
      }
    );

    return () => axios.interceptors.response.eject(interceptor);
  }, []);

  const handleSetAuth = (userData) => {
    if (userData) {
      localStorage.setItem('user', JSON.stringify(userData));
    } else {
      localStorage.removeItem('user');
      localStorage.removeItem('token');
      delete axios.defaults.headers.common['Authorization'];
    }
    setAuth(userData);
  };

  return (
    <Router>
      <Routes>
        <Route path="/login"  element={<Login  setAuth={handleSetAuth} />} />
        <Route path="/signup" element={<Signup setAuth={handleSetAuth} />} />

        {/* Protected Routes */}
        <Route path="/"              element={auth ? <Layout auth={auth} setAuth={handleSetAuth}><Dashboard  auth={auth} /></Layout> : <Navigate to="/login" />} />
        <Route path="/resume"        element={auth ? <Layout auth={auth} setAuth={handleSetAuth}><ResumeAnalyzer /></Layout> : <Navigate to="/login" />} />
        <Route path="/interview"     element={auth ? <Layout auth={auth} setAuth={handleSetAuth}><MockInterview auth={auth} /></Layout> : <Navigate to="/login" />} />
        <Route path="/roadmap"       element={auth ? <Layout auth={auth} setAuth={handleSetAuth}><RoadmapGenerator /></Layout> : <Navigate to="/login" />} />
        <Route path="/roadmap/:skillId" element={auth ? <Layout auth={auth} setAuth={handleSetAuth}><RoadmapDetail /></Layout> : <Navigate to="/login" />} />
        <Route path="/jobs"          element={auth ? <Layout auth={auth} setAuth={handleSetAuth}><Jobs /></Layout> : <Navigate to="/login" />} />
        <Route path="/skill-gap"     element={auth ? <Layout auth={auth} setAuth={handleSetAuth}><SkillGap /></Layout> : <Navigate to="/login" />} />
        <Route path="/saved"         element={auth ? <Layout auth={auth} setAuth={handleSetAuth}><SavedJobs /></Layout> : <Navigate to="/login" />} />
        <Route path="/profile"       element={auth ? <Layout auth={auth} setAuth={handleSetAuth}><Profile auth={auth} setAuth={handleSetAuth} /></Layout> : <Navigate to="/login" />} />
      </Routes>
    </Router>
  );
}

export default App;
