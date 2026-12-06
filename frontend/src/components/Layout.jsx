import { NavLink, useNavigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'

const navItems = [
  { to: '/', label: 'Dashboard', end: true },
  { to: '/transfer', label: 'Move money' },
  { to: '/ledger', label: 'Ledger' },
]

const linkClass = ({ isActive }) =>
  `block px-3 py-2 text-sm rounded-md ${
    isActive ? 'bg-navy-soft text-navy font-medium' : 'text-ink-soft hover:bg-paper'
  }`

export default function Layout({ children }) {
  const { user, logout, isAdmin } = useAuth()
  const navigate = useNavigate()

  function handleLogout() {
    logout()
    navigate('/login')
  }

  return (
    <div className="min-h-screen flex">
      <aside className="w-60 shrink-0 border-r border-line bg-white flex flex-col">
        <div className="px-6 py-6 border-b border-line">
          <div className="font-mono text-sm tracking-tight text-ink-soft">FinLedger</div>
          <div className="text-xs text-ink-soft mt-0.5">Ledger &amp; settlement</div>
        </div>

        <nav className="flex-1 px-3 py-4 space-y-1">
          {navItems.map((item) => (
            <NavLink key={item.to} to={item.to} end={item.end} className={linkClass}>
              {item.label}
            </NavLink>
          ))}
          {isAdmin && (
            <NavLink to="/admin" className={linkClass}>Admin</NavLink>
          )}
        </nav>

        <div className="px-6 py-4 border-t border-line">
          <div className="text-sm font-medium text-ink truncate">{user?.name}</div>
          <div className="text-xs text-ink-soft truncate mb-3">{user?.email}</div>
          <button onClick={handleLogout} className="text-xs text-ink-soft hover:text-debit">
            Sign out
          </button>
        </div>
      </aside>

      <main className="flex-1 min-w-0">
        <div className="max-w-4xl mx-auto px-8 py-10">{children}</div>
      </main>
    </div>
  )
}
