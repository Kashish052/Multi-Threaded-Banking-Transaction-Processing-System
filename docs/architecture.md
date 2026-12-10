
# System Architecture

```mermaid
flowchart LR
    subgraph FRONTEND["Frontend Layer — React"]
        UI["React UI<br/>Dashboard & Pages"]
        AUTH["Authentication<br/>& Protected Routes"]
        AXIOS["Axios API Client"]
    end

    subgraph CLIENT["Backend API Layer — Spring Boot"]
        API["REST Controllers<br/>Transaction & Dashboard"]
        MODEL["Request / Result<br/>Models"]
    end

    subgraph APPLICATION["Application Layer"]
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
        CLI["Benchmark CLI"]
        LOG["Structured Logging"]
        EXCEPTION["Exception Handling"]
        REPORT["SQL Reporting Queries"]
    end

    UI --> AUTH
    AUTH --> AXIOS
    AXIOS <-->|"HTTP / JSON"| API
    API --> MODEL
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

    CLI --> EXEC
    PROCESSOR --> LOG
    PROCESSOR --> EXCEPTION
    DATABASE --> REPORT

    classDef frontend fill:#dbeafe,stroke:#2563eb,color:#1e3a8a,stroke-width:1.5px
    classDef api fill:#e0e7ff,stroke:#4f46e5,color:#312e81,stroke-width:1.5px
    classDef application fill:#dcfce7,stroke:#16a34a,color:#14532d,stroke-width:1.5px
    classDef data fill:#fef3c7,stroke:#d97706,color:#78350f,stroke-width:1.5px
    classDef database fill:#f3e8ff,stroke:#9333ea,color:#581c87,stroke-width:1.5px
    classDef support fill:#fee2e2,stroke:#dc2626,color:#7f1d1d,stroke-width:1.5px

    class UI,AUTH,AXIOS frontend
    class API,MODEL api
    class EXEC,PROCESSOR,VALIDATION application
    class DB_CONFIG,JDBC data
    class CUSTOMER,ACCOUNT,TRANSACTION,AUDIT,FAILURE database
    class CLI,LOG,EXCEPTION,REPORT support
```

The system follows a layered architecture. The React frontend provides the banking dashboard, authentication, and transaction interfaces. It communicates with Spring Boot REST APIs through Axios using HTTP/JSON. The backend processes requests through a bounded transaction executor and transaction processor, with JDBC and HikariCP managing database access. MySQL stores customer, account, transaction, audit, and failure records. Benchmark tooling, structured logging, exception handling, and SQL reporting support performance testing and monitoring.
