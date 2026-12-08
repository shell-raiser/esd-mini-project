import { useState, useEffect, useCallback } from 'react'
import axios from 'axios'
import './App.css'
import Login from './components/Login'
import BillHistory from './components/BillHistory'

const API_BASE = 'http://localhost:8080/api'
const TOKEN_KEY = 'bill_history_jwt'
const REFRESH_KEY = 'bill_history_refresh_token'

const LogoIcon = () => (
  <svg viewBox="0 0 32 32" width="32" height="32" fill="none" aria-hidden="true">
    <rect width="32" height="32" rx="8" fill="var(--primary)"/>
    <path d="M8 12h16M8 16h12M8 20h8" stroke="white" strokeWidth="2.5" strokeLinecap="round"/>
  </svg>
)

function App() {
  const [user, setUser] = useState(null)
  const [checkingAuth, setCheckingAuth] = useState(true)

  // Create axios instance with JWT interceptor
  const api = useCallback(() => {
    const instance = axios.create({ baseURL: API_BASE })
    instance.interceptors.request.use((config) => {
      const token = localStorage.getItem(TOKEN_KEY)
      if (token) {
        config.headers.Authorization = `Bearer ${token}`
      }
      return config
    })
    // Handle 401 globally - clear token and reload
    instance.interceptors.response.use(
      (response) => response,
      (error) => {
        if (error.response?.status === 401) {
          localStorage.removeItem(TOKEN_KEY)
          localStorage.removeItem(REFRESH_KEY)
          window.location.reload()
        }
        return Promise.reject(error)
      }
    )
    return instance
  }, [])

  // Check for stored token on app load
  useEffect(() => {
    const token = localStorage.getItem(TOKEN_KEY)
    if (token) {
      // Validate token with backend
      api().get('/auth/me')
        .then((response) => {
          if (response.data.authenticated) {
            setUser(response.data)
          } else {
            localStorage.removeItem(TOKEN_KEY)
          }
        })
        .catch(() => {
          localStorage.removeItem(TOKEN_KEY)
        })
        .finally(() => setCheckingAuth(false))
    } else {
      setCheckingAuth(false)
    }
  }, [api])

  // Called by Login component after successful OAuth + token validation
  const handleLogin = (userData) => {
    // Tokens arrive in the URL fragment from the OAuth success handler
    const hash = window.location.hash.substring(1)
    const params = new URLSearchParams(hash)
    const accessToken = params.get('access_token')
    const refreshToken = params.get('refresh_token')
    if (accessToken) {
      localStorage.setItem(TOKEN_KEY, accessToken)
    }
    if (refreshToken) {
      localStorage.setItem(REFRESH_KEY, refreshToken)
    }
    setUser(userData)
  }

  const handleLogout = async () => {
    const token = localStorage.getItem(TOKEN_KEY)
    const refreshToken = localStorage.getItem(REFRESH_KEY)
    try {
      if (token) {
        await api().post('/auth/logout', refreshToken ? { refreshToken } : {})
      }
    } finally {
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem(REFRESH_KEY)
      setUser(null)
    }
  }

  if (checkingAuth) {
    return (
      <div className="app">
        <div className="loading-state">
          <svg viewBox="0 0 24 24" width="40" height="40" fill="none" stroke="var(--primary)" strokeWidth="3" strokeLinecap="round" aria-hidden="true">
            <circle cx="12" cy="12" r="10" strokeOpacity="0.25"/>
            <path d="M12 2a10 10 0 0 1 10 10">
              <animateTransform attributeName="transform" type="rotate" from="0 12 12" to="360 12 12" dur="1s" repeatCount="indefinite"/>
            </path>
          </svg>
          <p>Checking authentication...</p>
        </div>
      </div>
    )
  }

  if (!user) {
    return <Login apiBase={API_BASE} onLogin={handleLogin} />
  }

  return (
    <div className="app">
      <header className="header">
        <div className="header-content">
          <div className="header-brand">
            <LogoIcon />
            <h1>Student<span>Bill History</span></h1>
          </div>
          <div className="user-info">
            <span className="name">Welcome, {user.name || user.email}</span>
            <span className={`role-badge ${user.role?.toLowerCase()}`}>{user.role}</span>
            <button className="btn-logout" onClick={handleLogout}>Logout</button>
          </div>
        </div>
      </header>
      <main className="main">
        <BillHistory user={user} apiBase={API_BASE} />
      </main>
    </div>
  )
}

export default App