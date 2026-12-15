
```mermaid
%%{init: {"themeVariables": {"fontSize": "30px"}, "flowchart": {"nodeSpacing": 55, "rankSpacing": 75, "htmlLabels": true}}}%%
flowchart LR
    subgraph FRONTEND["1. FRONTEND - REACT"]
        direction TB
        UI["React UI<br/>Dashboard & Pages"]
        AUTH["Authentication<br/>Protected Routes"]
        UI --> AUTH
    end

    subgraph MIDDLE["BACKEND PROCESSING"]
        direction TB

        subgraph API_LAYER["2. BACKEND API - SPRING BOOT"]
            direction TB
            API["REST Controllers"]
            MODEL["Request / Result Models"]
            API --> MODEL
        end

        subgraph APPLICATION["3. APPLICATION LAYER"]
            direction TB
            EXEC["Bounded TransactionExecutor"]
            PROCESSOR["TransactionProcessor"]
            VALIDATION["Input Validation & Business Rules"]
            EXEC --> PROCESSOR --> VALIDATION
        end

        MODEL --> EXEC
    end

    subgraph DATA["4. DATA ACCESS LAYER"]
        direction TB
        CONFIG["Database Configuration - HikariCP"]
        JDBC["JDBC Operations<br/>Transaction Management"]
        CONFIG --> JDBC
    end

    subgraph DATABASE["5. DATABASE - MYSQL"]
        direction TB
        CUSTOMER[("Customer")]
        ACCOUNT[("Account")]
        TRANSACTION[("Transaction")]
        AUDIT[("Transaction Audit")]
        FAILURE[("Failed Transaction")]
    end

    subgraph SUPPORT["6. SUPPORTING COMPONENTS"]
        direction TB
        CLI["Benchmark CLI"]
        LOG["Structured Logging"]
        EXCEPTION["Exception Handling"]
        REPORT["SQL Reporting Queries"]
    end

    AUTH <-->|HTTP / JSON| API
    VALIDATION --> JDBC

    JDBC <--> CUSTOMER
    JDBC <--> ACCOUNT
    JDBC <--> TRANSACTION
    JDBC <--> AUDIT
    JDBC <--> FAILURE

    CLI --> EXEC
    PROCESSOR --> LOG
    PROCESSOR --> EXCEPTION
    DATABASE --> REPORT

    classDef frontend fill:#dbeafe,stroke:#2563eb,color:#1e3a8a,stroke-width:2px,font-size:25px
    classDef api fill:#e0e7ff,stroke:#4f46e5,color:#312e81,stroke-width:2px,font-size:25px
    classDef application fill:#dcfce7,stroke:#16a34a,color:#14532d,stroke-width:2px,font-size:25px
    classDef data fill:#fef3c7,stroke:#d97706,color:#78350f,stroke-width:2px,font-size:25px
    classDef database fill:#f3e8ff,stroke:#9333ea,color:#581c87,stroke-width:2px,font-size:25px
    classDef support fill:#fee2e2,stroke:#dc2626,color:#7f1d1d,stroke-width:2px,font-size:25px

    class UI,AUTH frontend
    class API,MODEL api
    class EXEC,PROCESSOR,VALIDATION application
    class CONFIG,JDBC data
    class CUSTOMER,ACCOUNT,TRANSACTION,AUDIT,FAILURE database
    class CLI,LOG,EXCEPTION,REPORT support
```
