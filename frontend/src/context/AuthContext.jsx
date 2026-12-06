import { createContext, useContext, useState, useCallback } from 'react'
import client from '../api/client'

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(() => {
    const stored = localStorage.getItem('finledger_user')
    return stored ? JSON.parse(stored) : null
  })

  const saveSession = (data) => {
    localStorage.setItem('finledger_token', data.token)
    const userData = { userId: data.userId, name: data.name, email: data.email, role: data.role }
    localStorage.setItem('finledger_user', JSON.stringify(userData))
    setUser(userData)
    return userData
  }

  const login = useCallback(async (email, password) => {
    const res = await client.post('/auth/login', { email, password })
    return saveSession(res.data)
  }, [])

  const register = useCallback(async (name, email, password) => {
    const res = await client.post('/auth/register', { name, email, password })
    return saveSession(res.data)
  }, [])

  const logout = useCallback(() => {
    localStorage.removeItem('finledger_token')
    localStorage.removeItem('finledger_user')
    setUser(null)
  }, [])

  return (
    <AuthContext.Provider value={{ user, login, register, logout, isAdmin: user?.role === 'ROLE_ADMIN' }}>
      {children}
    </AuthContext.Provider>
  )
}

export function useAuth() {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider')
  return ctx
}
