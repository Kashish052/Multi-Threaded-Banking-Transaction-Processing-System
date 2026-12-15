
import { useEffect, useState } from "react";
import { Navigate, Route, Routes, useMatch } from "react-router-dom";

import { useAuth } from "./context/AuthContext";
import ProtectedRoute from "./components/ProtectedRoute";

import Login from "./pages/Login";
import CustomerDashboard from "./pages/CustomerDashboard";
import TransactionHistory from "./pages/TransactionHistory";
import Reports from "./pages/Reports";
import Analytics from "./pages/Analytics";
import SystemMonitoring from "./pages/SystemMonitoring";
import Settings from "./pages/Settings";
import VerifyEmail from "./pages/VerifyEmail";
import CustomerTransactionReport from "./pages/CustomerTransactionReport";

import {
  getDashboardStats,
  accountAPI,
  transactionAPI,
  adminAPI,
} from "./services/api";

// =====================================================
// HOME REDIRECT
// =====================================================

function HomeRedirect() {
  const { isAuthenticated, user } = useAuth();

  if (!isAuthenticated) return <Navigate to="/login" replace />;

  if (user?.role === "ADMIN") {
    return <Navigate to="/admin/dashboard" replace />;
  }

  if (user?.role === "CUSTOMER") {
    return <Navigate to="/customer/dashboard" replace />;
  }

  return <Navigate to="/login" replace />;
}

// =====================================================
// SIDEBAR MENU
// =====================================================

const menuItems = [
  { name: "Dashboard", icon: "◫" },
  { name: "Accounts", icon: "▣" },
  { name: "Customers / Create Account", icon: "＋" },
  { name: "Transactions", icon: "↗" },
  { name: "Transaction History", icon: "◷" },
  { name: "Reports", icon: "▤" },
  { name: "Analytics", icon: "▥" },
  { name: "System Monitoring", icon: "◉" },
  { name: "Settings", icon: "⚙" },
];

// =====================================================
// ADMIN LAYOUT
// =====================================================

