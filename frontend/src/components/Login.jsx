import { useState } from 'react'
import axios from 'axios'

function Login({ onLogin, apiBase }) {
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)

  const handleSubmit = async (e) => {
    e.preventDefault()
    setError('')
    setLoading(true)

    try {
      const response = await axios.post(`${apiBase}/auth/login`, { username, password })
      if (response.data.success) {
        onLogin({
          studentId: response.data.studentId,
          studentName: response.data.studentName
        })
      } else {
        setError(response.data.message || 'Login failed')
      }
    } catch (err) {
      setError('Unable to connect to server. Please ensure backend is running.')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="login-container">
      <div className="login-card">
        <h2>Student Login</h2>
        <p className="subtitle">Enter your credentials to view bill history</p>
        
        {error && <div className="error-message">{error}</div>}
        
        <form onSubmit={handleSubmit}>
          <div className="form-group">
            <label htmlFor="username">Username</label>
            <input
              id="username"
              type="text"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              placeholder="Enter username"
              required
              autoComplete="username"
            />
          </div>
          
          <div className="form-group">
            <label htmlFor="password">Password</label>
            <input
              id="password"
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="Enter password"
              required
              autoComplete="current-password"
            />
          </div>
          
          <button type="submit" className="btn-login" disabled={loading}>
            {loading ? 'Logging in...' : 'Login'}
          </button>
        </form>
        
        <div className="demo-credentials">
          <strong>Demo Credentials:</strong>
          Username: <code>student1</code> / Password: <code>password123</code>
        </div>
      </div>
    </div>
  )
}

export default Login