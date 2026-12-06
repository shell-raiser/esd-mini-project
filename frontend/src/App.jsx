import { useState, useEffect } from 'react'
import axios from 'axios'
import './App.css'
import Login from './components/Login'
import BillHistory from './components/BillHistory'

const API_BASE = 'http://localhost:8080/api'

function App() {
  const [user, setUser] = useState(null)
  const [checkingSession, setCheckingSession] = useState(true)

  // Google OAuth creates a server-side session; ask the backend who is logged in.
  // withCredentials sends the JSESSIONID cookie on cross-origin (5173 -> 8080) calls.
  useEffect(() => {
    axios.get(`${API_BASE}/auth/me`, { withCredentials: true })
      .then((response) => setUser(response.data.authenticated ? response.data : null))
      .catch(() => setUser(null))
      .finally(() => setCheckingSession(false))
  }, [])

  const handleLogout = async () => {
    try {
      await axios.post(`${API_BASE}/auth/logout`, {}, { withCredentials: true })
    } finally {
      setUser(null)
    }
  }

  if (checkingSession) {
    return <div className="app"><p style={{ textAlign: 'center', padding: '2rem' }}>Checking session...</p></div>
  }

  if (!user) {
    return <Login apiBase={API_BASE} />
  }

  return (
    <div className="app">
      <header className="header">
        <div className="header-content">
          <h1>Student Bill History</h1>
          <div className="user-info">
            <span>Welcome, {user.name || user.email}</span>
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
