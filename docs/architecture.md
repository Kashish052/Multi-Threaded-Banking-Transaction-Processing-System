
# System Architecture

```mermaid
flowchart LR
    subgraph CLIENT["Client Layer"]
        API["REST API<br/>Controllers"]
        CLI["Benchmark CLI<br/>Main.java"]
    end

    subgraph APPLICATION["Application Layer"]
        MODEL["Request / Result<br/>Models"]
        EXEC["Bounded<br/>TransactionExecutor"]
        PROCESSOR["TransactionProcessor"]
        VALIDATION["Input Validation<br/>& Business Rules"]
    end

    subgraph DATA["Data Access Layer"]
        DB_CONFIG["Database Configuration<br/>HikariCP"]
        JDBC["JDBC Operations<br/>& Transaction Management"]
    end

    subgraph DATABASE["Database Layer — MySQL"]
        CUSTOMER["Customer"]
        ACCOUNT["Account"]
        TRANSACTION["Transaction"]
        AUDIT["Transaction Audit"]
        FAILURE["Failed Transaction"]
    end

    subgraph SUPPORT["Supporting Components"]
        LOG["Structured Logging"]
        EXCEPTION["Exception Handling"]
        REPORT["Reporting Queries"]
    end

    API --> MODEL
    CLI --> MODEL
    MODEL --> EXEC
    EXEC --> PROCESSOR
    PROCESSOR --> VALIDATION
    VALIDATION --> JDBC
    DB_CONFIG --> JDBC

    JDBC <--> CUSTOMER
    JDBC <--> ACCOUNT
    JDBC <--> TRANSACTION
    JDBC <--> AUDIT
    JDBC <--> FAILURE

    PROCESSOR --> LOG
    PROCESSOR --> EXCEPTION
    DATABASE --> REPORT

    classDef client fill:#dbeafe,stroke:#2563eb,color:#1e3a8a
    classDef application fill:#dcfce7,stroke:#16a34a,color:#14532d
    classDef data fill:#fef3c7,stroke:#d97706,color:#78350f
    classDef database fill:#f3e8ff,stroke:#9333ea,color:#581c87
    classDef support fill:#fee2e2,stroke:#dc2626,color:#7f1d1d

    class API,CLI client
    class MODEL,EXEC,PROCESSOR,VALIDATION application
    class DB_CONFIG,JDBC data
    class CUSTOMER,ACCOUNT,TRANSACTION,AUDIT,FAILURE database
    class LOG,EXCEPTION,REPORT support
```

The application is organized into client, application, data access, and database layers. REST controllers and benchmark tooling submit requests to the bounded transaction executor, which delegates processing to the transaction processor. Database operations are handled through JDBC with HikariCP connection pooling. MySQL maintains durable account balances, transaction records, audit history, and failure records. Structured logging, exception handling, and reporting queries provide supporting functionality.
