
import { useEffect, useState } from "react";
import {
  ArrowUpRight,
  ArrowDownLeft,
  ArrowLeftRight,
} from "lucide-react";
import api from "../services/api";

const icons = {
  DEPOSIT: ArrowDownLeft,
  WITHDRAWAL: ArrowUpRight,
  TRANSFER: ArrowLeftRight,
};

const formatAmount = (amount) =>
  new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    maximumFractionDigits: 2,
  }).format(Number(amount));

const formatDate = (date) =>
  date
    ? new Date(date).toLocaleDateString("en-IN", {
        day: "2-digit",
        month: "short",
        year: "numeric",
      })
    : "—";

const formatStatus = (status) => {
  if (status === "SUCCESS") return "Successful";
  if (status === "FAILED") return "Failed";
  if (status === "REJECTED") return "Rejected";
  return status || "Unknown";
};

export default function RecentTransactions() {
  const [transactions, setTransactions] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    const fetchTransactions = async () => {
      try {
        const response = await api.get("/dashboard/recent-transactions");
        setTransactions(response.data);
      } catch (err) {
        console.error("Failed to fetch recent transactions:", err);
        setError("Unable to load recent transactions.");
      } finally {
        setLoading(false);
      }
    };

    fetchTransactions();
  }, []);

  return (
    <div className="overflow-hidden rounded-2xl border border-gray-100 bg-white shadow-sm">
      <div className="flex items-center justify-between border-b border-gray-100 p-6">
        <h2 className="text-lg font-bold text-gray-900">
          Recent Transactions
        </h2>
        <button className="text-sm font-semibold text-gray-600 hover:text-black">
          View All
        </button>
      </div>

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
                <th key={heading} className="px-6 py-4 font-semibold">
                  {heading}
                </th>
              ))}
            </tr>
          </thead>

          <tbody className="divide-y divide-gray-100">
            {loading ? (
              <tr>
                <td colSpan="6" className="px-6 py-8 text-center text-sm text-gray-500">
                  Loading transactions...
                </td>
              </tr>
            ) : error ? (
              <tr>
                <td colSpan="6" className="px-6 py-8 text-center text-sm text-red-600">
                  {error}
                </td>
              </tr>
            ) : transactions.length === 0 ? (
              <tr>
                <td colSpan="6" className="px-6 py-8 text-center text-sm text-gray-500">
                  No transactions found.
                </td>
              </tr>
            ) : (
              transactions.map((transaction) => {
                const type = transaction.transactionType?.toUpperCase();
                const Icon = icons[type] || ArrowLeftRight;

                const account =
                  type === "TRANSFER"
                    ? `${transaction.sourceAccount} → ${transaction.destinationAccount}`
                    : transaction.sourceAccount || transaction.destinationAccount || "—";

                const status = formatStatus(transaction.status);

                return (
                  <tr
                    key={transaction.transactionId}
                    className="hover:bg-gray-50"
                  >
                    <td className="px-6 py-4 text-sm font-semibold text-gray-800">
                      {transaction.transactionId}
                    </td>

                    <td className="px-6 py-4 text-sm text-gray-600">
                      {account}
                    </td>

                    <td className="px-6 py-4">
                      <div className="flex items-center gap-2 text-sm text-gray-700">
                        <Icon size={17} />
                        {type
                          ? type.charAt(0) + type.slice(1).toLowerCase()
                          : "—"}
                      </div>
                    </td>

                    <td className="px-6 py-4 text-sm font-semibold text-gray-800">
                      {formatAmount(transaction.amount)}
                    </td>

                    <td className="px-6 py-4 text-sm text-gray-500">
                      {formatDate(transaction.createdAt)}
                    </td>

                    <td className="px-6 py-4">
                      <span
                        className={`rounded-full px-3 py-1 text-xs font-semibold ${
                          status === "Successful"
                            ? "bg-green-50 text-green-700"
                            : status === "Failed" || status === "Rejected"
                            ? "bg-red-50 text-red-600"
                            : "bg-yellow-50 text-yellow-700"
                        }`}
                      >
                        {status}
                      </span>
                    </td>
                  </tr>
                );
              })
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
}
