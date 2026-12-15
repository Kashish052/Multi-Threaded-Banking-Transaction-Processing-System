
import { useCallback, useEffect, useState } from "react";
import {
  Search,
  Download,
  Filter,
  RefreshCw,
  Loader2,
  ChevronLeft,
  ChevronRight,
} from "lucide-react";
import api from "../services/api";

const PAGE_SIZE = 20;

const formatAmount = (amount) =>
  new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    minimumFractionDigits: 2,
  }).format(Number(amount || 0));

const formatDate = (value) => {
  if (!value) return "N/A";

  const date = new Date(value);

  if (Number.isNaN(date.getTime())) return "N/A";

  return date.toLocaleString("en-IN", {
    day: "2-digit",
    month: "short",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  });
};

const getStatusLabel = (status) => {
  switch (status?.toUpperCase()) {
    case "SUCCESS":
      return "Successful";
    case "FAILED":
      return "Failed";
    case "REJECTED":
      return "Rejected";
    default:
      return status || "Unknown";
  }
};

const getAccount = (transaction) => {
  if (transaction.sourceAccount && transaction.destinationAccount) {
    return `${transaction.sourceAccount} → ${transaction.destinationAccount}`;
  }

  return (
    transaction.sourceAccount ||
    transaction.destinationAccount ||
    "N/A"
  );
};

const getStatusStyle = (status) => {
  switch (status?.toUpperCase()) {
    case "SUCCESS":
      return "bg-green-50 text-green-700";
    case "FAILED":
      return "bg-red-50 text-red-600";
    case "REJECTED":
      return "bg-orange-50 text-orange-700";
    default:
      return "bg-gray-100 text-gray-600";
  }
};

