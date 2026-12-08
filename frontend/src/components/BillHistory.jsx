import { useState, useEffect } from 'react'
import axios from 'axios'

const TOKEN_KEY = 'bill_history_jwt'

function getAuthHeaders() {
  const token = localStorage.getItem(TOKEN_KEY)
  return token ? { Authorization: `Bearer ${token}` } : {}
}

function BillHistory({ user, apiBase }) {
  const isAdmin = user.role === 'ADMIN'
  const [activeTab, setActiveTab] = useState('all')
  const [bills, setBills] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [downloading, setDownloading] = useState(null)
  const [students, setStudents] = useState([])
  const [selectedStudentId, setSelectedStudentId] = useState('')
  const [adminUsers, setAdminUsers] = useState([])
  const [tokenToBan, setTokenToBan] = useState('')
  const [sessionMessage, setSessionMessage] = useState('')
  const [sessionBusy, setSessionBusy] = useState(false)

  // Admin can inspect any student's bills and manage sessions; normal users are pinned to their own.
  useEffect(() => {
    if (!isAdmin) return
    axios.get(`${apiBase}/admin/students`, { headers: getAuthHeaders() })
      .then((response) => setStudents(response.data))
      .catch(() => { /* the bills view still works without the picker */ })
    axios.get(`${apiBase}/admin/users`, { headers: getAuthHeaders() })
      .then((response) => setAdminUsers(response.data))
      .catch(() => setSessionMessage('Could not load the user list.'))
  }, [apiBase, isAdmin])

  const revokeUser = async (email) => {
    if (!window.confirm(`Ban ALL tokens currently issued to ${email}? They will need to sign in again.`)) return
    setSessionBusy(true)
    setSessionMessage('')
    try {
      const response = await axios.post(`${apiBase}/admin/revoke/${encodeURIComponent(email)}`, {}, { headers: getAuthHeaders() })
      setSessionMessage(response.data.message)
      const refreshed = await axios.get(`${apiBase}/admin/users`, { headers: getAuthHeaders() })
      setAdminUsers(refreshed.data)
    } catch (err) {
      setSessionMessage(err.response?.data?.message || 'Failed to revoke sessions.')
    } finally {
      setSessionBusy(false)
    }
  }

  const banToken = async () => {
    if (!tokenToBan.trim()) {
      setSessionMessage('Paste an access token first.')
      return
    }
    setSessionBusy(true)
    setSessionMessage('')
    try {
      const response = await axios.post(`${apiBase}/admin/tokens/blacklist`,
        { token: tokenToBan.trim() }, { headers: getAuthHeaders() })
      setSessionMessage(response.data.message)
      setTokenToBan('')
    } catch (err) {
      setSessionMessage(err.response?.data?.message || 'Failed to ban token.')
    } finally {
      setSessionBusy(false)
    }
  }

  useEffect(() => {
    fetchBills()
  }, [activeTab, selectedStudentId])

  const fetchBills = async () => {
    setLoading(true)
    setError('')
    try {
      // Admin without a selection sees the system-wide overview.
      if (isAdmin && !selectedStudentId) {
        const response = await axios.get(`${apiBase}/admin/bills`, { headers: getAuthHeaders() })
        const all = response.data
        setBills(activeTab === 'due' ? all.filter((b) => b.status === 'DUE')
          : activeTab === 'paid' ? all.filter((b) => b.status !== 'DUE')
          : all)
        return
      }

      const suffix = activeTab === 'due' ? '/due' : activeTab === 'paid' ? '/paid' : ''
      const query = selectedStudentId ? `?studentId=${encodeURIComponent(selectedStudentId)}` : ''
      const response = await axios.get(`${apiBase}/bills/me${suffix}${query}`, { headers: getAuthHeaders() })
      setBills(response.data)
    } catch (err) {
      const status = err.response?.status
      if (status === 401) {
        setError('Your session has expired. Please sign in again.')
      } else {
        setError(err.response?.data?.message || 'Failed to load bills. Please try again.')
      }
    } finally {
      setLoading(false)
    }
  }

  const handleDownloadReceipt = async (billId) => {
    setDownloading(billId)
    try {
      const response = await axios.get(`${apiBase}/bills/${billId}/receipt`, {
        headers: getAuthHeaders(),
        responseType: 'blob',
      })
      const url = window.URL.createObjectURL(new Blob([response.data], { type: 'application/pdf' }))
      const link = document.createElement('a')
      link.href = url
      link.setAttribute('download', `receipt_${billId}.pdf`)
      document.body.appendChild(link)
      link.click()
      link.remove()
      window.URL.revokeObjectURL(url)
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to download receipt.')
    } finally {
      setDownloading(null)
    }
  }

  const formatDate = (dateStr) => {
    if (!dateStr) return '-'
    return new Date(dateStr).toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' })
  }

  const formatDateTime = (dateStr) => {
    if (!dateStr) return '-'
    return new Date(dateStr).toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' }) + ' ' +
           new Date(dateStr).toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit' })
  }

  const formatAmount = (amount) => {
    if (!amount) return '₹0.00'
    return '₹' + Number(amount).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
  }

  const getStatusClass = (status) => {
    switch (status) {
      case 'DUE': return 'due'
      case 'PARTIALLY_PAID': return 'partially-paid'
      case 'PAID': return 'paid'
      default: return ''
    }
  }

  if (loading) {
    return <div className="bill-history"><p style={{ textAlign: 'center', padding: '2rem' }}>Loading bills...</p></div>
  }

  return (
    <div className="bill-history">
      <h2>Bill History</h2>
      {isAdmin && (
        <div className="admin-picker">
          <label htmlFor="student-select">View bills for: </label>
          <select id="student-select" value={selectedStudentId} onChange={(e) => setSelectedStudentId(e.target.value)}>
            <option value="">All students (admin overview)</option>
            {students.map((s) => (
              <option key={s.studentId} value={s.studentId}>{s.name} ({s.studentId})</option>
            ))}
          </select>
        </div>
      )}

      {isAdmin && (
        <div className="admin-panel">
          <h3>Session management (token banning)</h3>
          {sessionMessage && <p className="session-message">{sessionMessage}</p>}
          <table className="session-table">
            <thead>
              <tr><th>User</th><th>Role</th><th>Token epoch</th><th>Last login</th><th>Action</th></tr>
            </thead>
            <tbody>
              {adminUsers.map((u) => (
                <tr key={u.email}>
                  <td>{u.email}</td>
                  <td>{u.role}</td>
                  <td>{u.tokenEpoch}</td>
                  <td>{u.lastLoginAt ? formatDateTime(u.lastLoginAt) : '-'}</td>
                  <td>
                    <button className="btn-revoke" disabled={sessionBusy} onClick={() => revokeUser(u.email)}>
                      Revoke all tokens
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
          <div className="ban-token">
            <label htmlFor="token-input">Ban a specific access token: </label>
            <input id="token-input" type="text" value={tokenToBan}
                   onChange={(e) => setTokenToBan(e.target.value)}
                   placeholder="Paste the JWT to ban" />
            <button className="btn-revoke" disabled={sessionBusy} onClick={banToken}>Ban token</button>
          </div>
        </div>
      )}

      {error && <p className="error-message">{error}</p>}

      <div className="tabs">
        <button className={`tab-btn ${activeTab === 'all' ? 'active' : ''}`} onClick={() => setActiveTab('all')}>All Bills</button>
        <button className={`tab-btn ${activeTab === 'due' ? 'active' : ''}`} onClick={() => setActiveTab('due')}>Due Bills</button>
        <button className={`tab-btn ${activeTab === 'paid' ? 'active' : ''}`} onClick={() => setActiveTab('paid')}>Paid Bills</button>
      </div>

      {bills.length === 0 ? (
        <div className="empty-state">
          <p>No bills found.</p>
          <p style={{ fontSize: '0.9rem' }}>
            {activeTab === 'due' ? 'No due bills at this time.' : activeTab === 'paid' ? 'No paid bills yet.' : 'No bills recorded.'}
          </p>
        </div>
      ) : (
        <div className="bill-list">
          {bills.map((bill) => (
            <div key={bill.id + (bill.studentId || '')} className="bill-card">
              <div className="bill-card-header">
                <div className="bill-info">
                  <h3>{bill.description}</h3>
                  <div className="bill-meta">
                    <span>Bill ID: {bill.id}</span>
                    {isAdmin && bill.studentId && <span>Student: {bill.studentId}</span>}
                    <span>Due: {formatDate(bill.dueDate)}</span>
                  </div>
                </div>
                <div className="bill-status">
                  <span className={`status-badge ${getStatusClass(bill.status)}`}>{bill.status.replace('_', ' ')}</span>
                  <div className="amount-summary">
                    <div className="amount-row total"><span>Total:</span><span>{formatAmount(bill.totalAmount)}</span></div>
                    <div className="amount-row paid"><span>Paid:</span><span>{formatAmount(bill.paidAmount)}</span></div>
                    <div className="amount-row due"><span>Due:</span><span>{formatAmount(bill.dueAmount)}</span></div>
                  </div>
                </div>
              </div>

              {(bill.payments && bill.payments.length > 0) && (
                <div className="bill-card-body">
                  <div className="payments-section">
                    <h4>Payment Installments</h4>
                    <table className="payment-table">
                      <thead><tr><th>Receipt No.</th><th>Date</th><th>Amount</th><th>Mode</th><th>Transaction ID</th></tr></thead>
                      <tbody>
                        {bill.payments.map((payment) => (
                          <tr key={payment.id}>
                            <td>{payment.receiptNumber}</td>
                            <td>{formatDateTime(payment.paymentDate)}</td>
                            <td className="amount">{formatAmount(payment.amount)}</td>
                            <td>{payment.paymentMode}</td>
                            <td>{payment.transactionId}</td>
                          </tr>
                        ))}
                        <tr className="total-row">
                          <td colSpan="2"><strong>Total Paid</strong></td>
                          <td className="amount"><strong>{formatAmount(bill.paidAmount)}</strong></td>
                          <td colSpan="2"></td>
                        </tr>
                      </tbody>
                    </table>
                  </div>
                </div>
              )}

              {(bill.status !== 'DUE' || bill.paidAmount > 0) && (
                <div className="bill-card-body" style={{ paddingTop: bill.payments?.length ? '0.5rem' : '1rem' }}>
                  <button className="btn-receipt" onClick={() => handleDownloadReceipt(bill.id)} disabled={downloading === bill.id}>
                    {downloading === bill.id ? 'Downloading...' : 'Download Receipt'}
                  </button>
                </div>
              )}
            </div>
          ))}
        </div>
      )}
    </div>
  )
}

export default BillHistory