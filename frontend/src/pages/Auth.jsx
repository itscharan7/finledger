import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'

const inputClass =
  'w-full border border-line rounded-md px-3 py-2 text-sm bg-white focus:border-navy outline-none'

export default function Auth() {
  const [mode, setMode] = useState('login')
  const [name, setName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)

  const { login, register } = useAuth()
  const navigate = useNavigate()

  async function handleSubmit(e) {
    e.preventDefault()
    setError('')

    if (mode === 'register' && name.trim().length === 0) return setError('Enter your name.')
    if (!email.includes('@')) return setError('Enter a valid email.')
    if (password.length < 8) return setError('Password needs at least 8 characters.')

    setLoading(true)
    try {
      if (mode === 'login') await login(email, password)
      else await register(name, email, password)
      navigate('/')
    } catch (err) {
      setError(err.response?.data?.message || 'Something went wrong. Check your details and try again.')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="min-h-screen flex items-center justify-center bg-paper px-4">
      <div className="w-full max-w-sm">
        <div className="mb-8">
          <div className="font-mono text-sm tracking-tight text-ink-soft mb-1">FinLedger</div>
          <h1 className="text-xl font-medium text-ink">
            {mode === 'login' ? 'Sign in' : 'Create an account'}
          </h1>
        </div>

        <form onSubmit={handleSubmit} className="space-y-4">
          {mode === 'register' && (
            <div>
              <label className="block text-xs text-ink-soft mb-1.5">Name</label>
              <input type="text" value={name} onChange={(e) => setName(e.target.value)}
                className={inputClass} placeholder="Alice Verma" />
            </div>
          )}
          <div>
            <label className="block text-xs text-ink-soft mb-1.5">Email</label>
            <input type="email" value={email} onChange={(e) => setEmail(e.target.value)}
              className={inputClass} placeholder="you@example.com" />
          </div>
          <div>
            <label className="block text-xs text-ink-soft mb-1.5">Password</label>
            <input type="password" value={password} onChange={(e) => setPassword(e.target.value)}
              className={inputClass} placeholder="At least 8 characters" />
          </div>

          {error && <p className="text-xs text-debit">{error}</p>}

          <button type="submit" disabled={loading}
            className="w-full bg-navy text-white text-sm font-medium rounded-md py-2.5 hover:bg-navy/90 disabled:opacity-50">
            {loading ? 'Please wait…' : mode === 'login' ? 'Sign in' : 'Create account'}
          </button>
        </form>

        <button
          onClick={() => { setMode(mode === 'login' ? 'register' : 'login'); setError('') }}
          className="mt-6 text-xs text-ink-soft hover:text-navy"
        >
          {mode === 'login' ? "Don't have an account? Create one" : 'Already have an account? Sign in'}
        </button>
      </div>
    </div>
  )
}
