
import { useState } from "react";
import {
  ArrowDownLeft,
  ArrowUpRight,
  ArrowLeftRight,
  Wallet,
  CheckCircle2,
  Loader2,
} from "lucide-react";

import { processTransaction } from "../services/api";

export default function Transactions() {
  const [type, setType] = useState("DEPOSIT");
  const [source, setSource] = useState("");
  const [destination, setDestination] = useState("");
  const [amount, setAmount] = useState("");
  const [message, setMessage] = useState(null);
  const [result, setResult] = useState(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  const transactionTypes = [
    { id: "DEPOSIT", label: "Deposit", icon: ArrowDownLeft },
    { id: "WITHDRAWAL", label: "Withdrawal", icon: ArrowUpRight },
    { id: "TRANSFER", label: "Transfer", icon: ArrowLeftRight },
  ];

  // =====================================================
  // PROCESS TRANSACTION
  // =====================================================

  const handleSubmit = async (event) => {
    event.preventDefault();

    if (isSubmitting) return;

    setMessage(null);
    setResult(null);

    const cleanSource = source.trim();
    const cleanDestination = destination.trim();
    const numericAmount = Number(amount);

    if (
      !amount ||
      !Number.isFinite(numericAmount) ||
      numericAmount <= 0
    ) {
      setMessage({
        type: "error",
        text: "Please enter a valid amount.",
      });
      return;
    }

    if (!/^\d+(\.\d{1,2})?$/.test(amount)) {
      setMessage({
        type: "error",
        text: "Amount must have at most two decimal places.",
      });
      return;
    }

    if (type === "DEPOSIT" && !cleanDestination) {
      setMessage({
        type: "error",
        text: "Please enter the destination account.",
      });
      return;
    }

    if (type === "WITHDRAWAL" && !cleanSource) {
      setMessage({
        type: "error",
        text: "Please enter the source account.",
      });
      return;
    }

    if (type === "TRANSFER") {
      if (!cleanSource || !cleanDestination) {
        setMessage({
          type: "error",
          text: "Please enter both account numbers.",
        });
        return;
      }

      if (cleanSource === cleanDestination) {
        setMessage({
          type: "error",
          text: "Source and destination accounts must be different.",
        });
        return;
      }
    }

    const transaction = {
      transactionId: crypto.randomUUID(),
      sourceAccount: type === "DEPOSIT" ? null : cleanSource,
      destinationAccount:
        type === "WITHDRAWAL" ? null : cleanDestination,
      amount: amount,
      type: type,
    };

    setIsSubmitting(true);

    try {
      const response = await processTransaction(transaction);

      setResult(response);

      const successful =
        response.status?.toUpperCase() === "SUCCESS";

      setMessage({
        type: successful ? "success" : "error",
        text:
          response.reason ||
          (successful
            ? "Transaction processed successfully."
            : "Transaction could not be completed."),
      });

      if (successful) {
        setAmount("");
        setSource("");
        setDestination("");
      }

    } catch (error) {
      const errorMessage =
        error.response?.data?.message ||
        error.response?.data?.error ||
        error.message ||
        "Unable to process transaction.";

      setMessage({
        type: "error",
        text: errorMessage,
      });

    } finally {
      setIsSubmitting(false);
    }
  };

  // =====================================================
  // FORMAT CURRENCY
  // =====================================================

  const formatCurrency = (value) => {
    if (value === null || value === undefined) {
      return "N/A";
    }

    return new Intl.NumberFormat("en-IN", {
      style: "currency",
      currency: "INR",
      minimumFractionDigits: 2,
    }).format(Number(value));
  };

  const successful = result?.status?.toUpperCase() === "SUCCESS";

  // =====================================================
  // UI
  // =====================================================

  return (
    <div className="space-y-7">

      <div>
        <h1 className="text-2xl font-bold text-gray-900">
          Transactions
        </h1>

        <p className="mt-1 text-sm text-gray-500">
          Initiate and manage banking transactions.
        </p>
      </div>

      <div className="grid gap-6 lg:grid-cols-[1.5fr_1fr]">

        {/* TRANSACTION FORM */}

        <div className="rounded-2xl border border-gray-100 bg-white p-7 shadow-sm">

          <h2 className="text-lg font-bold text-gray-900">
            New Transaction
          </h2>

          <p className="mt-1 text-sm text-gray-500">
            Select a transaction type and enter the account details.
          </p>

          {/* TRANSACTION TYPES */}

          <div className="mt-6 grid grid-cols-3 gap-3">

            {transactionTypes.map((item) => {
              const Icon = item.icon;
              const selected = type === item.id;

              return (
                <button
                  key={item.id}
                  type="button"
                  disabled={isSubmitting}
                  onClick={() => {
                    setType(item.id);
                    setMessage(null);
                    setResult(null);
                  }}
                  className={`flex flex-col items-center gap-2 rounded-xl border p-4 text-sm font-semibold transition ${
                    selected
                      ? "border-gray-900 bg-gray-900 text-white"
                      : "border-gray-200 text-gray-600 hover:bg-gray-50"
                  }`}
                >
                  <Icon size={22} />
                  {item.label}
                </button>
              );
            })}

          </div>

          {/* FORM */}

          <form onSubmit={handleSubmit} className="mt-7 space-y-5">

            {(type === "WITHDRAWAL" || type === "TRANSFER") && (
              <div>
                <label className="mb-2 block text-sm font-medium text-gray-700">
                  Source Account
                </label>

                <input
                  value={source}
                  onChange={(e) => setSource(e.target.value)}
                  placeholder="Enter source account number"
                  required
                  disabled={isSubmitting}
                  className="w-full rounded-xl border border-gray-200 px-4 py-3 text-sm outline-none focus:border-gray-900"
                />
              </div>
            )}

            {(type === "DEPOSIT" || type === "TRANSFER") && (
              <div>
                <label className="mb-2 block text-sm font-medium text-gray-700">
                  Destination Account
                </label>

                <input
                  value={destination}
                  onChange={(e) => setDestination(e.target.value)}
                  placeholder="Enter destination account number"
                  required
                  disabled={isSubmitting}
                  className="w-full rounded-xl border border-gray-200 px-4 py-3 text-sm outline-none focus:border-gray-900"
                />
              </div>
            )}

            <div>
              <label className="mb-2 block text-sm font-medium text-gray-700">
                Amount (INR)
              </label>

              <div className="relative">
                <span className="absolute left-4 top-1/2 -translate-y-1/2 text-gray-500">
                  ₹
                </span>

                <input
                  type="number"
                  min="0.01"
                  step="0.01"
                  value={amount}
                  onChange={(e) => setAmount(e.target.value)}
                  placeholder="0.00"
                  required
                  disabled={isSubmitting}
                  className="w-full rounded-xl border border-gray-200 py-3 pl-9 pr-4 text-sm outline-none focus:border-gray-900"
                />
              </div>
            </div>

            {/* MESSAGE */}

            {message && (
              <div
                className={`rounded-xl p-4 text-sm ${
                  message.type === "success"
                    ? "bg-green-50 text-green-700"
                    : "bg-red-50 text-red-600"
                }`}
              >
                {message.text}
              </div>
            )}

            {/* RECEIPT */}

            {result && (
              <div className="rounded-xl border border-gray-200 bg-gray-50 p-4">

                <div className="mb-3 flex items-center justify-between gap-3">
                  <h3 className="font-semibold text-gray-900">
                    Transaction Receipt
                  </h3>

                  <span
                    className={`rounded-full px-3 py-1 text-xs font-semibold ${
                      successful
                        ? "bg-green-100 text-green-700"
                        : "bg-red-100 text-red-700"
                    }`}
                  >
                    {result.status || "UNKNOWN"}
                  </span>
                </div>

                <div className="space-y-3 text-sm">

                  <div className="flex justify-between gap-3">
                    <span className="text-gray-500">
                      Transaction ID
                    </span>

                    <span className="break-all text-right font-medium text-gray-900">
                      {result.transactionId || "N/A"}
                    </span>
                  </div>

                  <div className="flex justify-between">
                    <span className="text-gray-500">
                      Source Balance
                    </span>

                    <span className="font-semibold text-gray-900">
                      {formatCurrency(result.sourceBalance)}
                    </span>
                  </div>

                  <div className="flex justify-between">
                    <span className="text-gray-500">
                      Destination Balance
                    </span>

                    <span className="font-semibold text-gray-900">
                      {formatCurrency(result.destinationBalance)}
                    </span>
                  </div>

                  <div className="flex justify-between">
                    <span className="text-gray-500">
                      Processing Time
                    </span>

                    <span className="font-semibold text-gray-900">
                      {result.durationMillis ?? "N/A"} ms
                    </span>
                  </div>

                </div>
              </div>
            )}

            {/* SUBMIT */}

            <button
              type="submit"
              disabled={isSubmitting}
              className="flex w-full items-center justify-center gap-2 rounded-xl bg-[#171717] px-5 py-3.5 text-sm font-semibold text-white transition hover:bg-gray-700 disabled:cursor-not-allowed disabled:opacity-60"
            >
              {isSubmitting ? (
                <>
                  <Loader2 size={18} className="animate-spin" />
                  Processing...
                </>
              ) : (
                <>
                  <CheckCircle2 size={18} />
                  Submit Transaction
                </>
              )}
            </button>

          </form>
        </div>

        {/* RIGHT SIDEBAR */}

        <div className="space-y-5">

          <div className="rounded-2xl bg-[#171717] p-6 text-white shadow-sm">

            <div className="flex items-center justify-between">
              <p className="text-sm text-gray-400">
                Transaction Processing
              </p>

              <Wallet size={22} className="text-gray-300" />
            </div>

            <h2 className="mt-5 text-2xl font-bold">
              BANKFLOW
            </h2>

            <p className="mt-2 text-sm text-gray-400">
              Secure banking transaction management.
            </p>

            <div className="mt-6 border-t border-gray-700 pt-4">

              <div className="flex items-center gap-2 text-sm text-green-400">
                <span className="h-2 w-2 rounded-full bg-green-500" />
                API Connected
              </div>

              <p className="mt-2 text-xs text-gray-500">
                Transactions are processed by the Java backend and stored in MySQL.
              </p>

            </div>
          </div>

          <div className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm">

            <h3 className="font-bold text-gray-900">
              Transaction Guidelines
            </h3>

            <ul className="mt-4 space-y-3 text-sm text-gray-600">
              <li>• Enter a valid account number.</li>
              <li>• Transaction amount must be greater than zero.</li>
              <li>• Amount supports up to two decimal places.</li>
              <li>• Source and destination must differ for transfers.</li>
              <li>• Withdrawals require sufficient account balance.</li>
            </ul>

          </div>

        </div>

      </div>
    </div>
  );
}