export default function TransactionHistory() {
  console.log("TRANSACTION HISTORY COMPONENT LOADED");

  const [transactions, setTransactions] = useState([]);
  const [search, setSearch] = useState("");
  const [typeFilter, setTypeFilter] = useState("All");
  const [statusFilter, setStatusFilter] = useState("All");

  const [page, setPage] = useState(0);
  const [totalTransactions, setTotalTransactions] = useState(0);
  const [totalPages, setTotalPages] = useState(0);

  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState("");

  // FETCH PAGINATED TRANSACTIONS

  const fetchTransactions = useCallback(async () => {
    console.log("FETCHING TRANSACTIONS FROM API", { page });

    setIsLoading(true);
    setError("");

    try {
      const response = await api.get("/transactions", {
        params: {
          page,
          size: PAGE_SIZE,
        },
      });

      const data = response.data;

      console.log("TRANSACTION API RESPONSE:", data);
      console.log("TRANSACTIONS RECEIVED:", data?.transactions);
      console.log(
        "IS TRANSACTIONS ARRAY:",
        Array.isArray(data?.transactions)
      );

      if (!Array.isArray(data?.transactions)) {
        throw new Error("Invalid API response: transactions is not an array.");
      }

      setTransactions(data.transactions);
      setTotalTransactions(Number(data.totalTransactions) || 0);
      setTotalPages(Number(data.totalPages) || 0);
    } catch (err) {
      console.error("TRANSACTION HISTORY ERROR:", err);

      setError(
        err.response?.data?.message ||
        err.message ||
        "Unable to load transaction history."
      );

      setTransactions([]);
      setTotalTransactions(0);
      setTotalPages(0);
    } finally {
      setIsLoading(false);
    }
  }, [page]);

  useEffect(() => {
    console.log("TRANSACTION HISTORY FETCH EFFECT RUNNING");
    fetchTransactions();
  }, [fetchTransactions]);

  // SEARCH AND FILTER

  const filteredTransactions = transactions.filter((transaction) => {
    const id = transaction.transactionId || "";
    const account = getAccount(transaction);
    const transactionType = transaction.transactionType || "";
    const status = getStatusLabel(transaction.status);

    const matchesSearch = `${id} ${account}`
      .toLowerCase()
      .includes(search.toLowerCase());

    const matchesType =
      typeFilter === "All" ||
      transactionType.toUpperCase() === typeFilter.toUpperCase();

    const matchesStatus =
      statusFilter === "All" || status === statusFilter;

    return matchesSearch && matchesType && matchesStatus;
  });

  // STATISTICS

  const successfulCount = transactions.filter(
    (t) => t.status?.toUpperCase() === "SUCCESS"
  ).length;

  const failedCount = transactions.filter(
    (t) =>
      ["FAILED", "REJECTED"].includes(t.status?.toUpperCase())
  ).length;

  // PAGINATION

  const handlePrevious = () => {
    if (page > 0) {
      setPage((previous) => previous - 1);
    }
  };

  const handleNext = () => {
    if (page + 1 < totalPages) {
      setPage((previous) => previous + 1);
    }
  };

  const handleRefresh = () => {
    fetchTransactions();
  };

  // EXPORT CSV

  const handleExport = () => {
    const headers = [
      "Transaction ID",
      "Account",
      "Type",
      "Amount",
      "Date",
      "Status",
    ];

    const rows = filteredTransactions.map((t) => [
      t.transactionId,
      getAccount(t),
      t.transactionType,
      t.amount,
      formatDate(t.createdAt),
      getStatusLabel(t.status),
    ]);

    const csv = [headers, ...rows]
      .map((row) =>
        row
          .map((value) =>
            `"${String(value ?? "").replace(/"/g, '""')}"`
          )
          .join(",")
      )
      .join("\n");

    const blob = new Blob(["\uFEFF" + csv], {
      type: "text/csv;charset=utf-8;",
    });

    const url = URL.createObjectURL(blob);
    const link = document.createElement("a");

    link.href = url;
    link.download = `bankflow-transactions-page-${page + 1}.csv`;
    link.click();

    URL.revokeObjectURL(url);
  };

  const startRecord =
    totalTransactions === 0 ? 0 : page * PAGE_SIZE + 1;

  const endRecord = Math.min(
    (page + 1) * PAGE_SIZE,
    totalTransactions
  );

  console.log("CURRENT TRANSACTION STATE:", {
    transactionCount: transactions.length,
    filteredCount: filteredTransactions.length,
    totalTransactions,
    page,
    totalPages,
    isLoading,
    error,
  });

  return (
    <div className="space-y-7">

      {/* HEADER */}

      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">
            Transaction History
          </h1>

          <p className="mt-1 text-sm text-gray-500">
            View, search and filter customer transaction records.
          </p>
        </div>

        <div className="flex gap-3">
          <button
            onClick={handleRefresh}
            disabled={isLoading}
            className="flex items-center gap-2 rounded-xl border border-gray-200 px-4 py-3 text-sm font-semibold text-gray-700 hover:bg-gray-50 disabled:opacity-50"
          >
            <RefreshCw
              size={17}
              className={isLoading ? "animate-spin" : ""}
            />
            Refresh
          </button>

          <button
            onClick={handleExport}
            disabled={filteredTransactions.length === 0 || isLoading}
            className="flex items-center gap-2 rounded-xl bg-[#171717] px-5 py-3 text-sm font-semibold text-white hover:bg-gray-700 disabled:cursor-not-allowed disabled:opacity-50"
          >
            <Download size={17} />
            Export CSV
          </button>
        </div>
      </div>

      {/* STATISTICS */}

      <div className="grid gap-5 sm:grid-cols-3">
        <div className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm">
          <p className="text-sm text-gray-500">Total Transactions</p>
          <h2 className="mt-3 text-2xl font-bold text-gray-900">
            {totalTransactions.toLocaleString("en-IN")}
          </h2>
        </div>

        <div className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm">
          <p className="text-sm text-gray-500">
            Successful (Current Page)
          </p>
          <h2 className="mt-3 text-2xl font-bold text-green-600">
            {successfulCount}
          </h2>
        </div>

        <div className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm">
          <p className="text-sm text-gray-500">
            Failed (Current Page)
          </p>
          <h2 className="mt-3 text-2xl font-bold text-red-500">
            {failedCount}
          </h2>
        </div>
      </div>

      {/* TRANSACTION TABLE */}

      <div className="overflow-hidden rounded-2xl border border-gray-100 bg-white shadow-sm">

        <div className="flex flex-wrap items-center justify-between gap-4 border-b border-gray-100 p-6">
          <div>
            <h2 className="text-lg font-bold text-gray-900">
              All Transactions
            </h2>

            <p className="mt-1 text-xs text-gray-500">
              Live records from the banking database
            </p>
          </div>

          {/* SEARCH AND FILTER */}

          <div className="flex flex-wrap items-center gap-3">
            <div className="flex items-center gap-2 rounded-xl border border-gray-200 bg-gray-50 px-3 py-2">
              <Search size={16} className="text-gray-400" />

              <input
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder="Search ID or account..."
                className="w-44 bg-transparent text-sm outline-none"
              />
            </div>

            <select
              value={typeFilter}
              onChange={(e) => setTypeFilter(e.target.value)}
              className="rounded-xl border border-gray-200 bg-white px-3 py-2 text-sm outline-none"
            >
              <option value="All">All Types</option>
              <option value="Deposit">Deposit</option>
              <option value="Withdrawal">Withdrawal</option>
              <option value="Transfer">Transfer</option>
            </select>

            <select
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value)}
              className="rounded-xl border border-gray-200 bg-white px-3 py-2 text-sm outline-none"
            >
              <option value="All">All Statuses</option>
              <option value="Successful">Successful</option>
              <option value="Failed">Failed</option>
              <option value="Rejected">Rejected</option>
            </select>

            <Filter size={18} className="text-gray-400" />
          </div>
        </div>

        {/* TABLE */}

        <div className="overflow-x-auto">
          <table className="w-full text-left">
            <thead className="bg-gray-50 text-xs uppercase text-gray-500">
              <tr>
                {[
                  "Transaction ID",
                  "Account",
                  "Type",
                  "Amount",
                  "Date",
                  "Status",
                ].map((heading) => (
                  <th
                    key={heading}
                    className="px-6 py-4 font-semibold"
                  >
                    {heading}
                  </th>
                ))}
              </tr>
            </thead>

            <tbody className="divide-y divide-gray-100">
              {isLoading ? (
                <tr>
                  <td colSpan="6" className="px-6 py-12 text-center">
                    <div className="flex items-center justify-center gap-2 text-sm text-gray-500">
                      <Loader2 size={18} className="animate-spin" />
                      Loading transaction records...
                    </div>
                  </td>
                </tr>
              ) : error ? (
                <tr>
                  <td colSpan="6" className="px-6 py-12 text-center">
                    <p className="text-sm text-red-600">{error}</p>

                    <button
                      onClick={handleRefresh}
                      className="mt-3 text-sm font-semibold text-gray-900 underline"
                    >
                      Try again
                    </button>
                  </td>
                </tr>
              ) : filteredTransactions.length === 0 ? (
                <tr>
                  <td
                    colSpan="6"
                    className="px-6 py-12 text-center text-sm text-gray-500"
                  >
                    {transactions.length === 0
                      ? "No customer transactions available yet."
                      : "No transactions match your filters."}
                  </td>
                </tr>
              ) : (
                filteredTransactions.map((t) => (
                  <tr
                    key={t.transactionId}
                    className="transition hover:bg-gray-50"
                  >
                    <td className="max-w-[260px] break-all px-6 py-4 text-sm font-semibold text-gray-800">
                      {t.transactionId}
                    </td>

                    <td className="px-6 py-4 text-sm text-gray-600">
                      {getAccount(t)}
                    </td>

                    <td className="px-6 py-4 text-sm text-gray-700">
                      {t.transactionType}
                    </td>

                    <td className="whitespace-nowrap px-6 py-4 text-sm font-semibold text-gray-800">
                      {formatAmount(t.amount)}
                    </td>

                    <td className="whitespace-nowrap px-6 py-4 text-sm text-gray-500">
                      {formatDate(t.createdAt)}
                    </td>

                    <td className="px-6 py-4">
                      <span
                        className={`whitespace-nowrap rounded-full px-3 py-1 text-xs font-semibold ${getStatusStyle(t.status)}`}
                      >
                        {getStatusLabel(t.status)}
                      </span>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        {/* PAGINATION */}

        <div className="flex flex-wrap items-center justify-between gap-4 border-t border-gray-100 px-6 py-4">
          <p className="text-xs text-gray-500">
            Showing {isLoading ? 0 : startRecord}–
            {isLoading ? 0 : endRecord} of{" "}
            {totalTransactions.toLocaleString("en-IN")} transactions
            {search || typeFilter !== "All" || statusFilter !== "All"
              ? " (filters apply to this page)"
              : ""}
          </p>

          <div className="flex items-center gap-3">
            <span className="text-xs text-gray-500">
              Page {totalPages === 0 ? 0 : page + 1} of {totalPages}
            </span>

            <button
              onClick={handlePrevious}
              disabled={page === 0 || isLoading}
              className="flex items-center gap-1 rounded-lg border border-gray-200 px-3 py-2 text-sm font-medium text-gray-700 hover:bg-gray-50 disabled:cursor-not-allowed disabled:opacity-40"
            >
              <ChevronLeft size={16} />
              Previous
            </button>

            <button
              onClick={handleNext}
              disabled={page + 1 >= totalPages || isLoading}
              className="flex items-center gap-1 rounded-lg border border-gray-200 px-3 py-2 text-sm font-medium text-gray-700 hover:bg-gray-50 disabled:cursor-not-allowed disabled:opacity-40"
            >
              Next
              <ChevronRight size={16} />
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
