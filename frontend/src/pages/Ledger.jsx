import { useEffect, useState } from 'react'
import client from '../api/client'
import Layout from '../components/Layout'
import LedgerTable from '../components/LedgerTable'

export default function Ledger() {
  const [accounts, setAccounts] = useState([])
  const [accountId, setAccountId] = useState('')
  const [entries, setEntries] = useState([])
  const [page, setPage] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    client.get('/accounts', { params: { page: 0, size: 20 } }).then((res) => {
      setAccounts(res.data.content)
      if (res.data.content.length > 0) setAccountId(String(res.data.content[0].id))
      else setLoading(false)
    })
  }, [])

  useEffect(() => {
    if (!accountId) return
    setLoading(true)
    client
      .get(`/accounts/${accountId}/ledger`, { params: { page, size: 10 } })
      .then((res) => {
        setEntries(res.data.content)
        setTotalPages(res.data.totalPages)
      })
      .finally(() => setLoading(false))
  }, [accountId, page])

  return (
    <Layout>
      <div className="flex items-end justify-between mb-6">
        <div>
          <h1 className="text-xl font-medium mb-1">Ledger</h1>
          <p className="text-sm text-ink-soft">Every entry is permanent. Balance is the sum of credits minus debits.</p>
        </div>
        {accounts.length > 0 && (
          <select
            value={accountId}
            onChange={(e) => { setAccountId(e.target.value); setPage(0) }}
            className="text-sm border border-line rounded-md px-3 py-2 bg-white"
          >
            {accounts.map((a) => (
              <option key={a.id} value={a.id}>Wallet #{a.id} — {a.currency}</option>
            ))}
          </select>
        )}
      </div>

      {loading ? <p className="text-sm text-ink-soft">Loading…</p> : <LedgerTable entries={entries} />}

      {totalPages > 1 && (
        <div className="flex items-center justify-between mt-4">
          <button
            onClick={() => setPage((p) => Math.max(0, p - 1))}
            disabled={page === 0}
            className="text-sm border border-line rounded-md px-3 py-1.5 text-ink-soft hover:bg-paper disabled:opacity-40"
          >
            Previous
          </button>
          <span className="text-xs text-ink-soft font-mono">Page {page + 1} of {totalPages}</span>
          <button
            onClick={() => setPage((p) => Math.min(totalPages - 1, p + 1))}
            disabled={page >= totalPages - 1}
            className="text-sm border border-line rounded-md px-3 py-1.5 text-ink-soft hover:bg-paper disabled:opacity-40"
          >
            Next
          </button>
        </div>
      )}
    </Layout>
  )
}