function AdminLayout() {
  const [activePage, setActivePage] = useState("Dashboard");

  const [stats, setStats] = useState(null);
  const [rows, setRows] = useState([]);

  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");

  const customerReportMatch = useMatch(
    "/admin/customers/:customerId/report"
  );

  const [search, setSearch] = useState("");
  const [sidebarOpen, setSidebarOpen] = useState(false);

  const [customerForm, setCustomerForm] = useState({
    fullName: "",
    email: "",
    accountType: "SAVINGS",
  });

  const [creatingCustomer, setCreatingCustomer] = useState(false);
  const [customerError, setCustomerError] = useState("");
  const [customerSuccess, setCustomerSuccess] = useState("");
  const [createdCustomer, setCreatedCustomer] = useState(null);

  // Account blocking state
  const [blockingAccount, setBlockingAccount] = useState(null);
  const [blockMessage, setBlockMessage] = useState("");

  const { logout, user } = useAuth();

  // =====================================================
  // LOAD PAGE DATA
  // =====================================================

  useEffect(() => {
    let cancelled = false;

    async function loadPage() {
      if (
        customerReportMatch ||
        activePage === "Transaction History" ||
        activePage === "Reports" ||
        activePage === "Analytics" ||
        activePage === "System Monitoring" ||
        activePage === "Settings" ||
        activePage === "Customers / Create Account"
      ) {
        setRows([]);
        setLoading(false);
        setError("");
        return;
      }

      setLoading(true);
      setError("");
      setRows([]);

      try {
        if (activePage === "Dashboard") {
          const [statsResponse, transactionResponse] =
            await Promise.all([
              getDashboardStats(),
              transactionAPI.getAll({
                page: 0,
                size: 20,
              }),
            ]);

          if (!cancelled) {
            const transactionData = transactionResponse.data;

            setStats(statsResponse.data);

            setRows(
              Array.isArray(transactionData)
                ? transactionData
                : Array.isArray(transactionData?.transactions)
                  ? transactionData.transactions
                  : Array.isArray(transactionData?.content)
                    ? transactionData.content
                    : []
            );
          }
        } else if (activePage === "Accounts") {
          const response = await accountAPI.getAll();

          if (!cancelled) {
            const data = response.data;

            setRows(
              Array.isArray(data)
                ? data
                : Array.isArray(data?.content)
                  ? data.content
                  : []
            );
          }
        } else if (activePage === "Transactions") {
          const response = await transactionAPI.getAll({
            page: 0,
            size: 20,
          });

          if (!cancelled) {
            const data = response.data;

            setRows(
              Array.isArray(data)
                ? data
                : Array.isArray(data?.transactions)
                  ? data.transactions
                  : Array.isArray(data?.content)
                    ? data.content
                    : []
            );
          }
        }
      } catch (err) {
        console.error("Page loading error:", err);

        if (!cancelled) {
          setError(
            err.response?.data?.message ||
            "Unable to load this section. Please try again."
          );
        }
      } finally {
        if (!cancelled) {
          setLoading(false);
        }
      }
    }

    loadPage();

    return () => {
      cancelled = true;
    };
  }, [activePage, customerReportMatch]);

  // =====================================================
  // FORMATTERS
  // =====================================================

  const formatAmount = (value) =>
    `₹${Number(value ?? 0).toLocaleString("en-IN", {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    })}`;

  const formatDate = (value) => {
    if (!value) return "—";

    const date = new Date(value);

    if (Number.isNaN(date.getTime())) {
      return String(value);
    }

    return date.toLocaleString("en-IN", {
      day: "2-digit",
      month: "short",
      year: "numeric",
    });
  };

  // =====================================================
  // SEARCH
  // =====================================================

  const filteredRows = rows.filter((row) =>
    Object.values(row).some((value) =>
      String(value ?? "")
        .toLowerCase()
        .includes(search.toLowerCase())
    )
  );

  // =====================================================
  // BLOCK ACCOUNT
  // =====================================================

  const handleBlockAccount = async (account) => {
    const accountNo = account.accountId;

    if (!accountNo) {
      setError("Account number is unavailable.");
      return;
    }

    if (String(account.status).toUpperCase() !== "ACTIVE") {
      return;
    }

    const confirmed = window.confirm(
      `Are you sure you want to block account ${accountNo}?\n\nThe customer will no longer be able to perform transactions using this account.`
    );

    if (!confirmed) return;

    setBlockingAccount(accountNo);
    setBlockMessage("");
    setError("");

    try {
      await accountAPI.block(accountNo);

      setRows((currentRows) =>
        currentRows.map((row) =>
          row.accountId === accountNo
            ? { ...row, status: "FROZEN" }
            : row
        )
      );

      setBlockMessage(
        `Account ${accountNo} has been blocked successfully.`
      );
    } catch (err) {
      console.error("Account blocking error:", err);

      setError(
        err.response?.data?.message ||
        err.response?.data?.detail ||
        "Unable to block this account. Please try again."
      );
    } finally {
      setBlockingAccount(null);
    }
  };

  // =====================================================
  // DASHBOARD STATISTICS
  // =====================================================

  const statCards = [
    {
      label: "Total Customers",
      value: stats?.totalCustomers,
      icon: "♙",
      color: "mint",
      note: "Registered customers",
    },
    {
      label: "Total Accounts",
      value: stats?.totalAccounts,
      icon: "▣",
      color: "blue",
      note: "Bank accounts",
    },
    {
      label: "Total Transactions",
      value: stats?.totalTransactions,
      icon: "↗",
      color: "purple",
      note: "Processed transactions",
    },
    {
      label: "Total Balance",
      value: formatAmount(stats?.totalBalance),
      icon: "₹",
      color: "gold",
      note: "Combined account balance",
    },
  ];

  // =====================================================
  // DASHBOARD
  // =====================================================

  const renderDashboard = () => {
    const successful = Number(
      stats?.successfulTransactions ?? 0
    );

    const failed = Number(
      stats?.failedTransactions ?? 0
    );

    const total = successful + failed;

    const successRate =
      total > 0
        ? ((successful / total) * 100).toFixed(1)
        : "0.0";

    return (
      <div className="dashboard-content">

        <div className="welcome-section">
          <div>
            <span className="eyebrow">OVERVIEW</span>

            <h1>
              Good to see you, {user?.fullName || "Administrator"}
            </h1>

            <p>
              Here is what's happening with your banking operations today.
            </p>
          </div>

          <div className="date-chip">
            <span>◷</span>

            {new Date().toLocaleDateString("en-IN", {
              weekday: "short",
              day: "2-digit",
              month: "long",
              year: "numeric",
            })}
          </div>
        </div>

        <div className="stats-grid">
          {statCards.map((card) => (
            <div className="stat-card" key={card.label}>
              <div className="stat-card-top">
                <span className="stat-label">
                  {card.label}
                </span>

                <span className={`stat-icon ${card.color}`}>
                  {card.icon}
                </span>
              </div>

              <div className="stat-value">
                {card.value ?? (loading ? "..." : "—")}
              </div>

              <p className="stat-note">{card.note}</p>
            </div>
          ))}
        </div>

        <div className="dashboard-grid">

          <section className="panel transaction-panel">
            <div className="panel-heading">
              <div>
                <h2>Recent Transactions</h2>
                <p>Latest banking activity</p>
              </div>

              <button
                className="text-action"
                onClick={() =>
                  setActivePage("Transaction History")
                }
              >
                View all →
              </button>
            </div>

            <div className="table-scroll">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Transaction ID</th>
                    <th>Type</th>
                    <th>Amount</th>
                    <th>Status</th>
                    <th>Date</th>
                  </tr>
                </thead>

                <tbody>
                  {rows.slice(0, 6).map((row, index) => (
                    <tr key={row.transactionId || index}>
                      <td className="strong-cell">
                        {row.transactionId || "—"}
                      </td>

                      <td>
                        {row.transactionType || "—"}
                      </td>

                      <td className="amount-cell">
                        {formatAmount(row.amount)}
                      </td>

                      <td>
                        <span
                          className={`status-pill ${
                            String(row.status).toUpperCase() === "SUCCESS"
                              ? "success"
                              : "failed"
                          }`}
                        >
                          {row.status || "UNKNOWN"}
                        </span>
                      </td>

                      <td>
                        {formatDate(row.createdAt)}
                      </td>
                    </tr>
                  ))}

                  {rows.length === 0 && (
                    <tr>
                      <td colSpan="5" className="empty-cell">
                        {loading
                          ? "Loading transactions..."
                          : "No recent transactions found."}
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          </section>

          <section className="panel performance-panel">
            <div className="panel-heading">
              <div>
                <h2>Transaction Performance</h2>
                <p>Success and failure overview</p>
              </div>

              <span className="panel-icon">↗</span>
            </div>

            <div className="performance-value">
              {successRate}%
            </div>

            <p className="performance-caption">
              Successful transactions
            </p>

            <div className="progress-track">
              <div
                className="progress-fill"
                style={{ width: `${successRate}%` }}
              />
            </div>

            <div className="performance-legend">
              <div>
                <span className="legend-dot green-dot" />
                <span>Successful</span>
                <strong>
                  {successful.toLocaleString("en-IN")}
                </strong>
              </div>

              <div>
                <span className="legend-dot red-dot" />
                <span>Failed</span>
                <strong>
                  {failed.toLocaleString("en-IN")}
                </strong>
              </div>
            </div>

            <div className="performance-footer">
              <span>Overall transaction status</span>
              <strong>{total.toLocaleString("en-IN")}</strong>
            </div>
          </section>

        </div>

        <section className="quick-actions">
          <div>
            <h2>Quick Access</h2>
            <p>
              Navigate to important banking operations.
            </p>
          </div>

          <div className="quick-action-buttons">
            <button onClick={() => setActivePage("Accounts")}>
              <span>▣</span> Manage Accounts
            </button>

            <button onClick={() => setActivePage("Transactions")}>
              <span>↗</span> Transactions
            </button>

            <button onClick={() => setActivePage("Reports")}>
              <span>▤</span> View Reports
            </button>

            <button onClick={() => setActivePage("Analytics")}>
              <span>▥</span> View Analytics
            </button>
          </div>
        </section>

      </div>
    );
  };

  // =====================================================
  // ACCOUNTS / TRANSACTIONS TABLE
  // =====================================================

  const renderTable = () => {
    const isAccounts = activePage === "Accounts";

    const columns = isAccounts
      ? [
          ["Account ID", "accountId"],
          ["Customer", "customer"],
          ["Account Type", "type"],
          ["Balance", "balance"],
          ["Status", "status"],
        ]
      : [
          ["Transaction ID", "transactionId"],
          ["Source Account", "sourceAccount"],
          ["Destination Account", "destinationAccount"],
          ["Type", "transactionType"],
          ["Amount", "amount"],
          ["Status", "status"],
          ["Date", "createdAt"],
        ];

    return (
      <section className="panel records-panel">

        <div className="panel-heading records-heading">
          <div>
            <h2>{activePage}</h2>

            <p>
              {isAccounts
                ? "Manage and review bank accounts."
                : "Review and monitor banking transactions."}
            </p>
          </div>

          {isAccounts ? (
            <button
              type="button"
              className="primary-button"
              onClick={() => {
                setActivePage("Customers / Create Account");
                setSearch("");
                setBlockMessage("");
                setError("");
              }}
            >
              + Create Account
            </button>
          ) : (
            <span className="record-count">
              {filteredRows.length} records
            </span>
          )}
        </div>

        {isAccounts && (
          <div className="account-toolbar">
            <span className="record-count">
              {filteredRows.length} accounts
            </span>
          </div>
        )}

        {blockMessage && (
          <div className="success-message" role="status">
            {blockMessage}
          </div>
        )}

        {loading && (
          <p className="loading-message">
            Loading records...
          </p>
        )}

        {error && (
          <div className="error-message" role="alert">
            {error}
          </div>
        )}

        {!loading && (
          <div className="table-scroll">
            <table className="data-table">

              <thead>
                <tr>
                  {columns.map(([label]) => (
                    <th key={label}>{label}</th>
                  ))}

                  {isAccounts && <th>Actions</th>}
                </tr>
              </thead>

              <tbody>
                {filteredRows.map((row, index) => (
                  <tr
                    key={
                      row.transactionId ||
                      row.accountId ||
                      index
                    }
                  >
                    {columns.map(([label, key]) => (
                      <td key={key}>
                        {key === "balance" || key === "amount"
                          ? formatAmount(row[key])
                          : key === "createdAt"
                            ? formatDate(row[key])
                            : row[key] == null
                              ? "—"
                              : key === "status"
                                ? (
                                  <span
                                    className={`status-pill ${
                                      ["SUCCESS", "ACTIVE"].includes(
                                        String(row[key]).toUpperCase()
                                      )
                                        ? "success"
                                        : "failed"
                                    }`}
                                  >
                                    {String(row[key])}
                                  </span>
                                )
                                : String(row[key])}
                      </td>
                    ))}

                    {isAccounts && (
                      <td>
                        {String(row.status).toUpperCase() === "ACTIVE" ? (
                          <button
                            type="button"
                            className="block-account-button"
                            onClick={() => handleBlockAccount(row)}
                            disabled={blockingAccount !== null}
                          >
                            {blockingAccount === row.accountId
                              ? "Blocking..."
                              : "Block Account"}
                          </button>
                        ) : (
                          <span className="account-action-disabled">
                            {String(row.status).toUpperCase() === "FROZEN"
                              ? "Blocked"
                              : "Unavailable"}
                          </span>
                        )}
                      </td>
                    )}
                  </tr>
                ))}

                {filteredRows.length === 0 && (
                  <tr>
                    <td
                      colSpan={columns.length + (isAccounts ? 1 : 0)}
                      className="empty-cell"
                    >
                      No records found.
                    </td>
                  </tr>
                )}
              </tbody>

            </table>
          </div>
        )}

      </section>
    );
  };

  // =====================================================
  // CUSTOMER CREATION
  // =====================================================

  const handleCustomerInput = (event) => {
    const { name, value } = event.target;

    setCustomerForm((current) => ({
      ...current,
      [name]: value,
    }));
  };

  const handleCreateCustomer = async (event) => {
    event.preventDefault();

    setCreatingCustomer(true);
    setCustomerError("");
    setCustomerSuccess("");
    setCreatedCustomer(null);

    try {
      const response = await adminAPI.createCustomer(customerForm);
      const result = response.data;

      setCreatedCustomer(result);

      setCustomerSuccess(
        "Customer and bank account created successfully. Share the temporary credentials securely."
      );

      setCustomerForm({
        fullName: "",
        email: "",
        accountType: "SAVINGS",
      });
    } catch (err) {
      setCustomerError(
        err.response?.data?.message ||
        err.response?.data?.detail ||
        "Unable to create customer. Please verify the details and try again."
      );
    } finally {
      setCreatingCustomer(false);
    }
  };

  // =====================================================
  // CREATE CUSTOMER PAGE
  // =====================================================

  const renderCreateCustomer = () => (
    <div className="dashboard-content">

      <section className="panel records-panel">

        <div className="panel-heading records-heading">
          <div>
            <h2>Create Customer & Bank Account</h2>

            <p>
              Create a customer profile, open a bank account, and generate
              temporary login credentials.
            </p>
          </div>
        </div>

        <form
          onSubmit={handleCreateCustomer}
          style={{
            display: "grid",
            gridTemplateColumns: "repeat(auto-fit, minmax(220px, 1fr))",
            gap: "18px",
            padding: "8px 0 18px",
          }}
        >
          <label className="form-field">
            <span>Customer full name</span>

            <input
              type="text"
              name="fullName"
              value={customerForm.fullName}
              onChange={handleCustomerInput}
              placeholder="Enter customer name"
              maxLength={120}
              required
            />
          </label>

          <label className="form-field">
            <span>Email address</span>

            <input
              type="email"
              name="email"
              value={customerForm.email}
              onChange={handleCustomerInput}
              placeholder="customer@example.com"
              maxLength={160}
              required
            />
          </label>

          <label className="form-field">
            <span>Account type</span>

            <select
              name="accountType"
              value={customerForm.accountType}
              onChange={handleCustomerInput}
              required
            >
              <option value="SAVINGS">Savings</option>
              <option value="CURRENT">Current</option>
            </select>
          </label>

          <div style={{ display: "flex", alignItems: "end" }}>
            <button
              type="submit"
              className="primary-button"
              disabled={creatingCustomer}
            >
              {creatingCustomer
                ? "Creating..."
                : "Create Customer"}
            </button>
          </div>
        </form>

        {customerError && (
          <div className="error-message" role="alert">
            {customerError}
          </div>
        )}

        {customerSuccess && (
          <div className="success-message" role="status">
            {customerSuccess}
          </div>
        )}

      </section>

      {createdCustomer && (
        <section
          className="panel records-panel"
          style={{ marginTop: "20px" }}
        >
          <div className="panel-heading records-heading">
            <div>
              <h2>Customer Created</h2>

              <p>
                Save or securely share these credentials now.
              </p>
            </div>

            <span className="status-pill success">
              Created
            </span>
          </div>

          <div
            style={{
              display: "grid",
              gridTemplateColumns: "repeat(auto-fit, minmax(220px, 1fr))",
              gap: "16px",
            }}
          >
            {[
              ["Customer ID", createdCustomer.customerId],
              ["User ID", createdCustomer.userId],
              ["Full Name", createdCustomer.fullName],
              ["Email", createdCustomer.email],
              ["Account Number", createdCustomer.accountNo],
              ["Account Type", createdCustomer.accountType],
            ].map(([label, value]) => (
              <div
                key={label}
                style={{
                  padding: "14px",
                  border: "1px solid #e5e7eb",
                  borderRadius: "10px",
                  minWidth: 0,
                }}
              >
                <div
                  style={{
                    color: "#6b7280",
                    fontSize: "12px",
                    marginBottom: "7px",
                  }}
                >
                  {label}
                </div>

                <strong style={{ overflowWrap: "anywhere" }}>
                  {value ?? "—"}
                </strong>

                {value != null && (
                  <button
                    type="button"
                    className="text-action"
                    style={{
                      display: "block",
                      marginTop: "8px",
                    }}
                    onClick={() => {
                      if (navigator.clipboard?.writeText) {
                        navigator.clipboard.writeText(String(value));
                      }
                    }}
                  >
                    Copy
                  </button>
                )}
              </div>
            ))}
          </div>

          <p
            style={{
              color: "#92400e",
              marginTop: "16px",
              fontSize: "13px",
            }}
          >
            Security reminder: share credentials only through a secure
            channel. Never display or construct a temporary password
            from customer details.
          </p>
        </section>
      )}

    </div>
  );

  // =====================================================
  // PAGE RENDERING
  // =====================================================

  const renderPage = () => {
    if (activePage === "Dashboard") {
      return renderDashboard();
    }

    if (activePage === "Customers / Create Account") {
      return renderCreateCustomer();
    }

    if (activePage === "Accounts") {
      return renderTable();
    }

    if (activePage === "Transactions") {
      return renderTable();
    }

    if (activePage === "Transaction History") {
      return <TransactionHistory />;
    }

    if (activePage === "Reports") {
      return <Reports />;
    }

    if (activePage === "Analytics") {
      return <Analytics />;
    }

    if (activePage === "System Monitoring") {
      return <SystemMonitoring />;
    }

    if (activePage === "Settings") {
      return <Settings />;
    }

    return null;
  };

  // =====================================================
  // ADMIN UI
  // =====================================================

  return (
    <div className="bankflow-app">

      {sidebarOpen && (
        <button
          className="sidebar-backdrop"
          aria-label="Close navigation"
          onClick={() => setSidebarOpen(false)}
        />
      )}

      <aside
        className={`sidebar ${
          sidebarOpen ? "sidebar-open" : ""
        }`}
      >

        <div className="brand">
          <div className="brand-mark">B</div>

          <div>
            <h2>BankFlow</h2>
            <span>ADMINISTRATION</span>
          </div>
        </div>

        <div className="sidebar-label">
          WORKSPACE
        </div>

        <nav className="sidebar-nav">
          {menuItems.map((item) => (
            <button
              key={item.name}
              onClick={() => {
                setActivePage(item.name);
                setSearch("");
                setSidebarOpen(false);
                setBlockMessage("");
                setError("");
              }}
              className={`nav-item ${
                activePage === item.name ? "nav-active" : ""
              }`}
            >
              <span className="nav-icon">
                {item.icon}
              </span>

              <span>{item.name}</span>

              {activePage === item.name && (
                <span className="nav-indicator" />
              )}
            </button>
          ))}
        </nav>

        <div className="sidebar-bottom">

          <div className="sidebar-promo">
            <div className="promo-icon">✦</div>

            <h3>Banking made simpler.</h3>

            <p>
              Manage your banking operations from one place.
            </p>
          </div>

          <div className="sidebar-profile">
            <div className="profile-avatar">
              {(user?.fullName || "A")
                .charAt(0)
                .toUpperCase()}
            </div>

            <div className="profile-info">
              <strong>
                {user?.fullName || "Administrator"}
              </strong>

              <span>Administrator</span>
            </div>

            <button
              className="logout-icon"
              onClick={logout}
              title="Sign out"
              aria-label="Sign out"
            >
              ↪
            </button>
          </div>

        </div>
      </aside>

      {/* MAIN CONTENT */}

      <main className="main-area">

        <header className="topbar">

          <div className="topbar-left">
            <button
              className="mobile-menu"
              onClick={() => setSidebarOpen(true)}
              aria-label="Open navigation"
            >
              ☰
            </button>

            <div>
              <span className="topbar-breadcrumb">
                BankFlow / Admin
              </span>

              <h1>
                {customerReportMatch
                  ? "Customer Transaction Report"
                  : activePage}
              </h1>
            </div>
          </div>

          <div className="topbar-right">

            {!customerReportMatch &&
              activePage !== "Customers / Create Account" &&
              activePage !== "Reports" &&
              activePage !== "Analytics" &&
              activePage !== "Transaction History" && (
                <label className="search-box">
                  <span>⌕</span>

                  <input
                    type="search"
                    placeholder="Search records..."
                    value={search}
                    onChange={(event) =>
                      setSearch(event.target.value)
                    }
                    aria-label="Search records"
                  />
                </label>
              )}

            <div className="topbar-divider" />

            <div className="topbar-user">
              <div className="profile-avatar top-avatar">
                {(user?.fullName || "A")
                  .charAt(0)
                  .toUpperCase()}
              </div>

              <div className="top-user-info">
                <strong>
                  {user?.fullName || "Administrator"}
                </strong>

                <span>Admin</span>
              </div>
            </div>

          </div>
        </header>

        <div className="page-content">

          {!customerReportMatch &&
            activePage !== "Dashboard" &&
            activePage !== "Customers / Create Account" &&
            activePage !== "Reports" &&
            activePage !== "Analytics" &&
            activePage !== "Transaction History" &&
            activePage !== "System Monitoring" &&
            activePage !== "Settings" && (
              <div className="page-intro">
                <div>
                  <span className="eyebrow">
                    BANKFLOW MANAGEMENT
                  </span>

                  <h2>{activePage}</h2>
                </div>
              </div>
            )}

          {customerReportMatch ? (
            <CustomerTransactionReport
              customerId={customerReportMatch.params.customerId}
            />
          ) : (
            renderPage()
          )}

        </div>

        <footer className="app-footer">
          <span>
            © {new Date().getFullYear()} BankFlow
          </span>

          <span>
            Secure Banking Management Platform
          </span>
        </footer>

      </main>
    </div>
  );
}

// =====================================================
// APP ROUTES
// =====================================================

export default function App() {
  return (
    <Routes>

      <Route
        path="/"
        element={<Navigate to="/verify-email" replace />}
      />

      <Route
        path="/login"
        element={<Login />}
      />

      <Route
        path="/verify-email"
        element={<VerifyEmail />}
      />

      <Route
        element={<ProtectedRoute allowedRoles={["ADMIN"]} />}
      >
        <Route
          path="/admin/*"
          element={<AdminLayout />}
        />
      </Route>

      <Route
        element={<ProtectedRoute allowedRoles={["CUSTOMER"]} />}
      >
        <Route
          path="/customer/dashboard"
          element={<CustomerDashboard />}
        />
      </Route>

      <Route
        path="*"
        element={<HomeRedirect />}
      />

    </Routes>
  );
}
