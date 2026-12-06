import { useEffect, useState } from 'react'
import client, { newIdempotencyKey } from '../api/client'
import Layout from '../components/Layout'
import { formatAmount, formatDate } from '../components/LedgerTable'

export default function Transfer() {
  const [accounts, setAccounts] = useState([])
  const [sourceId, setSourceId] = useState('')
  const [destId, setDestId] = useState('')
  const [amount, setAmount] = useState('')
  const [idemKey, setIdemKey] = useState(newIdempotencyKey())
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [results, setResults] = useState([]) // history of attempts this session

  useEffect(() => {
    client.get('/accounts', { params: { page: 0, size: 20 } }).then((res) => {
      setAccounts(res.data.content)
      if (res.data.content.length > 0) setSourceId(String(res.data.content[0].id))
    })
  }, [])

  async function submit(keyToUse) {
    setError('')
    if (!sourceId || !destId || !amount || Number(amount) <= 0) {
      setError('Fill in the source, destination, and an amount above zero.')
      return
    }
    setLoading(true)
    try {
      const res = await client.post(
        '/transactions/transfer',
        {
          sourceAccountId: Number(sourceId),
          destinationAccountId: Number(destId),
          amount: Number(amount),
        },
        { headers: { 'Idempotency-Key': keyToUse } },
      )
      setResults((prev) => [
        { key: keyToUse, txnId: res.data.id, amount: res.data.amount, at: new Date().toISOString(), ok: true },
        ...prev,
      ])
    } catch (err) {
      const message = err.response?.data?.message || 'Transfer failed.'
      setError(message)
      setResults((prev) => [
        { key: keyToUse, message, at: new Date().toISOString(), ok: false },
        ...prev,
      ])
    } finally {
      setLoading(false)
    }
  }

  const selectedSource = accounts.find((a) => String(a.id) === sourceId)

  return (
    <Layout>
      <h1 className="text-xl font-medium mb-1">Move money</h1>
      <p className="text-sm text-ink-soft mb-8">Transfer funds to another wallet. Each request carries a unique key so a retry can never charge twice.</p>

      <div className="grid grid-cols-1 gap-6">
        <form
          onSubmit={(e) => { e.preventDefault(); submit(idemKey) }}
          className="border border-line rounded-md bg-white p-5 space-y-4"
        >
          <div>
            <label className="block text-xs text-ink-soft mb-1.5">From wallet</label>
            <select
              value={sourceId}
              onChange={(e) => setSourceId(e.target.value)}
              className="w-full border border-line rounded-md px-3 py-2 text-sm bg-white"
            >
              {accounts.map((a) => (
                <option key={a.id} value={a.id}>
                  Wallet #{a.id} — {a.currency} {formatAmount(a.balance)}
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="block text-xs text-ink-soft mb-1.5">To wallet (account ID)</label>
            <input
              type="number"
              value={destId}
              onChange={(e) => setDestId(e.target.value)}
              className="w-full border border-line rounded-md px-3 py-2 text-sm font-mono"
              placeholder="e.g. 2"
            />
          </div>

          <div>
            <label className="block text-xs text-ink-soft mb-1.5">
              Amount {selectedSource ? `(${selectedSource.currency})` : ''}
            </label>
            <input
              type="number"
              step="0.01"
              value={amount}
              onChange={(e) => setAmount(e.target.value)}
              className="w-full border border-line rounded-md px-3 py-2 text-sm font-mono tabular"
              placeholder="0.00"
            />
          </div>

          <div className="border-t border-line pt-4">
            <label className="block text-xs text-ink-soft mb-1.5">Idempotency key for this request</label>
            <div className="flex gap-2">
              <input
                type="text"
                value={idemKey}
                onChange={(e) => setIdemKey(e.target.value)}
                className="flex-1 border border-line rounded-md px-3 py-2 text-xs font-mono bg-paper"
              />
              <button
                type="button"
                onClick={() => setIdemKey(newIdempotencyKey())}
                className="text-xs border border-line rounded-md px-3 text-ink-soft hover:bg-paper"
              >
                New key
              </button>
            </div>
            <p className="text-xs text-ink-soft mt-2">
              Send twice with the same key and the second request returns the first result. Money moves once.
            </p>
          </div>

          {error && <p className="text-xs text-debit">{error}</p>}

          <div className="flex gap-3">
            <button
              type="submit"
              disabled={loading}
              className="bg-navy text-white text-sm font-medium rounded-md px-4 py-2.5 hover:bg-navy/90 disabled:opacity-50"
            >
              {loading ? 'Sending…' : 'Send transfer'}
            </button>
            {results.length > 0 && results[0].ok && (
              <button
                type="button"
                onClick={() => submit(results[0].key)}
                disabled={loading}
                className="text-sm border border-line rounded-md px-4 py-2.5 text-ink-soft hover:bg-paper disabled:opacity-50"
              >
                Retry last request
              </button>
            )}
          </div>
        </form>

        {results.length > 0 && (
          <div>
            <h2 className="text-sm font-medium mb-3">This session</h2>
            <div className="border border-line rounded-md overflow-hidden bg-white">
              {results.map((r, i) => (
                <div key={i} className="px-4 py-3 border-b border-line last:border-b-0 text-sm flex items-start justify-between gap-4">
                  <div>
                    <div className={r.ok ? 'text-ledger' : 'text-debit'}>
                      {r.ok ? `Transaction #${r.txnId} · ${formatAmount(r.amount)}` : r.message}
                    </div>
                    <div className="font-mono text-xs text-ink-soft mt-1">{r.key}</div>
                  </div>
                  <div className="text-xs text-ink-soft whitespace-nowrap">{formatDate(r.at)}</div>
                </div>
              ))}
            </div>
            {results.length > 1 && results[0].ok && results[1].ok && results[0].txnId === results[1].txnId && (
              <p className="text-xs text-ledger mt-3">
                Both attempts returned transaction #{results[0].txnId}. The retry did not move money again.
              </p>
            )}
          </div>
        )}
      </div>
    </Layout>
  )
}
