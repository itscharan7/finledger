import { useEffect, useState, useCallback } from 'react'
import client from '../api/client'
import Layout from '../components/Layout'
import { formatDate } from '../components/LedgerTable'

export default function Admin() {
  const [reports, setReports] = useState([])
  const [logs, setLogs] = useState([])
  const [logPage, setLogPage] = useState(0)
  const [logPages, setLogPages] = useState(0)
  const [running, setRunning] = useState(false)
  const [message, setMessage] = useState('')
  const [error, setError] = useState('')

  const loadReports = useCallback(async () => {
    const res = await client.get('/admin/reconciliation/reports', { params: { page: 0, size: 5 } })
    setReports(res.data.content)
  }, [])

  const loadLogs = useCallback(async (page) => {
    const res = await client.get('/admin/audit-logs', { params: { page, size: 10 } })
    setLogs(res.data.content)
    setLogPages(res.data.totalPages)
  }, [])

  useEffect(() => {
    loadReports().catch(() => setError('Could not load reconciliation reports.'))
  }, [loadReports])

  useEffect(() => {
    loadLogs(logPage).catch(() => setError('Could not load audit logs.'))
  }, [logPage, loadLogs])

  async function runReconciliation() {
    setRunning(true)
    setMessage('')
    setError('')
    try {
      await client.post('/admin/reconciliation/run')
      setMessage('Reconciliation finished.')
      await loadReports()
    } catch (err) {
      setError(err.response?.data?.message || 'Reconciliation failed.')
    } finally {
      setRunning(false)
    }
  }

  return (
    <Layout>
      <h1 className="text-xl font-medium mb-1">Admin</h1>
      <p className="text-sm text-ink-soft mb-8">Reconciliation recomputes every balance from the ledger and corrects any drift.</p>

      <div className="flex items-center justify-between mb-3">
        <h2 className="text-sm font-medium">Reconciliation reports</h2>
        <button onClick={runReconciliation} disabled={running}
          className="bg-navy text-white text-sm font-medium rounded-md px-4 py-2 hover:bg-navy/90 disabled:opacity-50">
          {running ? 'Running…' : 'Run now'}
        </button>
      </div>
      {message && <p className="text-xs text-ledger mb-3">{message}</p>}
      {error && <p className="text-xs text-debit mb-3">{error}</p>}

      <div className="border border-line rounded-md overflow-hidden bg-white mb-10">
        {reports.length === 0 ? (
          <div className="py-10 text-center text-sm text-ink-soft">No reports yet. Run one above.</div>
        ) : (
          <table className="w-full text-sm">
            <thead>
              <tr className="border-b border-line bg-paper text-left text-xs text-ink-soft uppercase tracking-wide">
                <th className="font-medium px-4 py-2.5">Run</th>
                <th className="font-medium px-4 py-2.5 text-right">Accounts</th>
                <th className="font-medium px-4 py-2.5 text-right">Discrepancies</th>
                <th className="font-medium px-4 py-2.5">Status</th>
              </tr>
            </thead>
            <tbody>
              {reports.map((r) => (
                <tr key={r.id} className="border-b border-line last:border-b-0">
                  <td className="px-4 py-3 font-mono text-xs text-ink-soft">{formatDate(r.createdAt)}</td>
                  <td className="px-4 py-3 text-right font-mono tabular">{r.totalAccountsChecked}</td>
                  <td className="px-4 py-3 text-right font-mono tabular">{r.discrepancyCount}</td>
                  <td className="px-4 py-3">
                    <span className={r.status === 'CLEAN' ? 'text-ledger' : 'text-debit'}>{r.status}</span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>

      <h2 className="text-sm font-medium mb-3">Audit log</h2>
      <div className="border border-line rounded-md overflow-hidden bg-white">
        {logs.length === 0 ? (
          <div className="py-10 text-center text-sm text-ink-soft">No audit entries yet.</div>
        ) : (
          <table className="w-full text-sm">
            <thead>
              <tr className="border-b border-line bg-paper text-left text-xs text-ink-soft uppercase tracking-wide">
                <th className="font-medium px-4 py-2.5">When</th>
                <th className="font-medium px-4 py-2.5">Action</th>
                <th className="font-medium px-4 py-2.5">Entity</th>
                <th className="font-medium px-4 py-2.5">Actor</th>
              </tr>
            </thead>
            <tbody>
              {logs.map((l) => (
                <tr key={l.id} className="border-b border-line last:border-b-0">
                  <td className="px-4 py-3 font-mono text-xs text-ink-soft whitespace-nowrap">{formatDate(l.createdAt)}</td>
                  <td className="px-4 py-3 font-mono text-xs">{l.action}</td>
                  <td className="px-4 py-3 text-ink-soft">{l.entityType} #{l.entityId}</td>
                  <td className="px-4 py-3 text-ink-soft">{l.actorId ?? 'system'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>

      {logPages > 1 && (
        <div className="flex items-center justify-between mt-4">
          <button onClick={() => setLogPage((p) => Math.max(0, p - 1))} disabled={logPage === 0}
            className="text-sm border border-line rounded-md px-3 py-1.5 text-ink-soft hover:bg-paper disabled:opacity-40">
            Previous
          </button>
          <span className="text-xs text-ink-soft font-mono">Page {logPage + 1} of {logPages}</span>
          <button onClick={() => setLogPage((p) => Math.min(logPages - 1, p + 1))} disabled={logPage >= logPages - 1}
            className="text-sm border border-line rounded-md px-3 py-1.5 text-ink-soft hover:bg-paper disabled:opacity-40">
            Next
          </button>
        </div>
      )}
    </Layout>
  )
}
