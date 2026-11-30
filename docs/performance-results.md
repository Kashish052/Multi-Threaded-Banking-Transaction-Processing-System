# Performance Analysis

Project: Multi-Threaded Banking Transaction Processing System  
Benchmark workload: 50,000 transactions per worker configuration  
Database: MySQL  
Purpose: Evaluate throughput and transaction completion under different worker counts.

## 1. Benchmark results

The following results were shared from the project's benchmark runs.

| Worker threads | Total transactions | Successful | Failed | Throughput (TPS) |
|---:|---:|---:|---:|---:|
| 1 | 50,000 | 50,000 | 0 | 191.99 |
| 5 | 50,000 | 50,000 | 0 | 881.25 |
| 10 | 50,000 | 50,000 | 0 | 1,443.16 |
| 20 | 50,000 | 50,000 | 0 | 2,015.44 |

Total across the four reported runs: 200,000 successful transaction executions and zero reported failures.

The 10-worker run also produced this detailed log record:

```text
2026-11-28T11:29:12.163+05:30 INFO
[com.kashish.bank.benchmark.BenchmarkRunner.main()]
c.k.bank.benchmark.BenchmarkRunner -
benchmark workers=10 total=50000 successful=50000 failed=0
elapsedSeconds=34.6461401 TPS=1443.162206689801 failureReasons={}
```

## 2. Throughput comparison

Throughput increased as the worker count increased in the reported tests.

| Worker configuration | TPS | Approximate throughput relative to 1 worker |
|---:|---:|---:|
| 1 | 191.99 | 1.00x |
| 5 | 881.25 | 4.59x |
| 10 | 1,443.16 | 7.52x |
| 20 | 2,015.44 | 10.50x |

The 20-worker run delivered the highest measured throughput among the supplied configurations. The increase is not linear with worker count: doubling workers from 10 to 20 did not double throughput. This suggests diminishing returns as concurrency increases.

## 3. Observations

### Successful completion

All four reported configurations completed 50,000 transactions with zero failures. This is positive evidence for the tested workload and configurations. It does not prove that every possible concurrency, failure or production scenario is covered.

### Concurrency benefit

Increasing workers from 1 to 5 and then to 10 substantially increased throughput. The 20-worker configuration increased throughput further, but with a smaller proportional gain than the earlier worker increases.

### Potential bottlenecks to investigate

The benchmark results alone do not identify a single bottleneck. Areas to measure include:

- Database connection-pool wait time and pool saturation.
- Row-level lock contention on accounts updated by concurrent transactions.
- Transaction commit latency and database I/O.
- Executor queue depth, worker utilization and task wait time.
- Index efficiency and query execution time.
- CPU and memory utilization during each run.

Do not claim that a particular subsystem is saturated without measurements such as connection-pool metrics, lock-wait data, CPU utilization or database timing.

## 4. SQL performance observations

The query-plan analysis is documented separately in `query-analysis.md`.

- Source-account history lookup used `idx_txn_source_time`.
- The aggregation query's reported access type changed from ALL to index after adding `idx_txn_type_status`.
- The customer history join used primary-key and secondary-index access paths, with Using filesort reported.

These plan observations support the use of indexes for the examined access patterns. They do not, by themselves, quantify end-to-end benchmark impact.

## 5. Conclusion

For the supplied 50,000-transaction workload, throughput increased from 191.99 TPS at one worker to 2,015.44 TPS at 20 workers. All reported runs completed successfully with zero failures. The results show that the application benefits from concurrent processing in the tested range, while the diminishing proportional gain at higher concurrency indicates that further scaling should be measured rather than assumed.

## 6. Recommended next measurements

For a reproducible final performance evaluation, capture the following for every worker configuration:

1. Exact elapsed time and calculated TPS.
2. CPU and memory utilization.
3. Connection-pool active, idle and pending connection counts.
4. Database lock waits and transaction duration.
5. Executor active thread count and queue depth.
6. Warm-up policy, database state, machine configuration and number of repeated runs.
7. Median and spread across repeated benchmark runs.

A single run per worker configuration is useful as an initial result, but repeated runs are needed for a more reliable comparison.
