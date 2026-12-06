import { useEffect } from 'react'

const ERROR_MESSAGES = {
  not_authorized: 'This Google account is not authorized to use the application. Please use one of the demo accounts below.',
  login_failed: 'Google sign-in was cancelled or failed. Please try again.',
}

function Login({ apiBase }) {
  // Backend redirects back to the SPA with ?error=... on failed OAuth login.
  const errorCode = new URLSearchParams(window.location.search).get('error')

  useEffect(() => {
    // Do not keep stale query parameters after displaying the message.
    if (errorCode) {
      window.history.replaceState({}, document.title, window.location.pathname)
    }
  }, [errorCode])

  // OAuth endpoints live at the server root, not under /api
  const googleLoginUrl = apiBase.replace(/\/api$/, '') + '/oauth2/authorization/google'

  return (
    <div className="login-container">
      <div className="login-card">
        <h2>Student Bill History</h2>
        <p className="subtitle">Sign in with your university Google account to view bills</p>

        {errorCode && (
          <div className="error-message">
            {ERROR_MESSAGES[errorCode] || 'Sign-in failed. Please try again.'}
          </div>
        )}

        <button className="btn-login" onClick={() => window.location.assign(googleLoginUrl)}>
          Sign in with Google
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
