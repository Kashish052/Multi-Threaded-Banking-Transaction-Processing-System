# BankFlow – Multi-Threaded Banking Transaction Processing System

A full-stack banking application built with **Java, Spring Boot, React, and MySQL**, designed to process concurrent banking transactions while maintaining data consistency, transaction integrity, and secure access.

BankFlow provides separate Admin and Customer experiences, account management, deposits, withdrawals, fund transfers, transaction history, and performance monitoring. Its backend uses multithreading, database connection pooling, and transaction-level locking to handle concurrent financial operations safely.

---

## Table of Contents

- [Overview](#overview)
- [Key Features](#key-features)
- [Technology Stack](#technology-stack)
- [System Architecture](#system-architecture)
- [Transaction Processing and Concurrency](#transaction-processing-and-concurrency)
- [Authentication and Authorization](#authentication-and-authorization)
- [Database Design](#database-design)
- [Application Modules](#application-modules)
- [API Reference](#api-reference)
- [Performance Benchmark](#performance-benchmark)
- [Testing](#testing)
- [Installation and Setup](#installation-and-setup)
- [Configuration](#configuration)
- [Running the Application](#running-the-application)
- [Project Structure](#project-structure)
- [Security Considerations](#security-considerations)
- [Future Enhancements](#future-enhancements)

---

## Overview

Traditional banking systems must handle multiple financial operations simultaneously without allowing incorrect balances, duplicate transactions, or inconsistent account records.

BankFlow addresses these challenges through a multithreaded transaction-processing architecture.

The application combines:

- A Spring Boot REST API for banking operations.
- A React-based interface for administrators and customers.
- MySQL for persistent financial records.
- HikariCP for database connection pooling.
- Java concurrency utilities for parallel transaction execution.
- Database locking and transaction management for consistency.
- JWT-based authentication and role-based authorization.

The system is designed to demonstrate how concurrent banking transactions can be processed while protecting account balances and maintaining reliable transaction records.

## Key Features

### 1. Banking Operations

- Create and manage customer accounts.
- Support Savings and Current account types.
- Deposit money into accounts.
- Withdraw money from accounts.
- Transfer funds between accounts.
- Maintain transaction records.
- Validate account details and transaction amounts.
- Prevent transactions that exceed available balances.

### 2. Admin Dashboard

- View banking system statistics.
- Manage customer records.
- Create customer accounts.
- Create customer login credentials.
- Monitor accounts and transactions.
- Access transaction history.
- View reports and system monitoring information.

### 3. Customer Dashboard

- Secure customer login.
- View account information.
- Check available balances.
- Perform deposits and withdrawals.
- Initiate fund transfers.
- View personal transaction history.
- Access profile information.

### 4. Transaction Management

- Unique transaction identifiers.
- Transaction status tracking.
- Duplicate transaction prevention.
- Successful and failed transaction records.
- Audit records for transaction processing.
- Validation and exception handling.

### 5. Concurrent Transaction Processing

- Multithreaded execution.
- Configurable worker threads.
- Bounded thread-pool execution.
- Database connection pooling.
- Account-level locking.
- Safe handling of simultaneous financial operations.

---

## Technology Stack

| Layer              | Technologies                         |
| ------------------ | ------------------------------------ |
| Frontend           | React, JavaScript, Vite              |
| UI                 | Tailwind CSS, Lucide React           |
| Charts             | Recharts                             |
| Backend            | Java 17, Spring Boot                 |
| API                | Spring REST APIs                     |
| Security           | Spring Security, JWT, BCrypt         |
| Database           | MySQL 8                              |
| Connection Pooling | HikariCP                             |
| Concurrency        | Java ExecutorService, multithreading |
| Build Tool         | Maven                                |
| Testing            | JUnit, H2                            |
| API Communication  | Axios                                |
| Version Control    | Git and GitHub                       |

---

## System Architecture

BankFlow follows a layered full-stack architecture.

```text
                    BANKFLOW SYSTEM
                           |
              +------------+------------+
              |                         |
        REACT FRONTEND              REST API
              |                         |
       +------+-------+          +------+-------+
       |              |          |              |
   Admin UI       Customer UI  Controllers   Security
                                      |       JWT Filter
                                      |
                                Service Layer
                                      |
                          Transaction Processing
                                      |
                     +----------------+----------------+
                     |                |                |
                 Validation       Locking       Thread Pool
                     |                |                |
                     +----------------+----------------+
                                      |
                              Database Layer
                                      |
                                   HikariCP
                                      |
                                MySQL Database
```

### Backend Architecture

The backend is organized into distinct responsibilities:

- **Controller Layer:** Handles incoming HTTP requests and returns API responses.
- **Service Layer:** Implements banking operations and business rules.
- **Transaction Processing Layer:** Coordinates transaction execution and concurrency.
- **Repository/Database Layer:** Handles database interactions.
- **Security Layer:** Validates JWT tokens and controls access.
- **Exception Layer:** Provides centralized exception handling.

### Frontend Architecture

The React application provides separate experiences for:

- Administrators.
- Customers.

The frontend communicates with the backend through REST APIs using Axios. Authentication tokens are attached to protected API requests.

---

## Transaction Processing and Concurrency

One of the core objectives of BankFlow is to process multiple financial transactions concurrently without compromising account balances.

### Transaction Processing Workflow

```text
        Incoming Transaction
                 |
                 v
        Validate Transaction
                 |
                 v
      Check Unique Transaction ID
                 |
                 v
       Identify Affected Accounts
                 |
                 v
        Acquire Account Locks
                 |
                 v
       Read Current Account Data
                 |
                 v
       Validate Available Balance
                 |
                 v
        Execute Database Updates
                 |
                 v
       Record Transaction Audit
                 |
                 v
        Commit or Rollback
                 |
                 v
       Release Account Locks
                 |
                 v
         Return Transaction Result
```

### Account-Level Locking

Simultaneous transactions involving the same account can cause race conditions if multiple threads read and update the balance at the same time.

BankFlow addresses this using account-level synchronization and database locking.

The transaction processor:

1. Identifies the source and destination accounts.
2. Acquires account locks in a consistent, sorted order.
3. Uses database row locking with `SELECT ... FOR UPDATE`.
4. Validates the latest account balance.
5. Executes the required balance updates.
6. Commits successful transactions or rolls back failed operations.

Consistent lock ordering helps reduce deadlock risk when two accounts are involved in a transfer.

### Transaction Integrity

The system uses:

- Database transactions.
- Row-level locking.
- Unique transaction identifiers.
- Balance validation.
- Duplicate transaction detection.
- Transaction audit records.
- Failed transaction records.
- Centralized exception handling.

The objective is to prevent invalid balance updates and preserve financial data consistency during concurrent execution.

### Multithreaded Execution

The transaction execution layer uses a configurable worker pool to process multiple transactions in parallel.

HikariCP manages database connections so that transaction workers can efficiently access MySQL without creating a new connection for every operation.

---

## Authentication and Authorization

BankFlow implements authentication using Spring Security and JSON Web Tokens.

### Security Components

- JWT-based authentication.
- BCrypt password hashing.
- Protected REST endpoints.
- Role-based access for Admin and Customer users.
- Authentication token validation.
- Active-user checks.
- Authenticated API requests.

### Authentication Workflow

```text
       User Login
            |
            v
     Validate Credentials
            |
            v
      Verify Password
            |
            v
       Generate JWT
            |
            v
     Return Auth Response
            |
            v
     Store Token in Client
            |
            v
   Send Token with API Requests
            |
            v
      Validate JWT Filter
            |
            v
       Authorize Request
```

### User Roles

| Role     | Access                                                                                    |
| -------- | ----------------------------------------------------------------------------------------- |
| ADMIN    | Administrative dashboard, customer management, account management, reports and monitoring |
| CUSTOMER | Personal dashboard, account information and permitted banking transactions                |

Customer account creation is controlled through the administrative workflow rather than unrestricted customer self-service.

---

## Database Design

MySQL is used to store customer information, account details, authentication records, and transaction data.

The application uses HikariCP for connection pooling.

### Main Data Areas

| Data Area           | Purpose                                  |
| ------------------- | ---------------------------------------- |
| Customers           | Customer information                     |
| Accounts            | Account details and balances             |
| Transactions        | Banking transaction records              |
| Auth Users          | Login credentials, roles and user status |
| Transaction Audit   | Transaction audit information            |
| Failed Transactions | Failed transaction records               |

### Important Database Concepts

- Primary and foreign key relationships.
- Unique transaction identifiers.
- Account balance consistency.
- Transactional database updates.
- Row-level locking.
- Connection pooling.
- Indexing for transaction queries.

**Note:** The exact table definitions and relationships should be taken from the SQL schema shipped with the project.

---

## Application Modules

### Backend Modules

| Module                 | Responsibility                              |
| ---------------------- | ------------------------------------------- |
| Authentication         | Login, JWT generation and user verification |
| Account Management     | Account creation and account retrieval      |
| Customer Management    | Customer administration                     |
| Transaction Processing | Deposits, withdrawals and transfers         |
| Transaction Executor   | Concurrent task execution                   |
| Dashboard              | Banking statistics                          |
| Transaction History    | Transaction retrieval                       |
| Exception Handling     | Centralized API error responses             |
| Database               | Connection management and SQL operations    |

### Frontend Modules

| Module                | Responsibility              |
| --------------------- | --------------------------- |
| Admin Dashboard       | Overall banking statistics  |
| Accounts              | Account management          |
| Transactions          | Banking operations          |
| Transaction History   | Transaction records         |
| Reports               | Reporting and analysis      |
| System Monitoring     | System-level monitoring     |
| Settings              | Application settings        |
| Customer Dashboard    | Customer account overview   |
| Customer Transactions | Customer banking operations |
| Customer Profile      | Customer information        |

---

## API Reference

Base URL:

```text
http://localhost:8080/api
```

### Authentication APIs

| Method | Endpoint                       | Purpose                                  |
| ------ | ------------------------------ | ---------------------------------------- |
| POST   | `/auth/login`                  | Authenticate a user                      |
| GET    | `/auth/me`                     | Retrieve authenticated user details      |
| POST   | `/admin/create-customer`       | Create a customer and associated account |
| POST   | `/admin/create-customer-login` | Create customer login credentials        |

### Account APIs

| Method | Endpoint    | Purpose           |
| ------ | ----------- | ----------------- |
| GET    | `/accounts` | Retrieve accounts |

### Transaction APIs

| Method | Endpoint        | Purpose                      |
| ------ | --------------- | ---------------------------- |
| POST   | `/transactions` | Submit a banking transaction |
| GET    | `/transactions` | Retrieve transaction records |

### Dashboard APIs

| Method | Endpoint              | Purpose                       |
| ------ | --------------------- | ----------------------------- |
| GET    | `/dashboard/stats`    | Retrieve dashboard statistics |
| GET    | `/dashboard/db-check` | Check database connectivity   |

**Authentication:** Protected endpoints require a valid JWT bearer token.

```http
Authorization: Bearer YOUR_JWT_TOKEN
```

The API list above covers the routes confirmed in the project context. Check the controllers for the complete request parameters, response structures, pagination options, and any additional endpoints.

---

## Performance Benchmark

The system was tested with a large number of concurrent banking transactions.

### Recorded Benchmark Result

| Metric                  |         Result |
| ----------------------- | -------------: |
| Total Transactions      |         50,000 |
| Worker Threads          |             20 |
| Successful Transactions |         50,000 |
| Failed Transactions     |              0 |
| Execution Time          | 19.228 seconds |
| Throughput              |   2,600.33 TPS |

\<details> \<summary>What does TPS mean?\</summary>

TPS stands for Transactions Per Second. It measures how many transactions the system processes in one second.

A higher TPS indicates greater transaction-processing throughput under the tested conditions.

\</details>

### Benchmark Objectives

- Evaluate multithreaded execution.
- Measure transaction throughput.
- Test simultaneous account operations.
- Verify balance consistency.
- Identify concurrency bottlenecks.
- Validate transaction success and failure handling.

**Important:** Benchmark results depend on hardware, database configuration, connection-pool size, worker count, workload distribution, and transaction complexity. The recorded result is specific to the tested environment.

---

## Testing

The backend uses JUnit and H2 for automated testing.

Testing areas include:

- Database connectivity.
- Transaction processing.
- Concurrent transaction execution.
- Transaction validation.
- Exception handling.
- Duplicate transaction handling.
- Account balance consistency.

A recorded test run completed with:

```text
Tests run: 12
Failures: 0
Errors: 0
```

The benchmark and automated tests serve different purposes: automated tests verify behavior, while benchmarks measure performance under load.

---

## Installation and Setup

### Prerequisites

Install the following:

- Java 17 or compatible JDK.
- Maven.
- MySQL 8.0 or later.
- Node.js and npm.
- Git.

### 1. Clone the Repository

```bash
git clone https://github.com/Kashish052/Multi-Threaded-Banking-Transaction-Processing-System.git
```

```bash
cd Multi-Threaded-Banking-Transaction-Processing-System
```

### 2. Create the MySQL Database

Open MySQL Workbench or the MySQL command line.

```sql
CREATE DATABASE bankdb;
```

Create a separate test database if required by the test configuration:

```sql
CREATE DATABASE bankdb_test;
```

Import the project's SQL schema and seed scripts, if included.

### 3. Configure the Backend

Configure your local database connection using the project's Spring Boot and database configuration files.

Example configuration values:

```properties
DB_URL=jdbc:mysql://localhost:3306/bankdb
DB_USERNAME=your_database_username
DB_PASSWORD=your_database_password
```

Use the configuration mechanism supported by the actual application. Do not commit real database credentials to GitHub.

### 4. Start the Backend

From the repository root:

```bash
mvn clean install
```

Run the application:

```bash
mvn spring-boot:run
```

The backend should be available at:

```text
http://localhost:8080
```

### 5. Start the Frontend

Open a second terminal:

```bash
cd frontend
```

Install dependencies:

```bash
npm install
```

Start the development server:

```bash
npm run dev
```

Open the local URL printed by Vite in your terminal.

---

## Configuration

Before running the application, verify the following:

| Configuration     | Description                                  |
| ----------------- | -------------------------------------------- |
| Database URL      | MySQL JDBC connection URL                    |
| Database Username | MySQL application user                       |
| Database Password | Local database password                      |
| Backend Port      | Spring Boot server port                      |
| Frontend API URL  | Backend API base URL                         |
| JWT Configuration | Token signing secret and expiration settings |

Keep private configuration in local environment-specific files.

Never commit:

- Database passwords.
- JWT signing secrets.
- Gmail application passwords.
- API keys.
- Personal access tokens.
- Production credentials.

Use placeholder values in example configuration files.

---

## Running the Application

Once both services are running:

1. Open the React frontend.
2. Sign in using an authorized Admin or Customer account.
3. Administrators can manage customer records and accounts.
4. Customers can view their account information.
5. Submit deposits, withdrawals, and transfers.
6. Review transaction history.
7. Monitor dashboard statistics.

The exact initial login credentials depend on the database seed and account-creation setup. Do not assume default credentials.

---

## Project Structure

The following is a logical overview of the application. Actual filenames and folders may differ slightly.

```text
Multi-Threaded-Banking-Transaction-Processing-System/
│
├── src/
│   └── main/
│       ├── java/
│       │   └── com/kashish/bank/
│       │       ├── controller/
│       │       ├── service/
│       │       ├── model/
│       │       ├── repository/
│       │       ├── config/
│       │       ├── security/
│       │       ├── exception/
│       │       └── BankApiApplication.java
│       │
│       └── resources/
│           └── application.properties
│
├── frontend/
│   ├── src/
│   │   ├── components/
│   │   ├── pages/
│   │   ├── services/
│   │   ├── App.jsx
│   │   └── main.jsx
│   │
│   ├── public/
│   ├── package.json
│   └── vite.config.js
│
├── pom.xml
├── README.md
└── .gitignore
```

---

## Security Considerations

BankFlow is an educational and development project demonstrating banking application architecture. It should not be treated as a production-ready banking platform without additional security reviews and controls.

Recommended production safeguards include:

- Secure secret management.
- HTTPS/TLS enforcement.
- Strong password and account policies.
- Rate limiting and brute-force protection.
- Audit-log protection.
- Input validation and output sanitization.
- Database backup and recovery.
- Monitoring and alerting.
- Idempotency and transaction reconciliation.
- Security testing and penetration testing.

---

## Future Enhancements

Potential areas for further development include:

- Real-time transaction notifications.
- Advanced fraud detection.
- Risk scoring and suspicious transaction analysis.
- Improved reporting and analytics.
- Automated reconciliation.
- Distributed transaction processing.
- Enhanced observability and performance monitoring.
- Deployment using Docker and cloud infrastructure.

---

## Author

**Kashish**

Computer Science Engineering – Artificial Intelligence

Chitkara University

GitHub: [Kashish052](https://github.com/Kashish052)

---

## License

This project is available for educational and portfolio purposes. Add an explicit open-source license if you intend to grant others permission to reuse, modify, or distribute the code.
