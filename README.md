# Financial Ledger API with Double-Entry Bookkeeping

## Overview
A robust financial ledger API implementing the principles of double-entry bookkeeping. This service provides absolute data integrity and auditability, built on Spring Boot and PostgreSQL, ensuring ACID properties for all financial transactions and protecting against issues like negative balances.

## Setup Instructions

### Prerequisites
- Docker and Docker Compose installed.

### Running with Docker Compose
1. Ensure Docker is running.
2. In the root directory of the project, run:
   ```bash
   docker-compose up --build
   ```
3. The application will start at `http://localhost:8080`.
4. PostgreSQL will be accessible on `localhost:5432`.

### Testing the Application
We have provided a Postman collection `postman_collection.json`. You can import this file into Postman or any compatible API client and test all the available endpoints. The endpoints include Account Creation, Info, Ledger History, Transfers, Deposits, and Withdrawals.

## Design Decisions

### Double-Entry Bookkeeping Model
The double-entry model revolves around the concept that every financial transaction must be matched. Two tables are at the core:
1. `transactions`: Represents the business intent (e.g., Transfer, Deposit) and holds high-level status and metadata.
2. `ledger_entries`: Holds the immutable records of a single credit or debit operation.
Every time a Transfer occurs, two separate `LedgerEntry` records are made:
- A `DEBIT` entry against the source account.
- A `CREDIT` entry against the destination account.
When an account balance is queried, the balance is deterministically calculated by aggregating these immutable records in real-time, enforcing the system's single source of truth.

### ACID Properties for Transactions
Transactions are managed utilizing Spring's `@Transactional` boundary and PostgreSQL's underlying strong ACID compliance. Inside the `TransactionService`, operations modifying the database are wrapped in a single database transaction.
Transactions ensure that either both the Debit and Credit ledgers are committed successfully along with the transaction record, or if an insufficient funds error occurs, the entire operation is rolled back, preventing orphaned or disconnected ledger entries.

### Choice of Transaction Isolation Level
We have selected `REPEATABLE_READ` as the transaction isolation level on the Spring service methods. 
This prevents Dirty Reads and Non-Repeatable Reads. More critically, to stop race conditions during concurrent transactions on the *same* account, we use **Pessimistic Write Locks** (`SELECT ... FOR UPDATE`) on the `Account` entity before attempting to read current balances or write new transactions. This ensures that no other transaction can process an operation on that account until the current one concludes, ensuring balance correctness unconditionally. We sort account IDs before acquiring locks to prevent deadlocks when there are concurrent bi-directional transfers.

### Balance Calculation & Preventing Negative Balances
- **Balance Calculation:** There is no "current_balance" column. The balance is dynamically computed via a DB aggregate query: `SELECT SUM(CASE WHEN entryType = 'CREDIT' THEN amount ELSE -amount END) FROM ledger_entries WHERE account_id = ?`.
- **Negative Balances:** After locking the account and before creating `LedgerEntry` records, the `TransactionService` evaluates the dynamically calculated balance against the requested transaction amount. If `amount > balance`, it throws an `InsufficientFundsException` (returns HTTP 422 Unprocessable Entity) and safely exits before any mutation happens.

## Architecture Diagram

```mermaid
sequenceDiagram
    participant Client
    participant API Controller
    participant Transaction Service
    participant Database (PostgreSQL)

    Client->>API Controller: POST /transfers (source, dest, amount)
    API Controller->>Transaction Service: executeTransfer(request)
    
    activate Transaction Service
    Note over Transaction Service,Database (PostgreSQL): Begin Transaction (REPEATABLE_READ)
    
    Transaction Service->>Database (PostgreSQL): SELECT ... FOR UPDATE (Lock Accounts)
    Database (PostgreSQL)-->>Transaction Service: Return Accounts
    
    Transaction Service->>Database (PostgreSQL): Calculate Source Balance from Ledger
    Database (PostgreSQL)-->>Transaction Service: Valid Balance Returned
    
    alt Balance < Amount
        Transaction Service-->>API Controller: Throws InsufficientFundsException
        Note over Transaction Service,Database (PostgreSQL): Rollback Transaction
        API Controller-->>Client: HTTP 422 Unprocessable Entity
    else Balance >= Amount
        Transaction Service->>Database (PostgreSQL): INSERT BankTransaction (PENDING->COMPLETED)
        Transaction Service->>Database (PostgreSQL): INSERT LedgerEntry (DEBIT, Source)
        Transaction Service->>Database (PostgreSQL): INSERT LedgerEntry (CREDIT, Dest)
        
        Note over Transaction Service,Database (PostgreSQL): Commit Transaction
        Transaction Service-->>API Controller: Return Transaction Details
        API Controller-->>Client: HTTP 201 Created
    end
    deactivate Transaction Service
```

## Database Schema Diagram (ERD)

```mermaid
erDiagram
    ACCOUNT {
        bigint id PK
        varchar user_id
        varchar type "CHECKING, SAVINGS"
        varchar currency
        varchar status "ACTIVE, FROZEN"
        timestamp created_at
    }

    TRANSACTION {
        bigint id PK
        varchar type "TRANSFER, DEPOSIT, WITHDRAWAL"
        bigint source_account_id FK
        bigint destination_account_id FK
        decimal amount
        varchar currency
        varchar status "COMPLETED, FAILED"
        varchar description
        timestamp created_at
    }

    LEDGER_ENTRY {
        bigint id PK
        bigint account_id FK
        bigint transaction_id FK
        varchar entry_type "CREDIT, DEBIT"
        decimal amount
        timestamp created_at
    }

    ACCOUNT ||--o{ TRANSACTION : "Source"
    ACCOUNT ||--o{ TRANSACTION : "Destination"
    ACCOUNT ||--o{ LEDGER_ENTRY : "Has"
    TRANSACTION ||--|{ LEDGER_ENTRY : "Generates"
```
