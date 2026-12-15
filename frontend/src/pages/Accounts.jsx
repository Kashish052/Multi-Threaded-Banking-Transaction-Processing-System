
import { useEffect, useState } from "react";
import { Search, Plus, Eye, MoreHorizontal } from "lucide-react";
import api from "../services/api";

const formatAmount = (amount) =>
  new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    maximumFractionDigits: 2,
  }).format(Number(amount));

export default function Accounts() {
  const [accounts, setAccounts] = useState([]);
  const [search, setSearch] = useState("");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    const fetchAccounts = async () => {
      try {
        const response = await api.get("/accounts");
        setAccounts(response.data);
      } catch (err) {
        console.error("Failed to fetch accounts:", err);
        setError("Unable to load accounts.");
      } finally {
        setLoading(false);
      }
    };

    fetchAccounts();
  }, []);

  const filteredAccounts = accounts.filter((account) =>
    `${account.accountId} ${account.customer} ${account.type} ${account.status}`
      .toLowerCase()
      .includes(search.toLowerCase())
  );

  const totalAccounts = accounts.length;
  const activeAccounts = accounts.filter(
    (account) => account.status === "ACTIVE"
  ).length;
  const inactiveAccounts = accounts.filter(
    (account) => account.status !== "ACTIVE"
  ).length;

  return (
    <div className="space-y-7">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Accounts</h1>
          <p className="mt-1 text-sm text-gray-500">
            Manage and monitor customer bank accounts.
          </p>
        </div>

        <button
          disabled
          title="Account creation is not implemented yet"
          className="flex cursor-not-allowed items-center gap-2 rounded-xl bg-[#171717] px-5 py-3 text-sm font-semibold text-white opacity-70"
        >
          <Plus size={18} />
          Add Account
        </button>
      </div>

      <div className="grid gap-5 sm:grid-cols-3">
        {[
          ["Total Accounts", totalAccounts],
          ["Active Accounts", activeAccounts],
          ["Inactive Accounts", inactiveAccounts],
        ].map(([label, value]) => (
          <div
            key={label}
            className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm"
          >
            <p className="text-sm text-gray-500">{label}</p>
            <h2 className="mt-3 text-2xl font-bold text-gray-900">
              {loading ? "—" : value.toLocaleString("en-IN")}
            </h2>
          </div>
        ))}
      </div>

      <div className="overflow-hidden rounded-2xl border border-gray-100 bg-white shadow-sm">
        <div className="flex flex-wrap items-center justify-between gap-4 border-b border-gray-100 p-6">
          <h2 className="text-lg font-bold text-gray-900">All Accounts</h2>

          <div className="flex items-center gap-2 rounded-xl border border-gray-200 bg-gray-50 px-3 py-2">
            <Search size={17} className="text-gray-400" />
            <input
              value={search}
              onChange={(event) => setSearch(event.target.value)}
              placeholder="Search accounts..."
              className="w-48 bg-transparent text-sm outline-none"
            />
          </div>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left">
            <thead className="bg-gray-50 text-xs uppercase text-gray-500">
              <tr>
                {[
                  "Account ID",
                  "Customer",
                  "Account Type",
                  "Balance",
                  "Status",
                  "Action",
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
                  <td colSpan="6" className="px-6 py-10 text-center text-sm text-gray-500">
                    Loading accounts...
                  </td>
                </tr>
              ) : error ? (
                <tr>
                  <td colSpan="6" className="px-6 py-10 text-center text-sm text-red-600">
                    {error}
                  </td>
                </tr>
              ) : filteredAccounts.length === 0 ? (
                <tr>
                  <td colSpan="6" className="px-6 py-10 text-center text-sm text-gray-500">
                    No accounts found.
                  </td>
                </tr>
              ) : (
                filteredAccounts.map((account) => (
                  <tr key={account.accountId} className="hover:bg-gray-50">
                    <td className="px-6 py-4 text-sm font-semibold text-gray-800">
                      {account.accountId}
                    </td>
                    <td className="px-6 py-4 text-sm text-gray-700">
                      {account.customer}
                    </td>
                    <td className="px-6 py-4 text-sm text-gray-600">
                      {account.type}
                    </td>
                    <td className="px-6 py-4 text-sm font-semibold text-gray-800">
                      {formatAmount(account.balance)}
                    </td>
                    <td className="px-6 py-4">
                      <span
                        className={`rounded-full px-3 py-1 text-xs font-semibold ${
                          account.status === "ACTIVE"
                            ? "bg-green-50 text-green-700"
                            : "bg-red-50 text-red-600"
                        }`}
                      >
                        {account.status === "ACTIVE" ? "Active" : "Inactive"}
                      </span>
                    </td>
                    <td className="px-6 py-4">
                      <button
                        title="View account"
                        className="rounded-lg p-2 text-gray-500 hover:bg-gray-100"
                      >
                        <Eye size={17} />
                      </button>
                      <button
                        title="More options"
                        className="rounded-lg p-2 text-gray-500 hover:bg-gray-100"
                      >
                        <MoreHorizontal size={17} />
                      </button>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        <p className="border-t border-gray-100 px-6 py-4 text-xs text-gray-500">
          Showing {loading ? 0 : filteredAccounts.length} of{" "}
          {loading ? 0 : accounts.length} accounts
        </p>
      </div>
    </div>
  );
}
