import { useEffect, useState, useCallback } from 'react'
import { Link } from 'react-router-dom'
import client, { newIdempotencyKey } from '../api/client'
import Layout from '../components/Layout'
import LedgerTable, { formatAmount } from '../components/LedgerTable'

export default function Dashboard() {
  const [accounts, setAccounts] = useState([])
  const [selectedId, setSelectedId] = useState(null)
  const [recentEntries, setRecentEntries] = useState([])
  const [loading, setLoading] = useState(true)
  const [actionLoading, setActionLoading] = useState(false)
  const [amount, setAmount] = useState('')
  const [actionType, setActionType] = useState(null) // 'deposit' | 'withdraw' | null
  const [error, setError] = useState('')

  const selectedAccount = accounts.find((a) => a.id === selectedId) || null

  const loadAccounts = useCallback(async () => {
    const res = await client.get('/accounts', { params: { page: 0, size: 10 } })
    setAccounts(res.data.content)
    setSelectedId((prev) => prev ?? res.data.content[0]?.id ?? null)
    return res.data.content
  }, [])

  const loadLedger = useCallback(async (accountId) => {
    if (!accountId) return
    const res = await client.get(`/accounts/${accountId}/ledger`, { params: { page: 0, size: 5 } })
    setRecentEntries(res.data.content)
  }, [])

  useEffect(() => {
    loadAccounts().finally(() => setLoading(false))
  }, [loadAccounts])

  useEffect(() => {
    if (selectedId) loadLedger(selectedId)
  }, [selectedId, loadLedger])

  async function createAccount() {
    setActionLoading(true)
    setError('')
    try {
      await client.post('/accounts', { accountType: 'WALLET', currency: 'USD' })
      await loadAccounts()
    } catch (err) {
      setError(err.response?.data?.message || 'Could not create account.')
    } finally {
      setActionLoading(false)
    }
  }

  async function handleQuickAction(e) {
    e.preventDefault()
    if (!selectedAccount || !amount || Number(amount) <= 0) {
      setError('Enter an amount greater than zero.')
      return
    }
    setActionLoading(true)
    setError('')
    try {
      const endpoint = actionType === 'deposit' ? '/transactions/deposit' : '/transactions/withdraw'
      await client.post(
        endpoint,
        { accountId: selectedAccount.id, amount: Number(amount) },
        { headers: { 'Idempotency-Key': newIdempotencyKey() } },
      )
      setAmount('')
      setActionType(null)
      await loadAccounts()
      await loadLedger(selectedAccount.id)
    } catch (err) {
      setError(err.response?.data?.message || 'That action could not be completed.')
    } finally {
      setActionLoading(false)
    }
  }

  if (loading) {
    return <Layout><p className="text-sm text-ink-soft">Loading…</p></Layout>
  }

  if (accounts.length === 0) {
    return (
      <Layout>
        <div className="max-w-sm">
          <h1 className="text-xl font-medium mb-2">No wallet yet</h1>
          <p className="text-sm text-ink-soft mb-6">Create a wallet to start moving money.</p>
          <button onClick={createAccount} disabled={actionLoading}
            className="bg-navy text-white text-sm font-medium rounded-md px-4 py-2.5 hover:bg-navy/90 disabled:opacity-50">
            {actionLoading ? 'Creating…' : 'Create wallet'}
          </button>
          {error && <p className="text-xs text-debit mt-3">{error}</p>}
        </div>
      </Layout>
    )
  }

  return (
    <Layout>
      <div className="mb-8 flex items-start justify-between">
        <div>
          <div className="text-xs text-ink-soft uppercase tracking-wide mb-2">
            Available balance · Wallet #{selectedAccount?.id}
          </div>
          <div className="font-mono text-4xl tabular text-ink">
            {selectedAccount?.currency} {formatAmount(selectedAccount?.balance ?? 0)}
          </div>
          {accounts.length > 1 && (
            <select value={selectedId ?? ''} onChange={(e) => setSelectedId(Number(e.target.value))}
              className="mt-3 text-xs border border-line rounded-md px-2 py-1 bg-white">
              {accounts.map((a) => (
                <option key={a.id} value={a.id}>Wallet #{a.id} — {a.currency}</option>
              ))}
            </select>
          )}
        </div>
        <Link to="/transfer"
          className="bg-navy text-white text-sm font-medium rounded-md px-4 py-2.5 hover:bg-navy/90">
          Move money
        </Link>
      </div>

      <div className="flex gap-2 mb-6">
        <button onClick={() => { setActionType('deposit'); setError('') }}
          className={`text-sm rounded-md px-3 py-1.5 border ${actionType === 'deposit' ? 'border-ledger bg-ledger-soft text-ledger' : 'border-line text-ink-soft hover:bg-paper'}`}>
          Deposit
        </button>
        <button onClick={() => { setActionType('withdraw'); setError('') }}
          className={`text-sm rounded-md px-3 py-1.5 border ${actionType === 'withdraw' ? 'border-debit bg-debit-soft text-debit' : 'border-line text-ink-soft hover:bg-paper'}`}>
          Withdraw
        </button>
      </div>

      {actionType && (
        <form onSubmit={handleQuickAction}
          className="mb-6 flex items-end gap-3 border border-line rounded-md p-4 bg-white">
          <div className="flex-1">
            <label className="block text-xs text-ink-soft mb-1.5">Amount to {actionType}</label>
            <input type="number" step="0.01" value={amount} onChange={(e) => setAmount(e.target.value)}
              className="w-full border border-line rounded-md px-3 py-2 text-sm font-mono tabular"
              placeholder="0.00" autoFocus />
          </div>
          <button type="submit" disabled={actionLoading}
            className="bg-navy text-white text-sm font-medium rounded-md px-4 py-2 hover:bg-navy/90 disabled:opacity-50">
            {actionLoading ? 'Processing…' : 'Confirm'}
          </button>
          <button type="button" onClick={() => { setActionType(null); setAmount(''); setError('') }}
            className="text-sm text-ink-soft px-2 py-2">
            Cancel
          </button>
        </form>
      )}

      {error && <p className="text-xs text-debit mb-6">{error}</p>}

      <div className="mt-8">
        <div className="flex items-center justify-between mb-3">
          <h2 className="text-sm font-medium text-ink">Recent activity</h2>
          <Link to="/ledger" className="text-xs text-ink-soft hover:text-navy">View full ledger</Link>
        </div>
        <LedgerTable entries={recentEntries} />
      </div>
    </Layout>
  )
}
