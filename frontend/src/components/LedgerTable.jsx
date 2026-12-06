const currencyFmt = new Intl.NumberFormat('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })

export function formatAmount(amount) {
  return currencyFmt.format(Number(amount))
}

export function formatDate(iso) {
  const d = new Date(iso)
  return d.toLocaleString(undefined, {
    month: 'short', day: 'numeric', year: 'numeric',
    hour: '2-digit', minute: '2-digit',
  })
}

export default function LedgerTable({ entries }) {
  if (!entries || entries.length === 0) {
    return (
      <div className="border border-line rounded-md py-16 text-center text-sm text-ink-soft bg-white">
        No ledger entries yet.
      </div>
    )
  }

  return (
    <div className="border border-line rounded-md overflow-hidden">
      <table className="w-full text-sm">
        <thead>
          <tr className="border-b border-line bg-paper text-left text-xs text-ink-soft uppercase tracking-wide">
            <th className="font-medium px-4 py-2.5">Date</th>
            <th className="font-medium px-4 py-2.5">Entry</th>
            <th className="font-medium px-4 py-2.5 text-right">Debit</th>
            <th className="font-medium px-4 py-2.5 text-right">Credit</th>
          </tr>
        </thead>
        <tbody>
          {entries.map((entry, i) => (
            <tr
              key={entry.id}
              className={`border-b border-line last:border-b-0 ${i % 2 === 1 ? 'bg-paper/50' : 'bg-white'}`}
            >
              <td className="px-4 py-3 font-mono text-xs text-ink-soft whitespace-nowrap">
                {formatDate(entry.createdAt)}
              </td>
              <td className="px-4 py-3 text-ink-soft">Transaction #{entry.transactionId}</td>
              <td className="px-4 py-3 text-right font-mono tabular">
                {entry.entryType === 'DEBIT' && (
                  <span className="text-debit">{formatAmount(entry.amount)}</span>
                )}
              </td>
              <td className="px-4 py-3 text-right font-mono tabular">
                {entry.entryType === 'CREDIT' && (
                  <span className="text-ledger">{formatAmount(entry.amount)}</span>
                )}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
