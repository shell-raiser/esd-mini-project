import { useState, useEffect } from 'react'
import './App.css'
import Login from './components/Login'
import BillHistory from './components/BillHistory'

const API_BASE = 'http://localhost:8080/api'

function App() {
  const [isLoggedIn, setIsLoggedIn] = useState(false)
  const [student, setStudent] = useState(null)

  useEffect(() => {
    const savedStudent = localStorage.getItem('student')
    if (savedStudent) {
      setStudent(JSON.parse(savedStudent))
      setIsLoggedIn(true)
    }
  }, [])

  const handleLogin = (studentData) => {
    setStudent(studentData)
    setIsLoggedIn(true)
    localStorage.setItem('student', JSON.stringify(studentData))
  }

  const handleLogout = () => {
    setStudent(null)
    setIsLoggedIn(false)
    localStorage.removeItem('student')
  }

  if (!isLoggedIn) {
    return <Login onLogin={handleLogin} apiBase={API_BASE} />
  }

  return (
    <div className="app">
      <header className="header">
        <div className="header-content">
          <h1>Student Bill History</h1>
          <div className="user-info">
            <span>Welcome, {student.studentName}</span>
            <button className="btn-logout" onClick={handleLogout}>Logout</button>
          </div>
        </div>
      </header>
      <main className="main">
        <BillHistory studentId={student.studentId} apiBase={API_BASE} />
      </main>
    </div>
  )
}

export default App