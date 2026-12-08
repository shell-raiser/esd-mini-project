import { useEffect, useState } from 'react'
import axios from 'axios'

const ERROR_MESSAGES = {
  not_authorized: 'This Google account is not authorized to use the application. Please use one of the two demo accounts listed below.',
  email_not_allowed: 'This Google account is not in the allow-list. Ask the administrator to add your email to app.security.user-emails / admin-emails.',
  missing_email: 'Google did not return an email address. Check the "email" scope on the OAuth consent screen and try again.',
  user_not_found_after_oauth: 'Google login succeeded, but no matching app_users record was found. Check the login email against the app_users table and the allow-list.',
  token_issue_failed: 'Google login succeeded but the backend could not issue a JWT. Check the backend console for the stack trace.',
  login_failed: 'Google sign-in failed. The details below show the exact reason; see the backend console for more.',
}

const GoogleIcon = () => (
  <svg viewBox="0 0 24 24" width="20" height="20" aria-hidden="true">
    <path fill="#4285F4" d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z" />
    <path fill="#34A853" d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z" />
    <path fill="#FBBC05" d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.93l2.85-2.22.81-.62z" />
    <path fill="#EA4335" d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z" />
  </svg>
)

const LogoIcon = () => (
  <svg viewBox="0 0 32 32" width="40" height="40" fill="none" aria-hidden="true">
    <rect width="32" height="32" rx="8" fill="var(--primary)"/>
    <path d="M8 12h16M8 16h12M8 20h8" stroke="white" strokeWidth="2.5" strokeLinecap="round"/>
  </svg>
)

function Login({ apiBase, onLogin }) {
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')

  // OAuth endpoints live at the server root, not under /api
  const googleLoginUrl = apiBase.replace(/\/api$/, '') + '/oauth2/authorization/google'

  // Check for errors from either redirect style: ?error=... (backend) or #error=... (legacy)
  useEffect(() => {
    const fromQuery = new URLSearchParams(window.location.search)
    const fromHash = new URLSearchParams(window.location.hash.substring(1))
    const errorCode = fromQuery.get('error') || fromHash.get('error')
    if (errorCode) {
      const reason = fromQuery.get('reason') || fromHash.get('reason') || ''
      setError({
        message: ERROR_MESSAGES[errorCode] || 'Sign-in failed. Please try again.',
        code: errorCode,
        reason,
      })
      // Keep the URL intact so the exact error can be reported/debugged.
    }
  }, [])

  // Check for tokens in URL fragment (OAuth success handler puts them in #access_token=...&refresh_token=...)
  useEffect(() => {
    const hash = window.location.hash.substring(1) // remove #
    const params = new URLSearchParams(hash)
    const accessToken = params.get('access_token')
    const refreshToken = params.get('refresh_token')
    const loginSuccess = params.get('login') === 'success'

    if (accessToken && loginSuccess) {
      setLoading(true)
      setError('')

      // Send both tokens to backend for validation and get user info
      axios.post(`${apiBase}/auth/login`, { accessToken, refreshToken }, { withCredentials: false })
        .then((response) => {
          if (response.data.success && response.data.user) {
            // Pass tokens BEFORE clearing the hash, then notify parent
            onLogin(response.data.user, { accessToken, refreshToken })
            window.history.replaceState({}, document.title, window.location.pathname)
          } else {
            setError({ code: 'token_validation_failed', message: response.data.message || 'Login failed' })
          }
        })
        .catch((err) => {
          setError({
            code: 'token_validation_failed',
            message: err.response?.data?.message || 'Failed to validate token',
            reason: `HTTP ${err.response?.status || 'network error'}`,
          })
        })
        .finally(() => setLoading(false))
    }
  }, [apiBase, onLogin])

  return (
    <div className="login-container">
      <div className="login-card">
        <div className="login-header">
          <div className="logo">
            <LogoIcon />
          </div>
          <h2>Student Bill History</h2>
          <p className="subtitle">Sign in with your university Google account to view bills</p>
        </div>

        {error && (
          <div className="error-message">
            <strong>{error.code || 'login_failed'}:</strong> {error.message}
            {error.reason && (
              <div style={{ marginTop: '0.5rem', fontSize: '0.8rem', wordBreak: 'break-word' }}>
                <code>reason: {error.reason}</code>
              </div>
            )}
          </div>
        )}

        <button 
          className="btn-login" 
          onClick={() => window.location.assign(googleLoginUrl)}
          disabled={loading}
        >
          {loading ? (
            <>
              <svg className="spinner" viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" aria-hidden="true">
                <circle cx="12" cy="12" r="10" strokeOpacity="0.25"/>
                <path d="M12 2a10 10 0 0 1 10 10" stroke="white">
                  <animateTransform attributeName="transform" type="rotate" from="0 12 12" to="360 12 12" dur="1s" repeatCount="indefinite"/>
                </path>
              </svg>
              <span>Signing in...</span>
            </>
          ) : (
            <>
              <GoogleIcon />
              <span>Sign in with Google</span>
            </>
          )}
        </button>

        <div className="demo-credentials">
          <strong>Demo accounts (Google OAuth):</strong>
          <br />
          Admin: <code>shaileshuniv@gmail.com</code>
          <br />
          Normal User: <code>shaileshunivpg@gmail.com</code>
          <br />
          Only these two accounts are allowed.
        </div>
      </div>
    </div>
  )
}

export default Login