SELECT
    activity.account_no,
    COUNT(*) AS transaction_count
FROM (
    SELECT source_account AS account_no
    FROM transactions
    WHERE source_account IS NOT NULL
      AND source_account NOT LIKE 'BENCH-%'

    UNION ALL

    SELECT destination_account AS account_no
    FROM transactions
    WHERE destination_account IS NOT NULL
      AND destination_account NOT LIKE 'BENCH-%'

    UNION ALL

    SELECT source_account AS account_no
    FROM failed_transaction
    WHERE source_account IS NOT NULL
      AND source_account NOT LIKE 'BENCH-%'

    UNION ALL

    SELECT destination_account AS account_no
    FROM failed_transaction
    WHERE destination_account IS NOT NULL
      AND destination_account NOT LIKE 'BENCH-%'
) AS activity
GROUP BY activity.account_no
ORDER BY transaction_count DESC, activity.account_no
LIMIT 10;


SELECT
    failure_reason,
    COUNT(*) AS failed_transaction_count,
    COALESCE(SUM(amount), 0.00) AS total_attempted_amount
FROM failed_transaction
GROUP BY failure_reason
ORDER BY failed_transaction_count DESC, failure_reason;


SELECT
    DATE(created_at) AS transaction_date,
    transaction_type,
    COUNT(*) AS transaction_count,
    SUM(amount) AS total_transaction_amount
FROM transactions
WHERE source_account NOT LIKE 'BENCH-%'
  AND (
      destination_account IS NULL
      OR destination_account NOT LIKE 'BENCH-%'
  )
GROUP BY DATE(created_at), transaction_type
ORDER BY transaction_date DESC, transaction_type;


SELECT
    activity.account_no,
    COUNT(*) AS transaction_count
FROM (
    SELECT source_account AS account_no
    FROM transactions
    WHERE source_account IS NOT NULL
      AND source_account NOT LIKE 'BENCH-%'

    UNION ALL

    SELECT destination_account AS account_no
    FROM transactions
    WHERE destination_account IS NOT NULL
      AND destination_account NOT LIKE 'BENCH-%'

    UNION ALL

    SELECT source_account AS account_no
    FROM failed_transaction
    WHERE source_account IS NOT NULL
      AND source_account NOT LIKE 'BENCH-%'

    UNION ALL

    SELECT destination_account AS account_no
    FROM failed_transaction
    WHERE destination_account IS NOT NULL
      AND destination_account NOT LIKE 'BENCH-%'
) AS activity
GROUP BY activity.account_no
HAVING COUNT(*) > 10
ORDER BY transaction_count DESC, activity.account_no;


SELECT
    history.transaction_id,
    history.transaction_type,
    history.source_account,
    history.destination_account,
    history.amount,
    history.status,
    history.failure_reason,
    history.created_at
FROM (
    SELECT
        t.transaction_id,
        t.transaction_type,
        t.source_account,
        t.destination_account,
        t.amount,
        t.status,
        CAST(NULL AS CHAR(255)) AS failure_reason,
        t.created_at
    FROM transactions t
    WHERE EXISTS (
        SELECT 1
        FROM account a
        WHERE a.customer_id = 1
          AND a.account_no NOT LIKE 'BENCH-%'
          AND (
              a.account_no = t.source_account
              OR a.account_no = t.destination_account
          )
    )

    UNION ALL

    SELECT
        f.transaction_id,
        f.transaction_type,
        f.source_account,
        f.destination_account,
        f.amount,
        f.status,
        f.failure_reason,
        f.created_at
    FROM failed_transaction f
    WHERE EXISTS (
        SELECT 1
        FROM account a
        WHERE a.customer_id = 1
          AND a.account_no NOT LIKE 'BENCH-%'
          AND (
              a.account_no = f.source_account
              OR a.account_no = f.destination_account
          )
    )
) AS history
ORDER BY history.created_at DESC, history.transaction_id;
