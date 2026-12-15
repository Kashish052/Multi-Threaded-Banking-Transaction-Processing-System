
import { useCallback, useEffect, useMemo, useState } from "react";
import { useNavigate, useParams } from "react-router-dom";

import {
  ArrowLeft,
  ArrowDownLeft,
  ArrowUpRight,
  ArrowLeftRight,
  CalendarDays,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Download,
  IndianRupee,
  RefreshCw,
  Search,
  Users,
  Wallet,
  XCircle,
  AlertTriangle,
  Activity,
} from "lucide-react";

import {
  accountAPI,
  reportsAPI,
} from "../services/api";

const today = new Date().toISOString().slice(0, 10);

const defaultFrom = (() => {
  const date = new Date();
  date.setDate(date.getDate() - 29);
  return date.toISOString().slice(0, 10);
})();

const money = (value) =>
  new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    maximumFractionDigits: 2,
  }).format(Number(value || 0));

const number = (value) =>
  Number(value || 0).toLocaleString("en-IN");

const getValue = (object, keys, fallback = 0) => {
  for (const key of keys) {
    if (object?.[key] !== undefined && object?.[key] !== null) {
      return object[key];
    }
  }

  return fallback;
};

const getTransactionDate = (transaction) =>
  getValue(transaction, [
    "createdAt",
    "transactionDate",
    "timestamp",
    "date",
  ]);

const getTransactionType = (transaction) =>
  String(
    getValue(transaction, [
      "transactionType",
      "type",
    ], "UNKNOWN")
  ).toUpperCase();

const getTransactionStatus = (transaction) =>
  String(
    getValue(transaction, ["status"], "UNKNOWN")
  ).toUpperCase();

const getTransactionAmount = (transaction) =>
  Number(
    getValue(transaction, ["amount", "transactionAmount"], 0)
  );

