
import { useEffect, useMemo, useState } from "react";
import { useAuth } from "../context/AuthContext";
import { accountAPI, transactionAPI } from "../services/api";
import "../styles/CustomerDashboard.css";

const MENU_ITEMS = [
  { name: "Dashboard", icon: "◫" },
  { name: "My Accounts", icon: "▣" },
  { name: "Transactions", icon: "↗" },
  { name: "Transaction History", icon: "◷" },
  { name: "My Profile", icon: "♙" },
];

const PAGE_SIZE = 100;

const extractArray = (data, field) => {
  if (Array.isArray(data)) return data;
  if (Array.isArray(data?.[field])) return data[field];
  return [];
};

export default function CustomerDashboard() {
  const { user, logout } = useAuth();

  const [activePage, setActivePage] = useState("Dashboard");
  const [accounts, setAccounts] = useState([]);
  const [transactions, setTransactions] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [search, setSearch] = useState("");
  const [sidebarOpen, setSidebarOpen] = useState(false);

  const [transactionType, setTransactionType] = useState("DEPOSIT");
  const [sourceAccount, setSourceAccount] = useState("");
  const [destinationAccount, setDestinationAccount] = useState("");
  const [transactionAmount, setTransactionAmount] = useState("");
  const [processing, setProcessing] = useState(false);
  const [transactionMessage, setTransactionMessage] = useState("");
  const [transactionError, setTransactionError] = useState("");

  // LOAD RECENT TRANSACTIONS

  const loadRecentTransactions = async () => {
    const response = await transactionAPI.getAll({
      page: 0,
      size: PAGE_SIZE,
    });

    return extractArray(response.data, "transactions");
  };

  // LOAD CUSTOMER DATA

  const loadCustomerData = async () => {
    const [accountResponse, transactionData] = await Promise.all([
      accountAPI.getAll(),
      loadRecentTransactions(),
    ]);

    setAccounts(
      extractArray(accountResponse.data, "accounts")
    );

    setTransactions(transactionData);
  };

  useEffect(() => {
    let cancelled = false;

    async function loadData() {
      setLoading(true);
      setError("");

      try {
        const [accountResponse, transactionData] = await Promise.all([
          accountAPI.getAll(),
          loadRecentTransactions(),
        ]);

        if (!cancelled) {
          setAccounts(
            extractArray(accountResponse.data, "accounts")
          );
          setTransactions(transactionData);
        }
      } catch (err) {
        if (!cancelled) {
          setError(
            err.response?.data?.message ||
            "Unable to load your banking information."
          );
        }
      } finally {
        if (!cancelled) {
          setLoading(false);
        }
      }
    }

    loadData();

    return () => {
      cancelled = true;
    };
  }, []);

  const firstName =
    user?.fullName?.trim()?.split(/\s+/)[0] || "Customer";

  // FORMATTING

  const formatAmount = (value) =>
    `₹${Number(value ?? 0).toLocaleString("en-IN", {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    })}`;

  const formatDate = (value) => {
    if (!value) return "—";

    const date = new Date(value);

    if (Number.isNaN(date.getTime())) return String(value);

    return date.toLocaleString("en-IN", {
      day: "2-digit",
      month: "short",
      year: "numeric",
      hour: "2-digit",
      minute: "2-digit",
    });
  };

  // ACTIVE CUSTOMER ACCOUNTS

  const activeAccounts = useMemo(
    () =>
      accounts.filter(
        (account) =>
          String(account.status || "").toUpperCase() === "ACTIVE"
      ),
    [accounts]
  );

  const usableAccounts = activeAccounts;

  const inactiveAccounts =
    accounts.length - activeAccounts.length;

  // CUSTOMER TRANSACTION FILTERING

  const customerAccountIds = useMemo(
    () =>
      new Set(
        accounts
          .map((account) =>
            String(account.accountId || account.accountNo || "")
          )
          .filter(Boolean)
      ),
    [accounts]
  );

  const customerTransactions = useMemo(
    () =>
      transactions.filter((transaction) => {
        const source = String(transaction.sourceAccount || "");
        const destination = String(
          transaction.destinationAccount || ""
        );

        return (
          customerAccountIds.has(source) ||
          customerAccountIds.has(destination)
        );
      }),
    [transactions, customerAccountIds]
  );

  // STATISTICS

  const totalBalance = useMemo(
    () =>
      accounts.reduce(
        (total, account) =>
          total + Number(account.balance || 0),
        0
      ),
    [accounts]
  );

  const successfulTransactions = customerTransactions.filter(
    (transaction) =>
      String(transaction.status).toUpperCase() === "SUCCESS"
  );

  const failedTransactions = customerTransactions.filter(
    (transaction) =>
      String(transaction.status).toUpperCase() !== "SUCCESS"
  );

  const filteredAccounts = accounts.filter((account) =>
    [
      account.accountId,
      account.type,
      account.status,
      account.balance,
    ]
      .join(" ")
      .toLowerCase()
      .includes(search.toLowerCase())
  );

  const filteredTransactions = customerTransactions.filter(
    (transaction) =>
      Object.values(transaction).some((value) =>
        String(value ?? "")
          .toLowerCase()
          .includes(search.toLowerCase())
      )
  );

  // NAVIGATION

  const changePage = (page) => {
    setActivePage(page);
    setSearch("");
    setSidebarOpen(false);
    setTransactionMessage("");
    setTransactionError("");
  };

  // TRANSACTION TYPE CHANGE

  const handleTransactionTypeChange = (type) => {
    setTransactionType(type);
    setSourceAccount("");
    setDestinationAccount("");
    setTransactionAmount("");
    setTransactionMessage("");
    setTransactionError("");
  };

  // TRANSACTION PROCESSING

  const handleTransaction = async (event) => {
    event.preventDefault();

    setTransactionMessage("");
    setTransactionError("");

    const amount = Number(transactionAmount);
    const destination = destinationAccount.trim();

    if (
      !Number.isFinite(amount) ||
      amount <= 0 ||
      Math.round(amount * 100) !== amount * 100
    ) {
      setTransactionError(
        "Enter a valid amount with a maximum of two decimal places."
      );
      return;
    }

    // Validate sender account for withdrawals and transfers.

    if (transactionType !== "DEPOSIT") {
      const selectedSource = usableAccounts.find(
        (account) =>
          String(account.accountId || account.accountNo) ===
          String(sourceAccount)
      );

      if (!selectedSource) {
        setTransactionError(
          "Please select one of your active source accounts."
        );
        return;
      }
    }

    // Validate destination.

    if (transactionType !== "WITHDRAWAL") {
      if (!destination) {
        setTransactionError(
          transactionType === "TRANSFER"
            ? "Enter the recipient's account number."
            : "Select your deposit account."
        );
        return;
      }

      // Deposit must be made into the customer's own active account.
      if (transactionType === "DEPOSIT") {
        const selectedDestination = usableAccounts.find(
          (account) =>
            String(account.accountId || account.accountNo) ===
            String(destination)
        );

        if (!selectedDestination) {
          setTransactionError(
            "Select one of your own active deposit accounts."
          );
          return;
        }
      }
    }

    // Prevent self-transfer.

    if (
      transactionType === "TRANSFER" &&
      String(sourceAccount).trim() === destination
    ) {
      setTransactionError(
        "You cannot transfer money to the same account."
      );
      return;
    }

    try {
      setProcessing(true);

      const payload = {
        transactionId: crypto.randomUUID(),
        type: transactionType,
        amount,
        sourceAccount:
          transactionType === "DEPOSIT"
            ? null
            : sourceAccount,
        destinationAccount:
          transactionType === "WITHDRAWAL"
            ? null
            : destination,
      };

      const response = await transactionAPI.create(payload);

      if (
        String(response.data?.status).toUpperCase() !== "SUCCESS"
      ) {
        throw new Error(
          response.data?.message ||
          "Transaction could not be completed."
        );
      }

      await loadCustomerData();

      setTransactionMessage(
        transactionType === "TRANSFER"
          ? `Transfer completed successfully. Transaction ID: ${payload.transactionId}`
          : `${transactionType} completed successfully. Transaction ID: ${payload.transactionId}`
      );

      setTransactionAmount("");
      setSourceAccount("");
      setDestinationAccount("");
    } catch (err) {
      setTransactionError(
        err.response?.data?.message ||
        err.message ||
        "Unable to process transaction."
      );

      try {
        await loadCustomerData();
      } catch {
        // Preserve the original transaction error.
      }
    } finally {
      setProcessing(false);
    }
  };

  // STAT CARD

  const renderStatCard = (
    label,
    value,
    icon,
    description,
    highlight = false
  ) => (
    <div
      className={`customer-stat-card ${
        highlight ? "customer-balance-card" : ""
      }`}
      key={label}
    >
      <div className="customer-stat-top">
        <span>{label}</span>
        <span className="customer-stat-icon">{icon}</span>
      </div>

      <h2>{value}</h2>
      <p>{description}</p>
    </div>
  );

  // ACCOUNT CARDS

  const renderAccountCards = (data) => (
    <div className="customer-account-grid">
      {data.map((account, index) => {
        const isActive =
          String(account.status).toUpperCase() === "ACTIVE";

        return (
          <article
            className="customer-account-card"
            key={account.accountId || index}
          >
            <div className="customer-account-top">
              <div className="customer-account-icon">▣</div>

              <span
                className={`customer-status ${
                  isActive
                    ? "customer-success"
                    : "customer-failed"
                }`}
              >
                {account.status || "UNKNOWN"}
              </span>
            </div>

            <p className="customer-account-label">
              {account.type || "Bank Account"}
            </p>

            <h3>{formatAmount(account.balance)}</h3>

            <div className="customer-account-footer">
              <span>Account ID</span>
              <strong>
                {account.accountId || account.accountNo || "—"}
              </strong>
            </div>

            <div className="customer-account-details">
              <div>
                <span>Account Type</span>
                <strong>{account.type || "—"}</strong>
              </div>

              <div>
                <span>Account Status</span>
                <strong>{account.status || "—"}</strong>
              </div>
            </div>
          </article>
        );
      })}
    </div>
  );

  // TRANSACTION TABLE

  const renderTransactionTable = (data) => (
    <div className="customer-table-scroll">
      <table className="customer-table">
        <thead>
          <tr>
            <th>Transaction ID</th>
            <th>Type</th>
            <th>Source Account</th>
            <th>Destination Account</th>
            <th>Amount</th>
            <th>Status</th>
            <th>Date</th>
          </tr>
        </thead>

        <tbody>
          {data.map((transaction, index) => {
            const isSuccess =
              String(transaction.status).toUpperCase() === "SUCCESS";

            return (
              <tr
                key={transaction.transactionId || index}
              >
                <td className="customer-strong">
                  {transaction.transactionId || "—"}
                </td>

                <td>
                  {transaction.transactionType ||
                    transaction.type ||
                    "—"}
                </td>

                <td>{transaction.sourceAccount || "—"}</td>

                <td>{transaction.destinationAccount || "—"}</td>

                <td className="customer-amount">
                  {formatAmount(transaction.amount)}
                </td>

                <td>
                  <span
                    className={`customer-status ${
                      isSuccess
                        ? "customer-success"
                        : "customer-failed"
                    }`}
                  >
                    {transaction.status || "UNKNOWN"}
                  </span>
                </td>

                <td>{formatDate(transaction.createdAt)}</td>
              </tr>
            );
          })}

          {data.length === 0 && (
            <tr>
              <td colSpan="7" className="customer-empty">
                No transactions found for your accounts.
              </td>
            </tr>
          )}
        </tbody>
      </table>
    </div>
  );

  // WELCOME HEADER

  const renderWelcome = () => (
    <div className="customer-welcome">
      <div>
        <span className="customer-eyebrow">
          PERSONAL BANKING
        </span>

        <h1>Welcome back, {firstName}</h1>

        <p>
          Here's a summary of your accounts and recent banking activity.
        </p>
      </div>

      <div className="customer-date">
        ◷{" "}
        {new Date().toLocaleDateString("en-IN", {
          weekday: "short",
          day: "2-digit",
          month: "long",
          year: "numeric",
        })}
      </div>
    </div>
  );

  // DASHBOARD

  const renderDashboard = () => (
    <div className="customer-content">
      {renderWelcome()}

      {error && (
        <div className="customer-error">{error}</div>
      )}

      <div className="customer-stats-grid">
        {renderStatCard(
          "Total Balance",
          loading ? "Loading..." : formatAmount(totalBalance),
          "₹",
          "Across all your accounts",
          true
        )}

        {renderStatCard(
          "My Accounts",
          loading ? "—" : accounts.length,
          "▣",
          "Registered bank accounts"
        )}

        {renderStatCard(
          "Active Accounts",
          loading ? "—" : activeAccounts.length,
          "✓",
          "Currently active accounts"
        )}

        {renderStatCard(
          "Successful Transactions",
          loading ? "—" : successfulTransactions.length,
          "↗",
          "Available transaction records"
        )}
      </div>

      <section className="customer-panel">
        <div className="customer-panel-heading">
          <div>
            <h2>My Accounts</h2>
            <p>Your registered banking accounts</p>
          </div>

          <button
            className="customer-text-action"
            onClick={() => changePage("My Accounts")}
          >
            View all →
          </button>
        </div>

        {loading ? (
          <p className="customer-loading">Loading accounts...</p>
        ) : accounts.length === 0 ? (
          <p className="customer-empty">
            No accounts are linked to your profile.
          </p>
        ) : (
          renderAccountCards(accounts.slice(0, 3))
        )}
      </section>

      <section className="customer-panel">
        <div className="customer-panel-heading">
          <div>
            <h2>Recent Transactions</h2>
            <p>Your latest banking activity</p>
          </div>

          <button
            className="customer-text-action"
            onClick={() => changePage("Transaction History")}
          >
            View history →
          </button>
        </div>

        {loading ? (
          <p className="customer-loading">Loading transactions...</p>
        ) : (
          renderTransactionTable(customerTransactions.slice(0, 5))
        )}
      </section>
    </div>
  );

  // MY ACCOUNTS

  const renderAccounts = () => (
    <div className="customer-content">
      {renderWelcome()}

      {error && (
        <div className="customer-error">{error}</div>
      )}

      <div className="customer-stats-grid">
        {renderStatCard(
          "Total Account Balance",
          loading ? "Loading..." : formatAmount(totalBalance),
          "₹",
          "Combined balance across all accounts",
          true
        )}

        {renderStatCard(
          "Total Accounts",
          loading ? "—" : accounts.length,
          "▣",
          "Accounts linked to your profile"
        )}

        {renderStatCard(
          "Active Accounts",
          loading ? "—" : activeAccounts.length,
          "✓",
          "Currently active accounts"
        )}

        {renderStatCard(
          "Inactive Accounts",
          loading ? "—" : inactiveAccounts,
          "◷",
          "Accounts not currently active"
        )}
      </div>

      <section className="customer-panel">
        <div className="customer-panel-heading">
          <div>
            <h2>All Bank Accounts</h2>
            <p>Your registered account information</p>
          </div>

          <span className="customer-count">
            {filteredAccounts.length} accounts
          </span>
        </div>

        <label className="customer-search">
          <span>⌕</span>
          <input
            type="search"
            placeholder="Search by account ID, type or status..."
            value={search}
            onChange={(event) => setSearch(event.target.value)}
          />
        </label>

        {loading ? (
          <p className="customer-loading">Loading your accounts...</p>
        ) : filteredAccounts.length === 0 ? (
          <div className="customer-empty">
            {accounts.length === 0
              ? "No accounts are linked to your profile."
              : "No accounts match your search."}
          </div>
        ) : (
          renderAccountCards(filteredAccounts)
        )}
      </section>
    </div>
  );

  // TRANSACTION FORM

  const renderTransactionForm = () => (
    <section className="customer-panel">
      <div className="customer-panel-heading">
        <div>
          <h2>Make a Transaction</h2>
          <p>
            Deposit, withdraw or transfer money to another BankFlow account.
          </p>
        </div>
      </div>

      <div className="customer-active-account-info">
        <div>
          <strong>Available Accounts</strong>
          <span>
            {usableAccounts.length} active account(s) available for transactions
          </span>
        </div>

        <span className="customer-active-indicator">
          {usableAccounts.length} ACTIVE
        </span>
      </div>

      <div className="customer-transaction-tabs">
        {["DEPOSIT", "WITHDRAWAL", "TRANSFER"].map((type) => (
          <button
            key={type}
            type="button"
            className={`customer-transaction-tab ${
              transactionType === type
                ? "customer-transaction-tab-active"
                : ""
            }`}
            onClick={() => handleTransactionTypeChange(type)}
            disabled={processing}
          >
            {type === "DEPOSIT"
              ? "↓ Deposit"
              : type === "WITHDRAWAL"
              ? "↑ Withdraw"
              : "⇄ Transfer"}
          </button>
        ))}
      </div>

      <form
        className="customer-transaction-form"
        onSubmit={handleTransaction}
      >
        {transactionType !== "DEPOSIT" && (
          <div className="customer-form-group">
            <label htmlFor="sourceAccount">
              {transactionType === "TRANSFER"
                ? "From Account"
                : "Withdrawal Account"}
            </label>

            <select
              id="sourceAccount"
              value={sourceAccount}
              onChange={(event) => setSourceAccount(event.target.value)}
              required
              disabled={processing || loading || usableAccounts.length === 0}
            >
              <option value="">Select your active account</option>

              {usableAccounts.map((account) => {
                const accountNo = account.accountId || account.accountNo;

                return (
                  <option key={accountNo} value={accountNo}>
                    {accountNo} — {account.type || "Bank Account"} —{" "}
                    {formatAmount(account.balance)}
                  </option>
                );
              })}
            </select>
          </div>
        )}

        {transactionType === "TRANSFER" && (
          <div className="customer-form-group">
            <label htmlFor="destinationAccount">
              Recipient Account Number
            </label>

            <input
              id="destinationAccount"
              type="text"
              value={destinationAccount}
              onChange={(event) =>
                setDestinationAccount(event.target.value.toUpperCase())
              }
              placeholder="Enter recipient's account number"
              maxLength={30}
              autoComplete="off"
              required
              disabled={processing}
            />

            <small className="customer-field-hint">
              Enter the recipient's BankFlow account number. The recipient
              must have an active account.
            </small>
          </div>
        )}

        {transactionType === "DEPOSIT" && (
          <div className="customer-form-group">
            <label htmlFor="destinationAccount">
              Deposit Account
            </label>

            <select
              id="destinationAccount"
              value={destinationAccount}
              onChange={(event) => setDestinationAccount(event.target.value)}
              required
              disabled={processing || loading || usableAccounts.length === 0}
            >
              <option value="">Select your active account</option>

              {usableAccounts.map((account) => {
                const accountNo = account.accountId || account.accountNo;

                return (
                  <option key={accountNo} value={accountNo}>
                    {accountNo} — {account.type || "Bank Account"} —{" "}
                    {formatAmount(account.balance)}
                  </option>
                );
              })}
            </select>
          </div>
        )}

        <div className="customer-form-group">
          <label htmlFor="transactionAmount">Amount (INR)</label>

          <input
            id="transactionAmount"
            type="number"
            min="0.01"
            step="0.01"
            placeholder="Enter amount"
            value={transactionAmount}
            onChange={(event) => setTransactionAmount(event.target.value)}
            required
            disabled={processing}
          />
        </div>

        {transactionError && (
          <div className="customer-error" role="alert">
            {transactionError}
          </div>
        )}

        {transactionMessage && (
          <div className="customer-transaction-success" role="status">
            {transactionMessage}
          </div>
        )}

        {usableAccounts.length === 0 && !loading && (
          <div className="customer-error">
            No active accounts are available for transactions.
            Please contact your bank administrator.
          </div>
        )}

        <button
          type="submit"
          className="customer-transaction-submit"
          disabled={
            processing ||
            loading ||
            usableAccounts.length === 0
          }
        >
          {processing
            ? "Processing..."
            : `Confirm ${transactionType.toLowerCase()}`}
        </button>
      </form>
    </section>
  );

  // TRANSACTIONS AND HISTORY

  const renderTransactions = () => (
    <div className="customer-content">
      {renderWelcome()}

      {error && (
        <div className="customer-error">{error}</div>
      )}

      <div className="customer-stats-grid">
        {renderStatCard(
          "Total Records",
          loading ? "—" : customerTransactions.length,
          "▤",
          "Transactions linked to your accounts"
        )}

        {renderStatCard(
          "Successful",
          loading ? "—" : successfulTransactions.length,
          "✓",
          "Successfully processed"
        )}

        {renderStatCard(
          "Failed / Other",
          loading ? "—" : failedTransactions.length,
          "!",
          "Unsuccessful or other statuses"
        )}

        {renderStatCard(
          "Total Account Balance",
          loading ? "Loading..." : formatAmount(totalBalance),
          "₹",
          "Current combined balance",
          true
        )}
      </div>

      {activePage === "Transactions" && renderTransactionForm()}

      <section className="customer-panel">
        <div className="customer-panel-heading">
          <div>
            <h2>
              {activePage === "Transactions"
                ? "Recent Transactions"
                : "Transaction History"}
            </h2>
            <p>View and search your banking transaction records</p>
          </div>

          <span className="customer-count">
            {filteredTransactions.length} records
          </span>
        </div>

        <label className="customer-search">
          <span>⌕</span>
          <input
            type="search"
            placeholder="Search transaction ID, type, account or status..."
            value={search}
            onChange={(event) => setSearch(event.target.value)}
          />
        </label>

        {loading ? (
          <p className="customer-loading">Loading transactions...</p>
        ) : error ? (
          <div className="customer-error">{error}</div>
        ) : (
          renderTransactionTable(filteredTransactions)
        )}

        <p className="customer-footnote">
          Showing records associated with your linked accounts.
        </p>
      </section>
    </div>
  );

  // PROFILE

  const renderProfile = () => (
    <div className="customer-content">
      {renderWelcome()}

      <section className="customer-panel customer-profile-panel">
        <div className="customer-panel-heading">
          <div>
            <h2>My Profile</h2>
            <p>Your registered customer information</p>
          </div>
        </div>

        <div className="customer-profile-header">
          <div className="customer-profile-avatar">
            {firstName.charAt(0).toUpperCase()}
          </div>

          <div>
            <h3>{user?.fullName || "Customer"}</h3>
            <p>BankFlow Customer</p>
          </div>
        </div>

        <div className="customer-profile-details">
          <div>
            <span>Full Name</span>
            <strong>{user?.fullName || "Not available"}</strong>
          </div>

          <div>
            <span>Email Address</span>
            <strong>{user?.email || "Not available"}</strong>
          </div>

          <div>
            <span>Account Role</span>
            <strong>{user?.role || "CUSTOMER"}</strong>
          </div>

          <div>
            <span>Linked Bank Accounts</span>
            <strong>{accounts.length}</strong>
          </div>
        </div>

        <p className="customer-footnote">
          Profile details are currently read-only.
        </p>
      </section>
    </div>
  );

  // PAGE ROUTING

  const renderPage = () => {
    if (activePage === "Dashboard") return renderDashboard();
    if (activePage === "My Accounts") return renderAccounts();

    if (
      activePage === "Transactions" ||
      activePage === "Transaction History"
    ) {
      return renderTransactions();
    }

    if (activePage === "My Profile") return renderProfile();

    return null;
  };

  // MAIN LAYOUT

  return (
    <div className="customer-app">
      {sidebarOpen && (
        <button
          className="customer-backdrop"
          aria-label="Close navigation"
          onClick={() => setSidebarOpen(false)}
        />
      )}

      <aside
        className={`customer-sidebar ${
          sidebarOpen ? "customer-sidebar-open" : ""
        }`}
      >
        <div className="customer-brand">
          <div className="customer-brand-mark">B</div>

          <div>
            <h2>BankFlow</h2>
            <span>PERSONAL BANKING</span>
          </div>
        </div>

        <div className="customer-sidebar-label">MY BANKING</div>

        <nav className="customer-nav">
          {MENU_ITEMS.map((item) => (
            <button
              key={item.name}
              onClick={() => changePage(item.name)}
              className={`customer-nav-item ${
                activePage === item.name ? "customer-nav-active" : ""
              }`}
            >
              <span className="customer-nav-icon">{item.icon}</span>
              <span>{item.name}</span>
            </button>
          ))}
        </nav>

        <div className="customer-sidebar-bottom">
          <div className="customer-promo">
            <div>✦</div>
            <h3>Your money, organized.</h3>
            <p>
              Keep track of your accounts and banking activity in one place.
            </p>
          </div>

          <div className="customer-sidebar-user">
            <div className="customer-avatar">
              {firstName.charAt(0).toUpperCase()}
            </div>

            <div className="customer-user-info">
              <strong>{user?.fullName || "Customer"}</strong>
              <span>Customer account</span>
            </div>

            <button
              className="customer-logout"
              onClick={logout}
              title="Sign out"
              aria-label="Sign out"
            >
              ↪
            </button>
          </div>
        </div>
      </aside>

      <main className="customer-main">
        <header className="customer-topbar">
          <div className="customer-topbar-left">
            <button
              className="customer-mobile-menu"
              onClick={() => setSidebarOpen(true)}
              aria-label="Open navigation"
            >
              ☰
            </button>

            <div>
              <span>BankFlow / Customer</span>
              <h1>{activePage}</h1>
            </div>
          </div>

          <div className="customer-topbar-user">
            <div className="customer-avatar">
              {firstName.charAt(0).toUpperCase()}
            </div>

            <div>
              <strong>{user?.fullName || "Customer"}</strong>
              <span>Personal Account</span>
            </div>
          </div>
        </header>

        <div className="customer-page-content">
          {renderPage()}
        </div>

        <footer className="customer-footer">
          <span>© {new Date().getFullYear()} BankFlow</span>
          <span>Personal Banking Dashboard</span>
        </footer>
      </main>
    </div>
  );
}
