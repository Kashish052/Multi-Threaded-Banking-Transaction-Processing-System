# SQL Query Execution Plan Analysis

Project: Multi-Threaded Banking Transaction Processing System  
Database: MySQL (bankdb)  
Purpose: Evaluate index usage and query execution behavior using EXPLAIN and EXPLAIN ANALYZE.

Evidence note: This document records the execution-plan output and benchmark/query details shared during project development. Where the original complete output was not available in the conversation, the analysis explicitly identifies the limitation instead of inventing measurements.

## 1. Transaction lookup by source account

### Query

```sql
EXPLAIN
SELECT *
FROM transactions
WHERE source_account = 'ACC1001'
ORDER BY created_at DESC;
```

### Plan observations

The previously shared plan indicated use of the composite index `idx_txn_source_time` and a backward index scan for descending timestamp order.

- Index: `idx_txn_source_time`
- Access approach: Index lookup on source_account
- Sort direction: Reverse/backward scan for `ORDER BY created_at DESC`
- Interpretation: The composite index is intended to support filtering by source account and retrieving rows in timestamp order without a separate filesort for this access pattern.

The complete tabular EXPLAIN output for this query should be retained with the project evidence if available.

### Actual execution using EXPLAIN ANALYZE

```sql
EXPLAIN ANALYZE
SELECT *
FROM transactions
WHERE source_account = 'ACC1001'
ORDER BY created_at DESC;
```

Observed output:

```text
-> Index lookup on transactions using idx_txn_source_time
   (source_account='ACC1001') (reverse)
   (cost=1.1 rows=1)
   (actual time=0.0325..0.0325 rows=0 loops=1)
```

| Metric | Observed value |
|---|---:|
| Index used | `idx_txn_source_time` |
| Estimated rows | 1 |
| Actual rows | 0 |
| Actual time | 0.0325 ms |
| Loops | 1 |
| Scan direction | Reverse |

Interpretation: MySQL used the intended index and completed the lookup operation in approximately 0.0325 ms. No matching row was returned for ACC1001 at the time of this execution. This is a data/result observation, not evidence of an index failure. The timing is specific to this execution and should not be treated as a general benchmark.

## 2. Transaction aggregation by type and status

### Query

```sql
EXPLAIN
SELECT
    transaction_type,
    status,
    COUNT(*) AS total_transactions,
    SUM(amount) AS total_amount
FROM transactions
GROUP BY transaction_type, status;
```

### Index considered

```sql
CREATE INDEX idx_txn_type_status
ON transactions (transaction_type, status);
```

### Plan observations recorded during development

The plan comparison shared during development showed:

| Plan characteristic | Before index | After index |
|---|---|---|
| Access type | ALL (full table scan) | index (index scan) |
| Index | None | `idx_txn_type_status` |
| Estimated rows | 1,385,507 | 1,385,507 |
| Extra | Using temporary | Temporary-table indicator absent in the reported plan |

Interpretation: The composite index changed the access method from a full table scan to an index scan. The estimated row count remained 1,385,507, so the index did not eliminate the need to examine the relevant entries. Because the query calculates SUM(amount) and COUNT(*), the optimizer may still need to access table data depending on the selected index and execution plan.

The exact complete before/after EXPLAIN rows and an EXPLAIN ANALYZE timing were not retained in the supplied conversation evidence. Do not report an actual runtime improvement until those measurements are captured.

## 3. Customer transaction history join

### Query

```sql
EXPLAIN
SELECT
    c.customer_id,
    c.full_name,
    a.account_no,
    t.transaction_id,
    t.transaction_type,
    t.amount,
    t.status,
    t.created_at
FROM customer c
JOIN account a
    ON c.customer_id = a.customer_id
JOIN transactions t
    ON a.account_no = t.source_account
WHERE c.customer_id = 1
ORDER BY t.created_at DESC;
```

### Observed EXPLAIN output

| Table | Access type | Possible keys | Selected key | Estimated rows | Extra |
|---|---|---|---|---:|---|
| c | const | PRIMARY | PRIMARY | 1 | Using filesort |
| t | range | idx_txn_source_time | idx_txn_source_time | 39 | Using index condition |
| a | eq_ref | PRIMARY, idx_account_customer | PRIMARY | 1 | Using where |

Additional observed details:

- Customer lookup uses the primary key.
- Transaction lookup uses `idx_txn_source_time`.
- Account lookup uses the account primary key and is an eq_ref lookup.
- The plan reports Using filesort, indicating an additional sort operation for the requested ordering.
- MySQL chooses the join order; the displayed order is not required to match the textual order of the FROM clause.

Interpretation: The optimizer uses indexed lookups for the customer, transaction and account access paths. The estimated 39 transaction rows are an optimizer estimate, not the actual number returned. The Using filesort indicator identifies a sorting operation that may be worth investigating if this query becomes performance-sensitive.

## Overall findings

1. `idx_txn_source_time` supports source-account transaction lookups and descending timestamp retrieval.
2. `idx_txn_type_status` changes the reported aggregation access method from a full table scan to an index scan, but the query still processes a large estimated number of entries.
3. The customer-history join uses primary-key and secondary-index access paths, while the plan still reports filesort.
4. EXPLAIN reports optimizer estimates. Use EXPLAIN ANALYZE to obtain actual execution information.
5. Query timings depend on data volume, cache state, hardware, concurrent load and database configuration.

## Reproduction checklist

- Run all three queries against the same database snapshot.
- Save the complete EXPLAIN output for each query.
- Run EXPLAIN ANALYZE for each query where supported by the installed MySQL version.
- Record actual rows, loops and timing from the tree output.
- Compare plans before and after any index change.
- Do not describe estimated rows as actual rows or a single execution time as a stable benchmark.
