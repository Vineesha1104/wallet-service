# Wallet Service

A small REST API for accounts and transfers. All amounts are integer paise.

## Run

```bash
./mvnw spring-boot:run
```

The service listens on `http://localhost:8080` and stores data in `wallet.db`.

## API

- `POST /accounts` with `{"accountId": 1, "balancePaise": 500}` creates an account using the supplied ID and starting balance.
- `POST /accounts/{accountId}/deposits` with `{"amountPaise": 500}` deposits money.
- `POST /transfers` with `{"fromAccountId": 1, "toAccountId": 2, "amountPaise": 200}` transfers money.
- `GET /accounts/{accountId}/balance` reads an account balance.
- `GET /accounts/{accountId}` reads account details.
- `GET /accounts` lists all accounts.

Transfers are transactional and fail with HTTP 409 if the sender has insufficient funds. Invalid or non-positive amounts are rejected.
To make a transfer retry-safe, send an `Idempotency-Key` header. Reusing the key with the same transfer returns the original result without applying it again; using that key for different transfer details returns HTTP 409. SQLite stores account and idempotency data in `wallet.db`, which persists when the service restarts.

## Tests

```bash
./mvnw test
```

The tests cover successful and refused transfers, duplicate account IDs, account retrieval, idempotent transfer retries, and concurrent transfers that preserve the total balance.

One thing I would change with more time is to keep an append-only transfer ledger alongside balances, so every balance change can be audited and reconciled.