const formatDate = (value) => {
  if (!value) return "-";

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

const exportCSV = (records, filename) => {
  if (!records.length) return;

  const columns = [
    "Transaction ID",
    "Transaction Type",
    "Source Account",
    "Destination Account",
    "Amount",
    "Status",
    "Failure Reason",
    "Date",
  ];

  const escapeCSV = (value) =>
    `"${String(value ?? "").replace(/"/g, '""')}"`;

  const rows = records.map((transaction) => [
    getValue(transaction, ["transactionId", "id"], ""),
    getTransactionType(transaction),
    getValue(transaction, [
      "sourceAccount",
      "sourceAccountNo",
      "fromAccount",
    ], ""),
    getValue(transaction, [
      "destinationAccount",
      "destinationAccountNo",
      "toAccount",
    ], ""),
    getTransactionAmount(transaction),
    getTransactionStatus(transaction),
    getValue(transaction, [
      "failureReason",
      "reason",
    ], ""),
    getTransactionDate(transaction),
  ]);

  const csv = [
    columns.map(escapeCSV).join(","),
    ...rows.map((row) => row.map(escapeCSV).join(",")),
  ].join("\n");

  const blob = new Blob(["\uFEFF" + csv], {
    type: "text/csv;charset=utf-8;",
  });

  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");

  link.href = url;
  link.download = filename;
  link.click();

  URL.revokeObjectURL(url);
};

function MetricCard({ title, value, subtitle, icon: Icon }) {
  return (
    <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm transition hover:-translate-y-0.5 hover:shadow-md">
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          <p className="text-sm font-medium text-slate-500">
            {title}
          </p>

          <h3 className="mt-3 break-words text-2xl font-bold text-slate-900">
            {value}
          </h3>

          <p className="mt-2 text-xs text-slate-400">
            {subtitle}
          </p>
        </div>

        <div className="shrink-0 rounded-xl bg-slate-100 p-3 text-slate-700">
          <Icon size={21} />
        </div>
      </div>
    </div>
  );
}

function StatusBadge({ status }) {
  const styles = {
    SUCCESS: "bg-emerald-50 text-emerald-700",
    FAILED: "bg-red-50 text-red-700",
    REJECTED: "bg-amber-50 text-amber-700",
  };

  return (
    <span
      className={`rounded-full px-3 py-1 text-xs font-semibold ${
        styles[status] || "bg-slate-100 text-slate-600"
      }`}
    >
      {status || "UNKNOWN"}
    </span>
  );
}

function EmptyState({ message }) {
  return (
    <div className="flex min-h-48 flex-col items-center justify-center text-center">
      <Activity size={32} className="text-slate-300" />
      <p className="mt-3 text-sm text-slate-500">{message}</p>
    </div>
  );
}

export default function CustomerTransactionReport({
  customerId: customerIdProp,
}) {
  const navigate = useNavigate();
  const params = useParams();

  const customerId = customerIdProp || params.customerId;

  const [customer, setCustomer] = useState(null);
  const [accounts, setAccounts] = useState([]);

  const [summary, setSummary] = useState(null);
  const [transactions, setTransactions] = useState([]);

  const [from, setFrom] = useState(defaultFrom);
  const [to, setTo] = useState(today);

  const [type, setType] = useState("");
  const [status, setStatus] = useState("");

  const [page, setPage] = useState(0);
  const [pagination, setPagination] = useState({
    totalElements: 0,
    totalPages: 0,
    size: 10,
  });

  const [loading, setLoading] = useState(true);
  const [accountLoading, setAccountLoading] = useState(true);
  const [error, setError] = useState("");

  // Load customer information and their accounts
  const loadCustomer = useCallback(async () => {
    setAccountLoading(true);

    try {
      const response = await accountAPI.getAll();

      const allAccounts = Array.isArray(response.data)
        ? response.data
        : response.data?.content || [];

      const customerAccounts = allAccounts.filter(
        (account) =>
          String(account.customerId) === String(customerId)
      );

      setAccounts(customerAccounts);

      if (customerAccounts.length > 0) {
        const firstAccount = customerAccounts[0];

        setCustomer({
          customerId,
          customerName:
            firstAccount.customer ||
            firstAccount.customerName ||
            firstAccount.fullName ||
            "Customer",
        });
      } else {
        setCustomer({
          customerId,
          customerName: "Customer",
        });
      }
    } catch (err) {
      setError(
        err.response?.data?.message ||
          "Unable to load customer account information."
      );
    } finally {
      setAccountLoading(false);
    }
  }, [customerId]);

  // Load customer-specific transaction summary and history
  const loadReport = useCallback(async () => {
    if (!customerId) {
      setError("Customer ID is missing.");
      setLoading(false);
      return;
    }

    if (from && to && from > to) {
      setError("Start date cannot be after end date.");
      setLoading(false);
      return;
    }

    setLoading(true);
    setError("");

    try {
      const reportParams = {
        customerId,
        from: from || undefined,
        to: to || undefined,
      };

      const [
        summaryResponse,
        transactionsResponse,
      ] = await Promise.all([
        reportsAPI.getSummary(reportParams),

        reportsAPI.getTransactions({
          ...reportParams,
          type: type || undefined,
          status: status || undefined,
          page,
          size: 10,
        }),
      ]);

      setSummary(summaryResponse.data || {});

      const data = transactionsResponse.data || {};

      const transactionList = Array.isArray(data.content)
        ? data.content
        : Array.isArray(data)
          ? data
          : [];

      setTransactions(transactionList);

      setPagination({
        totalElements: data.totalElements ?? transactionList.length,
        totalPages: data.totalPages ?? 1,
        size: data.size ?? 10,
      });
    } catch (err) {
      setError(
        err.response?.data?.message ||
          "Unable to load this customer's transaction report."
      );
    } finally {
      setLoading(false);
    }
  }, [customerId, from, to, type, status, page]);

  useEffect(() => {
    loadCustomer();
  }, [loadCustomer]);

  useEffect(() => {
    loadReport();
  }, [loadReport]);

  // Account totals
  const accountStats = useMemo(() => {
    const totalBalance = accounts.reduce(
      (total, account) =>
        total + Number(account.balance || 0),
      0
    );

    return {
      totalAccounts: accounts.length,
      totalBalance,
    };
  }, [accounts]);

  // Transaction summary
  const stats = useMemo(() => {
    const successful = Number(
      getValue(summary, [
        "successfulTransactions",
        "successCount",
      ], 0)
    );

    const failed = Number(
      getValue(summary, [
        "failedTransactions",
        "failedCount",
      ], 0)
    );

    const rejected = Number(
      getValue(summary, [
        "rejectedTransactions",
        "rejectedCount",
      ], 0)
    );

    return {
      total: Number(
        getValue(summary, ["totalTransactions", "totalCount"], 0)
      ),
      successful,
      failed,
      rejected,
      successfulAmount: Number(
        getValue(summary, [
          "successfulAmount",
          "totalSuccessfulAmount",
        ], 0)
      ),
      deposits: Number(
        getValue(summary, [
          "depositAmount",
          "totalDeposits",
        ], 0)
      ),
      withdrawals: Number(
        getValue(summary, [
          "withdrawalAmount",
          "totalWithdrawals",
        ], 0)
      ),
      transfers: Number(
        getValue(summary, [
          "transferAmount",
          "totalTransfers",
        ], 0)
      ),
    };
  }, [summary]);

  const resetFilters = () => {
    setFrom(defaultFrom);
    setTo(today);
    setType("");
    setStatus("");
    setPage(0);
  };

  const handlePageChange = (nextPage) => {
    if (
      nextPage < 0 ||
      nextPage >= pagination.totalPages
    ) {
      return;
    }

    setPage(nextPage);
  };

  return (
    <div className="space-y-7 pb-10">

      {/* HEADER */}
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
        <div>
          <button
            onClick={() => navigate(-1)}
            className="mb-4 inline-flex items-center gap-2 text-sm font-semibold text-slate-500 transition hover:text-slate-900"
          >
            <ArrowLeft size={17} />
            Back to Reports
          </button>

          <div className="flex items-center gap-2 text-sm text-slate-500">
            <Users size={16} />
            Customers / Transaction Report
          </div>

          <h1 className="mt-2 text-3xl font-bold tracking-tight text-slate-900">
            Customer Transaction Report
          </h1>

          <p className="mt-2 text-sm text-slate-500">
            Detailed financial activity and transaction history.
          </p>
        </div>

        <button
          onClick={() => {
            loadCustomer();
            loadReport();
          }}
          disabled={loading || accountLoading}
          className="inline-flex items-center justify-center gap-2 rounded-xl border border-slate-200 bg-white px-4 py-2.5 text-sm font-semibold text-slate-700 shadow-sm hover:bg-slate-50 disabled:opacity-50"
        >
          <RefreshCw
            size={16}
            className={loading || accountLoading ? "animate-spin" : ""}
          />
          Refresh Report
        </button>
      </div>

      {/* CUSTOMER PROFILE */}
      <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="flex flex-col gap-5 sm:flex-row sm:items-center">
          <div className="flex h-16 w-16 shrink-0 items-center justify-center rounded-2xl bg-slate-100 text-slate-700">
            <Users size={30} />
          </div>

          <div className="min-w-0 flex-1">
            <p className="text-xs font-semibold uppercase tracking-wider text-slate-400">
              Customer Profile
            </p>

            <h2 className="mt-1 break-words text-2xl font-bold text-slate-900">
              {accountLoading
                ? "Loading customer..."
                : customer?.customerName || "Customer"}
            </h2>

            <p className="mt-1 text-sm text-slate-500">
              Customer ID: #{customerId}
            </p>
          </div>

          <div className="rounded-xl bg-slate-50 px-5 py-4">
            <p className="text-xs font-medium text-slate-500">
              Account Status
            </p>

            <p className="mt-2 text-sm font-semibold text-slate-800">
              {accounts.length > 0 ? "Account Linked" : "No Accounts Found"}
            </p>
          </div>
        </div>
      </section>

      {error && (
        <div className="flex items-center gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          <XCircle size={18} />
          {error}
        </div>
      )}

      {/* ACCOUNT OVERVIEW */}
      <section>
        <div className="mb-5 flex items-center gap-2">
          <Wallet size={19} className="text-slate-600" />
          <h2 className="text-lg font-bold text-slate-900">
            Account Overview
          </h2>
        </div>

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <MetricCard
            title="Total Accounts"
            value={number(accountStats.totalAccounts)}
            subtitle="Accounts linked to this customer"
            icon={Wallet}
          />

          <MetricCard
            title="Combined Account Balance"
            value={money(accountStats.totalBalance)}
            subtitle="Current balance across linked accounts"
            icon={IndianRupee}
          />
        </div>

        <div className="mt-5 overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm">
          <div className="border-b border-slate-100 p-5">
            <h3 className="font-semibold text-slate-900">
              Linked Accounts
            </h3>
          </div>

          {accountLoading ? (
            <EmptyState message="Loading customer accounts..." />
          ) : accounts.length === 0 ? (
            <EmptyState message="No accounts are linked to this customer." />
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full min-w-[600px] text-left text-sm">
                <thead className="bg-slate-50 text-xs uppercase text-slate-500">
                  <tr>
                    <th className="px-5 py-4">Account Number</th>
                    <th className="px-5 py-4">Account Type</th>
                    <th className="px-5 py-4">Balance</th>
                    <th className="px-5 py-4">Status</th>
                  </tr>
                </thead>

                <tbody className="divide-y divide-slate-100">
                  {accounts.map((account) => (
                    <tr
                      key={account.accountId || account.accountNo}
                      className="hover:bg-slate-50"
                    >
                      <td className="px-5 py-4 font-semibold text-slate-800">
                        {account.accountNo ||
                          account.accountNumber ||
                          account.accountId ||
                          "-"}
                      </td>

                      <td className="px-5 py-4 text-slate-600">
                        {account.type || account.accountType || "-"}
                      </td>

                      <td className="px-5 py-4 font-semibold text-slate-900">
                        {money(account.balance)}
                      </td>

                      <td className="px-5 py-4">
                        <StatusBadge
                          status={String(
                            account.status || "ACTIVE"
                          ).toUpperCase() === "ACTIVE"
                            ? "SUCCESS"
                            : account.status}
                        />
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      </section>

      {/* TRANSACTION SUMMARY */}
      <section>
        <div className="mb-5 flex items-center gap-2">
          <Activity size={19} className="text-slate-600" />
          <h2 className="text-lg font-bold text-slate-900">
            Transaction Summary
          </h2>
        </div>

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
          <MetricCard
            title="Total Transactions"
            value={number(stats.total)}
            subtitle="All transaction records"
            icon={Activity}
          />

          <MetricCard
            title="Successful"
            value={number(stats.successful)}
            subtitle="Successfully processed"
            icon={CheckCircle2}
          />

          <MetricCard
            title="Failed"
            value={number(stats.failed)}
            subtitle="Failed transactions"
            icon={XCircle}
          />

          <MetricCard
            title="Rejected"
            value={number(stats.rejected)}
            subtitle="Rejected transactions"
            icon={AlertTriangle}
          />

          <MetricCard
            title="Successful Amount"
            value={money(stats.successfulAmount)}
            subtitle="Successfully processed amount"
            icon={IndianRupee}
          />

          <MetricCard
            title="Deposits"
            value={money(stats.deposits)}
            subtitle="Successful deposit amount"
            icon={ArrowDownLeft}
          />

          <MetricCard
            title="Withdrawals"
            value={money(stats.withdrawals)}
            subtitle="Successful withdrawal amount"
            icon={ArrowUpRight}
          />

          <MetricCard
            title="Transfers"
            value={money(stats.transfers)}
            subtitle="Successful transfer amount"
            icon={ArrowLeftRight}
          />
        </div>
      </section>

      {/* FILTERS */}
      <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
        <div className="mb-5 flex items-center gap-2">
          <Search size={18} className="text-slate-600" />
          <h2 className="font-semibold text-slate-900">
            Filter Transaction History
          </h2>
        </div>

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
          <label className="space-y-2 text-sm font-medium text-slate-600">
            From Date
            <input
              type="date"
              value={from}
              max={to || today}
              onChange={(event) => {
                setFrom(event.target.value);
                setPage(0);
              }}
              className="w-full rounded-xl border border-slate-200 px-3 py-2.5 outline-none focus:border-slate-500"
            />
          </label>

          <label className="space-y-2 text-sm font-medium text-slate-600">
            To Date
            <input
              type="date"
              value={to}
              min={from || undefined}
              max={today}
              onChange={(event) => {
                setTo(event.target.value);
                setPage(0);
              }}
              className="w-full rounded-xl border border-slate-200 px-3 py-2.5 outline-none focus:border-slate-500"
            />
          </label>

          <label className="space-y-2 text-sm font-medium text-slate-600">
            Transaction Type
            <select
              value={type}
              onChange={(event) => {
                setType(event.target.value);
                setPage(0);
              }}
              className="w-full rounded-xl border border-slate-200 bg-white px-3 py-2.5 outline-none focus:border-slate-500"
            >
              <option value="">All Types</option>
              <option value="DEPOSIT">Deposit</option>
              <option value="WITHDRAWAL">Withdrawal</option>
              <option value="TRANSFER">Transfer</option>
            </select>
          </label>

          <label className="space-y-2 text-sm font-medium text-slate-600">
            Transaction Status
            <select
              value={status}
              onChange={(event) => {
                setStatus(event.target.value);
                setPage(0);
              }}
              className="w-full rounded-xl border border-slate-200 bg-white px-3 py-2.5 outline-none focus:border-slate-500"
            >
              <option value="">All Statuses</option>
              <option value="SUCCESS">Success</option>
              <option value="FAILED">Failed</option>
              <option value="REJECTED">Rejected</option>
            </select>
          </label>
        </div>

        <div className="mt-4 flex flex-wrap items-center justify-between gap-3">
          <p className="text-xs text-slate-400">
            Filters apply to this customer's transaction history.
          </p>

          <button
            onClick={resetFilters}
            className="rounded-xl border border-slate-200 px-4 py-2 text-sm font-semibold text-slate-600 hover:bg-slate-50"
          >
            Reset Filters
          </button>
        </div>
      </section>

      {/* TRANSACTION HISTORY */}
      <section className="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm">
        <div className="flex flex-col justify-between gap-3 border-b border-slate-100 p-5 sm:flex-row sm:items-center">
          <div>
            <h2 className="text-lg font-bold text-slate-900">
              Complete Transaction History
            </h2>

            <p className="mt-1 text-sm text-slate-500">
              {number(pagination.totalElements)} matching transactions
            </p>
          </div>

          <button
            onClick={() =>
              exportCSV(
                transactions,
                `customer-${customerId}-transactions.csv`
              )
            }
            disabled={!transactions.length}
            className="inline-flex items-center justify-center gap-2 rounded-xl border border-slate-200 px-4 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-40"
          >
            <Download size={16} />
            Export Current Page
          </button>
        </div>

        {loading ? (
          <EmptyState message="Loading transaction history..." />
        ) : transactions.length === 0 ? (
          <EmptyState message="No transactions found for the selected filters." />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-[1050px] text-left text-sm">
              <thead className="bg-slate-50 text-xs uppercase tracking-wide text-slate-500">
                <tr>
                  <th className="px-5 py-4">Transaction ID</th>
                  <th className="px-5 py-4">Type</th>
                  <th className="px-5 py-4">Source Account</th>
                  <th className="px-5 py-4">Destination Account</th>
                  <th className="px-5 py-4">Amount</th>
                  <th className="px-5 py-4">Status</th>
                  <th className="px-5 py-4">Date</th>
                  <th className="px-5 py-4">Failure Reason</th>
                </tr>
              </thead>

              <tbody className="divide-y divide-slate-100">
                {transactions.map((transaction, index) => {
                  const transactionType =
                    getTransactionType(transaction);

                  return (
                    <tr
                      key={
                        transaction.transactionId ||
                        transaction.id ||
                        index
                      }
                      className="transition hover:bg-slate-50"
                    >
                      <td className="px-5 py-4 font-medium text-slate-800">
                        {getValue(transaction, [
                          "transactionId",
                          "id",
                        ], "-")}
                      </td>

                      <td className="px-5 py-4">
                        <span className="font-medium text-slate-700">
                          {transactionType}
                        </span>
                      </td>

                      <td className="px-5 py-4 text-slate-600">
                        {getValue(transaction, [
                          "sourceAccount",
                          "sourceAccountNo",
                          "fromAccount",
                        ], "-")}
                      </td>

                      <td className="px-5 py-4 text-slate-600">
                        {getValue(transaction, [
                          "destinationAccount",
                          "destinationAccountNo",
                          "toAccount",
                        ], "-")}
                      </td>

                      <td className="px-5 py-4 font-semibold text-slate-900">
                        {money(getTransactionAmount(transaction))}
                      </td>

                      <td className="px-5 py-4">
                        <StatusBadge
                          status={getTransactionStatus(transaction)}
                        />
                      </td>

                      <td className="px-5 py-4 text-slate-600">
                        {formatDate(getTransactionDate(transaction))}
                      </td>

                      <td className="max-w-[200px] px-5 py-4 text-xs text-red-600">
                        {getValue(transaction, [
                          "failureReason",
                          "reason",
                        ], "-")}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}

        {/* PAGINATION */}
        <div className="flex flex-col justify-between gap-3 border-t border-slate-100 px-5 py-4 sm:flex-row sm:items-center">
          <p className="text-sm text-slate-500">
            Page {pagination.totalPages === 0 ? 0 : page + 1} of{" "}
            {pagination.totalPages}
            {" · "}
            {number(pagination.totalElements)} records
          </p>

          <div className="flex items-center gap-2">
            <button
              onClick={() => handlePageChange(page - 1)}
              disabled={page === 0 || loading}
              className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-3 py-2 text-sm font-medium text-slate-600 hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-40"
            >
              <ChevronLeft size={16} />
              Previous
            </button>

            <button
              onClick={() => handlePageChange(page + 1)}
              disabled={
                loading ||
                pagination.totalPages === 0 ||
                page >= pagination.totalPages - 1
              }
              className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-3 py-2 text-sm font-medium text-slate-600 hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-40"
            >
              Next
              <ChevronRight size={16} />
            </button>
          </div>
        </div>
      </section>

      <p className="text-center text-xs text-slate-400">
        Customer report generated from BankFlow transaction records.
      </p>
    </div>
  );
}
