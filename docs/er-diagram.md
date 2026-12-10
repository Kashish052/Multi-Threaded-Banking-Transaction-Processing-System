
# Entity Relationship Diagram

```mermaid
flowchart LR
    C["CUSTOMER<br/>customer_id (PK)<br/>full_name<br/>email"]

    A["ACCOUNT<br/>account_no (PK)<br/>customer_id (FK)<br/>balance<br/>status"]

    T["TRANSACTION<br/>transaction_id (PK)<br/>source_account (FK)<br/>destination_account (FK)<br/>amount<br/>status"]

    TA["TRANSACTION_AUDIT<br/>audit_id (PK)<br/>transaction_id<br/>status<br/>reason"]

    FT["FAILED_TRANSACTION<br/>failure_id (PK)<br/>transaction_id<br/>failure_reason"]

    C -->|"1 : N — owns"| A
    A -->|"1 : N — source account"| T
    A -->|"1 : N — destination account"| T
    T -->|"1 : N — produces"| TA
    T -.->|"failure details (no FK)"| FT

    classDef customer fill:#dbeafe,stroke:#2563eb,color:#1e3a8a,stroke-width:1.5px
    classDef account fill:#dcfce7,stroke:#16a34a,color:#14532d,stroke-width:1.5px
    classDef transaction fill:#fef3c7,stroke:#d97706,color:#78350f,stroke-width:1.5px
    classDef audit fill:#f3e8ff,stroke:#9333ea,color:#581c87,stroke-width:1.5px
    classDef failed fill:#fee2e2,stroke:#dc2626,color:#7f1d1d,stroke-width:1.5px

    class C customer
    class A account
    class T transaction
    class TA audit
    class FT failed
```

`FAILED_TRANSACTION` intentionally retains failure details independently of the rolled-back monetary transaction. It is linked by the submitted transaction identifier rather than a foreign key so failures can also be recorded when an account identifier is invalid.
