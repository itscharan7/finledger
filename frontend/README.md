# FinLedger Web

React frontend for the FinLedger backend. Vite + React 18 + Tailwind + React Router + Axios.

## Run it

1. Start the backend first (from the finledger folder): `docker compose up`
   It must be reachable at http://localhost:8080
2. In this folder:

```bash
npm install
npm run dev
```

3. Open http://localhost:5173

If your backend runs somewhere else, copy `.env.example` to `.env` and change `VITE_API_BASE_URL`.

## Pages

| Page | What it shows |
|---|---|
| Sign in / Create account | JWT login and registration |
| Dashboard | Balance, deposit / withdraw, recent ledger entries |
| Move money | Transfers with a visible Idempotency-Key and a "Retry last request" button |
| Ledger | Full paginated debit / credit ledger per wallet |
| Admin (admin role only) | Run reconciliation, view reports and the audit log |

## Demo flow (matches the backend demo)

1. Sign in as `admin@finledger.com` / `Admin@123`, or register two users.
2. Create a wallet for each user, then deposit into the first.
3. Go to Move money, enter the second wallet's ID, send a transfer.
4. Click **Retry last request**. Same key, same transaction number, money moves once.
5. Open Ledger to see the matching debit and credit rows.
6. As admin, open Admin and click Run now.

## Notes

- The JWT is kept in localStorage. Fine for a portfolio project; a production app would prefer httpOnly cookies.
- Wallets are created in USD from the dashboard. Transfers need both wallets in the same currency, as the backend enforces.
