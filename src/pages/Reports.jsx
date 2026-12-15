
import { useCallback, useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";

import {
  Activity,
  ArrowDownLeft,
  ArrowUpRight,
  ArrowLeftRight,
  BarChart3,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Download,
  FileSpreadsheet,
  Filter,
  IndianRupee,
  RefreshCw,
  Search,
  TrendingUp,
  XCircle,
  AlertTriangle,
  Users,
} from "lucide-react";

import {
  ResponsiveContainer,
  AreaChart,
  Area,
  CartesianGrid,
  XAxis,
  YAxis,
  Tooltip,
  PieChart,
  Pie,
  Cell,
  BarChart,
  Bar,
  Legend,
} from "recharts";

import {
  reportsAPI,
  accountAPI,
} from "../services/api";

const COLORS = ["#2563eb", "#0d9488", "#d97706", "#dc2626"];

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

const dateLabel = (value) => {
  if (!value) return "-";

  const date = new Date(value);

  if (Number.isNaN(date.getTime())) return value;

  return date.toLocaleDateString("en-IN", {
    day: "2-digit",
    month: "short",
    year: "numeric",
  });
};

const exportCSV = (records, filename = "bankflow-report.csv") => {
  if (!records.length) return;

  const columns = Object.keys(records[0]);

  const escapeCSV = (value) =>
    `"${String(value ?? "").replace(/"/g, '""')}"`;

  const csv = [
    columns.map(escapeCSV).join(","),
    ...records.map((record) =>
      columns.map((key) => escapeCSV(record[key])).join(",")
    ),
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
          <p className="text-sm font-medium text-slate-500">{title}</p>

          <h3 className="mt-3 break-words text-2xl font-bold tracking-tight text-slate-900">
            {value}
          </h3>

          <p className="mt-2 text-xs text-slate-400">{subtitle}</p>
        </div>

        <div className="shrink-0 rounded-xl bg-slate-100 p-3 text-slate-700">
          <Icon size={21} />
        </div>
      </div>
    </div>
  );
}

function StatusBadge({ status }) {
  const normalized = String(status || "").toUpperCase();

  const styles = {
    SUCCESS: "bg-emerald-50 text-emerald-700",
    FAILED: "bg-red-50 text-red-700",
    REJECTED: "bg-amber-50 text-amber-700",
  };

  return (
    <span
      className={`rounded-full px-3 py-1 text-xs font-semibold ${
        styles[normalized] || "bg-slate-100 text-slate-600"
      }`}
    >
      {normalized || "UNKNOWN"}
    </span>
  );
}

function SectionHeading({ icon: Icon, title, description }) {
  return (
    <div className="mb-5">
      <div className="flex items-center gap-2">
        <Icon size={19} className="text-slate-600" />
        <h2 className="text-lg font-bold text-slate-900">{title}</h2>
      </div>

      {description && (
        <p className="mt-1 text-sm text-slate-500">{description}</p>
      )}
    </div>
  );
}

function EmptyState({ message }) {
  return (
    <div className="flex min-h-48 flex-col items-center justify-center text-center">
      <FileSpreadsheet size={32} className="text-slate-300" />
      <p className="mt-3 text-sm text-slate-500">{message}</p>
    </div>
  );
}

function ReportTable({ columns, records, emptyMessage }) {
  if (!records.length) {
    return <EmptyState message={emptyMessage} />;
  }

  return (
    <div className="overflow-x-auto">
      <table className="w-full min-w-[550px] text-left text-sm">
        <thead className="bg-slate-50 text-xs uppercase tracking-wide text-slate-500">
          <tr>
            {columns.map((column) => (
              <th key={column.label} className="px-5 py-4">
                {column.label}
              </th>
            ))}
          </tr>
        </thead>

        <tbody className="divide-y divide-slate-100">
          {records.map((record, index) => (
            <tr
              key={index}
              className="transition hover:bg-slate-50"
            >
              {columns.map((column) => (
                <td
                  key={column.key}
                  className="px-5 py-4 text-slate-700"
                >
                  {column.render
                    ? column.render(record[column.key], record)
                    : record[column.key] ?? "-"}
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

export default function Reports() {
  const navigate = useNavigate();

  const [from, setFrom] = useState(defaultFrom);
  const [to, setTo] = useState(today);
  const [groupBy, setGroupBy] = useState("DAY");

  const [type, setType] = useState("");
  const [status, setStatus] = useState("");
  const [threshold, setThreshold] = useState("10");

  const [summary, setSummary] = useState(null);
  const [trends, setTrends] = useState([]);
  const [distribution, setDistribution] = useState([]);
  const [transactions, setTransactions] = useState([]);

  const [topAccounts, setTopAccounts] = useState([]);
  const [failedByReason, setFailedByReason] = useState([]);
  const [dailyAmountByType, setDailyAmountByType] = useState([]);
  const [accountsAboveThreshold, setAccountsAboveThreshold] = useState([]);

  const [page, setPage] = useState(0);

  const [pagination, setPagination] = useState({
    totalElements: 0,
    totalPages: 0,
    size: 10,
  });

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  // Customer directory state
  const [customers, setCustomers] = useState([]);
  const [customerLoading, setCustomerLoading] = useState(false);
  const [customerSearch, setCustomerSearch] = useState("");
  const [customerError, setCustomerError] = useState("");

  const params = useMemo(
    () => ({
      from: from || undefined,
      to: to || undefined,
    }),
    [from, to]
  );

  // Load analytics and reports
  const loadAnalytics = useCallback(async () => {
    if (from && to && from > to) {
      setError("Start date cannot be after end date.");
      setLoading(false);
      return;
    }

    const parsedThreshold = Number(threshold);

    if (
      !Number.isInteger(parsedThreshold) ||
      parsedThreshold < 0 ||
      parsedThreshold > 1000000
    ) {
      setError("Enter a valid transaction threshold between 0 and 1000000.");
      setLoading(false);
      return;
    }

    setLoading(true);
    setError("");

    try {
      const [
        summaryRes,
        trendsRes,
        distributionRes,
        transactionsRes,
        topAccountsRes,
        failedRes,
        dailyAmountRes,
        thresholdRes,
      ] = await Promise.all([
        reportsAPI.getSummary(params),

        reportsAPI.getTrends({
          ...params,
          groupBy,
        }),

        reportsAPI.getDistribution(params),

        reportsAPI.getTransactions({
          ...params,
          type: type || undefined,
          status: status || undefined,
          page,
          size: 10,
        }),

        reportsAPI.getTopAccounts(params),

        reportsAPI.getFailedByReason(params),

        reportsAPI.getDailyAmountByType(params),

        reportsAPI.getAccountsAboveThreshold({
          ...params,
          threshold: parsedThreshold,
        }),
      ]);

      setSummary(summaryRes.data);

      setTrends(
        Array.isArray(trendsRes.data) ? trendsRes.data : []
      );

      setDistribution(
        Array.isArray(distributionRes.data)
          ? distributionRes.data
          : []
      );

      const transactionData = transactionsRes.data || {};

      setTransactions(
        Array.isArray(transactionData.content)
          ? transactionData.content
          : []
      );

      setPagination({
        totalElements: transactionData.totalElements || 0,
        totalPages: transactionData.totalPages || 0,
        size: transactionData.size || 10,
      });

      setTopAccounts(
        Array.isArray(topAccountsRes.data)
          ? topAccountsRes.data
          : []
      );

      setFailedByReason(
        Array.isArray(failedRes.data)
          ? failedRes.data
          : []
      );

      setDailyAmountByType(
        Array.isArray(dailyAmountRes.data)
          ? dailyAmountRes.data
          : []
      );

      setAccountsAboveThreshold(
        Array.isArray(thresholdRes.data)
          ? thresholdRes.data
          : []
      );
    } catch (err) {
      setError(
        err.response?.data?.message ||
          "Unable to load reports. Please try again."
      );
    } finally {
      setLoading(false);
    }
  }, [
    from,
    to,
    groupBy,
    type,
    status,
    page,
    params,
    threshold,
  ]);

  useEffect(() => {
    loadAnalytics();
  }, [loadAnalytics]);

  // Load customers and group their accounts
  const loadCustomers = useCallback(async () => {
    setCustomerLoading(true);
    setCustomerError("");

    try {
      const response = await accountAPI.getAll();

      const accounts = Array.isArray(response.data)
        ? response.data
        : response.data?.content || [];

      const customerMap = new Map();

      accounts.forEach((account) => {
        const customerId = account.customerId;

        if (customerId == null) return;

        const key = String(customerId);

        if (!customerMap.has(key)) {
          customerMap.set(key, {
            customerId,
            customerName:
              account.customer ||
              account.customerName ||
              account.fullName ||
              "Unknown Customer",
            accounts: [],
            totalBalance: 0,
          });
        }

        const customer = customerMap.get(key);

        customer.accounts.push(account);

        customer.totalBalance += Number(
          account.balance || 0
        );
      });

      setCustomers(
        Array.from(customerMap.values()).sort((a, b) =>
          String(a.customerName).localeCompare(
            String(b.customerName)
          )
        )
      );
    } catch (err) {
      setCustomerError(
        err.response?.data?.message ||
          "Unable to load customer accounts."
      );
    } finally {
      setCustomerLoading(false);
    }
  }, []);

  useEffect(() => {
    loadCustomers();
  }, [loadCustomers]);

  // Search customers
  const filteredCustomers = useMemo(() => {
    const search = customerSearch.trim().toLowerCase();

    if (!search) return customers;

    return customers.filter((customer) => {
      return (
        String(customer.customerName).toLowerCase().includes(search) ||
        String(customer.customerId).toLowerCase().includes(search) ||
        customer.accounts.some((account) =>
          String(
            account.accountNo ||
              account.accountNumber ||
              account.accountId ||
              ""
          )
            .toLowerCase()
            .includes(search)
        )
      );
    });
  }, [customers, customerSearch]);

  // Transaction status chart data
  const statusData = useMemo(() => {
    if (!summary) return [];

    return [
      {
        name: "Successful",
        value: Number(summary.successfulTransactions || 0),
      },
      {
        name: "Failed",
        value: Number(summary.failedTransactions || 0),
      },
      {
        name: "Rejected",
        value: Number(summary.rejectedTransactions || 0),
      },
    ].filter((item) => item.value > 0);
  }, [summary]);

  // Daily SQL report chart data
  const dailyChartData = useMemo(() => {
    const grouped = {};

    dailyAmountByType.forEach((item) => {
      const date = String(item.transactionDate || "").slice(0, 10);

      if (!date) return;

      if (!grouped[date]) {
        grouped[date] = {
          transactionDate: date,
          DEPOSIT: 0,
          WITHDRAWAL: 0,
          TRANSFER: 0,
        };
      }

      const transactionType = String(
        item.transactionType || ""
      ).toUpperCase();

      if (Object.hasOwn(grouped[date], transactionType)) {
        grouped[date][transactionType] = Number(
          item.totalAmount || 0
        );
      }
    });

    return Object.values(grouped).sort((a, b) =>
      a.transactionDate.localeCompare(b.transactionDate)
    );
  }, [dailyAmountByType]);

  const handleFilterChange = (setter) => (event) => {
    setter(event.target.value);
    setPage(0);
  };

  const resetFilters = () => {
    setFrom(defaultFrom);
    setTo(today);
    setGroupBy("DAY");
    setType("");
    setStatus("");
    setThreshold("10");
    setPage(0);
  };

  const exportTopAccounts = () =>
    exportCSV(topAccounts, "bankflow-top-accounts.csv");

  const exportFailed = () =>
    exportCSV(failedByReason, "bankflow-failed-transactions.csv");

  const exportDailyAmounts = () =>
    exportCSV(dailyAmountByType, "bankflow-daily-amount-by-type.csv");

  const exportThreshold = () =>
    exportCSV(
      accountsAboveThreshold,
      "bankflow-accounts-above-threshold.csv"
    );

  return (
    <div className="space-y-7 pb-10">

      {/* HEADER */}
      <div className="flex flex-col justify-between gap-4 md:flex-row md:items-center">
        <div>
          <div className="flex items-center gap-2 text-sm text-slate-500">
            <BarChart3 size={16} />
            Analytics / Reports
          </div>

          <h1 className="mt-2 text-3xl font-bold tracking-tight text-slate-900">
            Reports
          </h1>

          <p className="mt-2 text-sm text-slate-500">
            Financial performance and transaction intelligence.
          </p>
        </div>

        <button
          onClick={loadAnalytics}
          disabled={loading}
          className="inline-flex items-center justify-center gap-2 rounded-xl border border-slate-200 bg-white px-4 py-2.5 text-sm font-semibold text-slate-700 shadow-sm hover:bg-slate-50 disabled:opacity-50"
        >
          <RefreshCw
            size={16}
            className={loading ? "animate-spin" : ""}
          />
          Refresh
        </button>
      </div>

      {/* GLOBAL FILTERS */}
      <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
        <div className="mb-4 flex items-center gap-2">
          <Filter size={18} className="text-slate-600" />
          <h2 className="font-semibold text-slate-800">
            Report Filters
          </h2>
        </div>

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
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
            Trend Interval
            <select
              value={groupBy}
              onChange={(event) => setGroupBy(event.target.value)}
              className="w-full rounded-xl border border-slate-200 bg-white px-3 py-2.5 outline-none focus:border-slate-500"
            >
              <option value="DAY">Daily</option>
              <option value="WEEK">Weekly</option>
              <option value="MONTH">Monthly</option>
            </select>
          </label>

          <div className="flex items-end">
            <button
              onClick={resetFilters}
              className="flex w-full items-center justify-center gap-2 rounded-xl border border-slate-200 px-4 py-2.5 text-sm font-semibold text-slate-600 hover:bg-slate-50"
            >
              <XCircle size={16} />
              Reset Filters
            </button>
          </div>
        </div>
      </section>

      {error && (
        <div className="flex items-center gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          <XCircle size={18} />
          {error}
        </div>
      )}

      {/* REPORT 1: TOP ACCOUNTS */}
      <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
        <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-start">
          <SectionHeading
            icon={Users}
            title="1. Top 10 Accounts by Transaction Volume"
            description="Accounts ranked by total incoming and outgoing transaction activity."
          />

          <button
            onClick={exportTopAccounts}
            disabled={!topAccounts.length}
            className="inline-flex shrink-0 items-center justify-center gap-2 rounded-xl border border-slate-200 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-40"
          >
            <Download size={15} />
            Export CSV
          </button>
        </div>

        <div className="h-80">
          {topAccounts.length === 0 ? (
            <EmptyState message="No account activity found for this period." />
          ) : (
            <ResponsiveContainer width="100%" height="100%">
              <BarChart
                data={topAccounts}
                layout="vertical"
                margin={{ left: 20, right: 20 }}
              >
                <CartesianGrid strokeDasharray="3 3" horizontal={false} />
                <XAxis type="number" allowDecimals={false} />
                <YAxis
                  type="category"
                  dataKey="accountNo"
                  width={145}
                  tick={{ fontSize: 11 }}
                />
                <Tooltip formatter={(value) => number(value)} />
                <Bar
                  dataKey="transactionCount"
                  name="Transactions"
                  fill="#2563eb"
                  radius={[0, 7, 7, 0]}
                />
              </BarChart>
            </ResponsiveContainer>
          )}
        </div>

        <ReportTable
          records={topAccounts}
          emptyMessage="No account activity found."
          columns={[
            { key: "accountNo", label: "Account Number" },
            {
              key: "transactionCount",
              label: "Transaction Count",
              render: (value) => number(value),
            },
          ]}
        />
      </section>

      {/* REPORT 2: FAILED TRANSACTIONS */}
      <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
        <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-start">
          <SectionHeading
            icon={AlertTriangle}
            title="2. Failed Transactions by Reason"
            description="Failure and rejection reasons with their frequency and attempted amounts."
          />

          <button
            onClick={exportFailed}
            disabled={!failedByReason.length}
            className="inline-flex shrink-0 items-center justify-center gap-2 rounded-xl border border-slate-200 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-40"
          >
            <Download size={15} />
            Export CSV
          </button>
        </div>

        {failedByReason.length > 0 && (
          <div className="mb-6 h-72">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart
                data={failedByReason}
                layout="vertical"
                margin={{ left: 20, right: 20 }}
              >
                <CartesianGrid strokeDasharray="3 3" horizontal={false} />
                <XAxis type="number" allowDecimals={false} />
                <YAxis
                  type="category"
                  dataKey="failureReason"
                  width={190}
                  tick={{ fontSize: 10 }}
                />
                <Tooltip formatter={(value) => number(value)} />
                <Bar
                  dataKey="failureCount"
                  name="Failed Transactions"
                  fill="#dc2626"
                  radius={[0, 7, 7, 0]}
                />
              </BarChart>
            </ResponsiveContainer>
          </div>
        )}

        <ReportTable
          records={failedByReason}
          emptyMessage="No failed or rejected transactions found for this period."
          columns={[
            { key: "failureReason", label: "Failure Reason" },
            {
              key: "failureCount",
              label: "Failure Count",
              render: (value) => number(value),
            },
            {
              key: "totalAmount",
              label: "Attempted Amount",
              render: (value) => money(value),
            },
          ]}
        />
      </section>

      {/* REPORT 3: DAILY AMOUNT BY TYPE */}
      <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
        <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-start">
          <SectionHeading
            icon={BarChart3}
            title="3. Daily Transaction Amount by Type"
            description="Daily monetary volume separated into deposits, withdrawals and transfers."
          />

          <button
            onClick={exportDailyAmounts}
            disabled={!dailyAmountByType.length}
            className="inline-flex shrink-0 items-center justify-center gap-2 rounded-xl border border-slate-200 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-40"
          >
            <Download size={15} />
            Export CSV
          </button>
        </div>

        <div className="h-80">
          {dailyChartData.length === 0 ? (
            <EmptyState message="No daily transaction amounts found for this period." />
          ) : (
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={dailyChartData}>
                <CartesianGrid strokeDasharray="3 3" vertical={false} />
                <XAxis
                  dataKey="transactionDate"
                  tick={{ fontSize: 11 }}
                />
                <YAxis
                  tickFormatter={(value) => `₹${number(value)}`}
                  tick={{ fontSize: 11 }}
                />
                <Tooltip formatter={(value) => money(value)} />
                <Legend />

                <Bar
                  dataKey="DEPOSIT"
                  name="Deposits"
                  fill="#0d9488"
                  radius={[4, 4, 0, 0]}
                />

                <Bar
                  dataKey="WITHDRAWAL"
                  name="Withdrawals"
                  fill="#d97706"
                  radius={[4, 4, 0, 0]}
                />

                <Bar
                  dataKey="TRANSFER"
                  name="Transfers"
                  fill="#2563eb"
                  radius={[4, 4, 0, 0]}
                />
              </BarChart>
            </ResponsiveContainer>
          )}
        </div>

        <ReportTable
          records={dailyAmountByType}
          emptyMessage="No daily transaction data found."
          columns={[
            {
              key: "transactionDate",
              label: "Date",
              render: (value) => dateLabel(value),
            },
            { key: "transactionType", label: "Transaction Type" },
            {
              key: "transactionCount",
              label: "Count",
              render: (value) => number(value),
            },
            {
              key: "totalAmount",
              label: "Total Amount",
              render: (value) => money(value),
            },
          ]}
        />
      </section>

      {/* REPORT 4: ACCOUNTS ABOVE THRESHOLD */}
      <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
        <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-start">
          <SectionHeading
            icon={TrendingUp}
            title="4. Accounts Above Transaction Threshold"
            description="Find accounts whose transaction activity exceeds a configurable limit."
          />

          <button
            onClick={exportThreshold}
            disabled={!accountsAboveThreshold.length}
            className="inline-flex shrink-0 items-center justify-center gap-2 rounded-xl border border-slate-200 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-40"
          >
            <Download size={15} />
            Export CSV
          </button>
        </div>

        <div className="mb-5 flex flex-col gap-3 rounded-xl bg-slate-50 p-4 sm:flex-row sm:items-end">
          <label className="w-full space-y-2 text-sm font-medium text-slate-600 sm:max-w-xs">
            Minimum transaction threshold (N)
            <input
              type="number"
              min="0"
              max="1000000"
              step="1"
              value={threshold}
              onChange={(event) => setThreshold(event.target.value)}
              className="w-full rounded-xl border border-slate-200 bg-white px-3 py-2.5 outline-none focus:border-slate-500"
            />
          </label>

          <button
            onClick={() => {
              setPage(0);
              loadAnalytics();
            }}
            disabled={loading}
            className="inline-flex items-center justify-center gap-2 rounded-xl bg-slate-900 px-5 py-2.5 text-sm font-semibold text-white hover:bg-slate-700 disabled:opacity-50"
          >
            <Search size={16} />
            Apply Threshold
          </button>

          <p className="text-xs text-slate-500 sm:pb-3">
            Showing accounts with more than {threshold || 0} transactions.
          </p>
        </div>

        <ReportTable
          records={accountsAboveThreshold}
          emptyMessage={`No accounts have more than ${threshold || 0} transactions in the selected period.`}
          columns={[
            { key: "accountNo", label: "Account Number" },
            {
              key: "transactionCount",
              label: "Transaction Count",
              render: (value) => number(value),
            },
          ]}
        />
      </section>

      {/* REPORT 5: CUSTOMER HISTORY DIRECTORY */}
      <section className="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm">

        <div className="flex flex-col justify-between gap-4 border-b border-slate-100 p-5 sm:flex-row sm:items-center">
          <div>
            <div className="flex items-center gap-2">
              <Users size={20} className="text-slate-600" />

              <h2 className="text-lg font-bold text-slate-900">
                5. Customer Transaction History
              </h2>
            </div>

            <p className="mt-1 text-sm text-slate-500">
              Select a customer to view their complete financial and transaction report.
            </p>
          </div>

          <button
            onClick={loadCustomers}
            disabled={customerLoading}
            className="inline-flex items-center justify-center gap-2 rounded-xl border border-slate-200 px-4 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50"
          >
            <RefreshCw
              size={15}
              className={customerLoading ? "animate-spin" : ""}
            />
            Refresh Customers
          </button>
        </div>

        {/* CUSTOMER SEARCH */}
        <div className="border-b border-slate-100 bg-slate-50/70 p-5">
          <div className="relative max-w-lg">
            <Search
              size={17}
              className="absolute left-3 top-1/2 -translate-y-1/2 text-slate-400"
            />

            <input
              type="text"
              value={customerSearch}
              onChange={(event) =>
                setCustomerSearch(event.target.value)
              }
              placeholder="Search by customer name, ID or account number..."
              className="w-full rounded-xl border border-slate-200 bg-white py-3 pl-10 pr-4 text-sm outline-none focus:border-slate-500"
            />
          </div>
        </div>

        {customerError && (
          <div className="m-5 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
            {customerError}
          </div>
        )}

        {/* CUSTOMER METRICS */}
        <div className="grid grid-cols-1 gap-4 p-5 sm:grid-cols-3">
          <MetricCard
            title="Total Customers"
            value={number(customers.length)}
            subtitle="Customers with linked accounts"
            icon={Users}
          />

          <MetricCard
            title="Total Accounts"
            value={number(
              customers.reduce(
                (total, customer) =>
                  total + customer.accounts.length,
                0
              )
            )}
            subtitle="Accounts across listed customers"
            icon={Activity}
          />

          <MetricCard
            title="Combined Balance"
            value={money(
              customers.reduce(
                (total, customer) =>
                  total + customer.totalBalance,
                0
              )
            )}
            subtitle="Total balance across listed accounts"
            icon={IndianRupee}
          />
        </div>

        {/* CUSTOMER TABLE */}
        <div className="overflow-x-auto">
          <table className="w-full min-w-[750px] text-left text-sm">
            <thead className="bg-slate-50 text-xs uppercase tracking-wide text-slate-500">
              <tr>
                <th className="px-5 py-4">Customer</th>
                <th className="px-5 py-4">Customer ID</th>
                <th className="px-5 py-4">Accounts</th>
                <th className="px-5 py-4">Total Balance</th>
                <th className="px-5 py-4 text-right">Action</th>
              </tr>
            </thead>

            <tbody className="divide-y divide-slate-100">
              {customerLoading ? (
                <tr>
                  <td
                    colSpan="5"
                    className="px-5 py-12 text-center text-slate-500"
                  >
                    Loading customers...
                  </td>
                </tr>
              ) : filteredCustomers.length === 0 ? (
                <tr>
                  <td
                    colSpan="5"
                    className="px-5 py-12 text-center text-slate-500"
                  >
                    {customerSearch
                      ? "No customers match your search."
                      : "No customer accounts found."}
                  </td>
                </tr>
              ) : (
                filteredCustomers.map((customer) => (
                  <tr
                    key={customer.customerId}
                    className="transition hover:bg-slate-50"
                  >
                    <td className="px-5 py-4">
                      <div className="font-semibold text-slate-900">
                        {customer.customerName}
                      </div>

                      <div className="mt-1 text-xs text-slate-400">
                        BankFlow Customer
                      </div>
                    </td>

                    <td className="px-5 py-4 font-medium text-slate-600">
                      #{customer.customerId}
                    </td>

                    <td className="px-5 py-4 text-slate-600">
                      {customer.accounts.length}
                    </td>

                    <td className="px-5 py-4 font-semibold text-slate-900">
                      {money(customer.totalBalance)}
                    </td>

                    <td className="px-5 py-4 text-right">
                      <button
                        onClick={() =>
                          navigate(
                            `/admin/customers/${customer.customerId}/report`
                          )
                        }
                        className="inline-flex items-center gap-2 rounded-lg bg-slate-900 px-4 py-2 text-xs font-semibold text-white transition hover:bg-slate-700"
                      >
                        View Report
                        <ChevronRight size={15} />
                      </button>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        <div className="border-t border-slate-100 px-5 py-4 text-xs text-slate-400">
          Showing {number(filteredCustomers.length)} of{" "}
          {number(customers.length)} customers.
        </div>
      </section>

      <p className="text-center text-xs text-slate-400">
        Reports are calculated from database transaction records.
        Benchmark accounts and transactions are excluded.
      </p>
    </div>
  );
}
