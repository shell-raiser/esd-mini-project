import { useState, useEffect } from 'react'
import axios from 'axios'

function BillHistory({ studentId, apiBase }) {
  const [activeTab, setActiveTab] = useState('all')
  const [bills, setBills] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [downloading, setDownloading] = useState(null)

  useEffect(() => {
    fetchBills()
  }, [activeTab])

  const fetchBills = async () => {
    setLoading(true)
    setError('')
    try {
      let url = `${apiBase}/bills/student/${studentId}`
      if (activeTab === 'due') {
        url = `${apiBase}/bills/student/${studentId}/due`
      } else if (activeTab === 'paid') {
        url = `${apiBase}/bills/student/${studentId}/paid`
      }
      const response = await axios.get(url)
      setBills(response.data)
    } catch (err) {
      setError('Failed to load bills. Please try again.')
    } finally {
      setLoading(false)
    }
  }

  const handleDownloadReceipt = async (billId) => {
    setDownloading(billId)
    try {
      const response = await axios.get(`${apiBase}/bills/${billId}/receipt`, {
        responseType: 'blob'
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
      alert('Failed to download receipt')
    } finally {
      setDownloading(null)
    }
  }

  const formatDate = (dateStr) => {
    if (!dateStr) return '-'
    const date = new Date(dateStr)
    return date.toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' })
  }

  const formatDateTime = (dateStr) => {
    if (!dateStr) return '-'
    const date = new Date(dateStr)
    return date.toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' }) + ' ' +
           date.toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit' })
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
    return <div className="bill-history"><p style={{textAlign: 'center', padding: '2rem'}}>Loading bills...</p></div>
  }

  if (error) {
    return <div className="bill-history"><p className="error-message" style={{textAlign: 'center'}}>{error}</p></div>
  }

  return (
    <div className="bill-history">
      <h2>Bill History</h2>
      
      <div className="tabs">
        <button className={`tab-btn ${activeTab === 'all' ? 'active' : ''}`} onClick={() => setActiveTab('all')}>
          All Bills
        </button>
        <button className={`tab-btn ${activeTab === 'due' ? 'active' : ''}`} onClick={() => setActiveTab('due')}>
          Due Bills
        </button>
        <button className={`tab-btn ${activeTab === 'paid' ? 'active' : ''}`} onClick={() => setActiveTab('paid')}>
          Paid Bills
        </button>
      </div>

      {bills.length === 0 ? (
        <div className="empty-state">
          <p>No bills found.</p>
          <p style={{fontSize: '0.9rem'}}>{activeTab === 'due' ? 'No due bills at this time.' : activeTab === 'paid' ? 'No paid bills yet.' : 'No bills recorded.'}</p>
        </div>
      ) : (
        <div className="bill-list">
          {bills.map((bill) => (
            <div key={bill.id} className="bill-card">
              <div className="bill-card-header">
                <div className="bill-info">
                  <h3>{bill.description}</h3>
                  <div className="bill-meta">
                    <span>Bill ID: {bill.id}</span>
                    <span>Due: {formatDate(bill.dueDate)}</span>
                  </div>
                </div>
                <div className="bill-status">
                  <span className={`status-badge ${getStatusClass(bill.status)}`}>{bill.status.replace('_', ' ')}</span>
                  <div className="amount-summary">
                    <div className="amount-row total">
                      <span>Total:</span>
                      <span>{formatAmount(bill.totalAmount)}</span>
                    </div>
                    <div className="amount-row paid">
                      <span>Paid:</span>
                      <span>{formatAmount(bill.paidAmount)}</span>
                    </div>
                    <div className="amount-row due">
                      <span>Due:</span>
                      <span>{formatAmount(bill.dueAmount)}</span>
                    </div>
                  </div>
                </div>
              </div>
              
              {(bill.payments && bill.payments.length > 0) && (
                <div className="bill-card-body">
                  <div className="payments-section">
                    <h4>Payment Installments</h4>
                    <table className="payment-table">
                      <thead>
                        <tr>
                          <th>Receipt No.</th>
                          <th>Date</th>
                          <th>Amount</th>
                          <th>Mode</th>
                          <th>Transaction ID</th>
                        </tr>
                      </thead>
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
                <div className="bill-card-body" style={{paddingTop: bill.payments?.length ? '0.5rem' : '1rem'}}>
                  <button 
                    className="btn-receipt" 
                    onClick={() => handleDownloadReceipt(bill.id)}
                    disabled={downloading === bill.id}
                  >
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