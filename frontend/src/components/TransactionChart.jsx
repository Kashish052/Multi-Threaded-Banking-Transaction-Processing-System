
import { useEffect, useState } from "react";

import {
  ResponsiveContainer,
  AreaChart,
  Area,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  PieChart,
  Pie,
  Cell,
} from "recharts";

import api from "../services/api";

const COLORS = ["#202020", "#777777", "#D1D5DB"];

const formatNumber = (value) =>
  Number(value ?? 0).toLocaleString("en-IN");

const formatDate = (date) =>
  new Date(`${date}T00:00:00`).toLocaleDateString("en-IN", {
    day: "2-digit",
    month: "short",
  });

export function TransactionVolume() {
  const [volumeData, setVolumeData] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    const fetchVolume = async () => {
      try {
        const response = await api.get("/dashboard/volume");

        setVolumeData(
          response.data.map((item) => ({
            ...item,
            day: formatDate(item.day),
          }))
        );
      } catch (err) {
        console.error("Transaction volume error:", err);
        setError("Unable to load transaction volume.");
      } finally {
        setLoading(false);
      }
    };

    fetchVolume();
  }, []);

  return (
    <div className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm">
      <div className="mb-6 flex items-center justify-between">
        <h2 className="text-lg font-bold text-gray-900">
          Transaction Volume
        </h2>

        <span className="rounded-lg bg-gray-900 px-3 py-1.5 text-xs font-medium text-white">
          Last 7 Days
        </span>
      </div>

      <div className="h-64">
        {loading ? (
          <p className="pt-20 text-center text-sm text-gray-400">
            Loading transaction volume...
          </p>
        ) : error ? (
          <p className="pt-20 text-center text-sm text-red-500">{error}</p>
        ) : volumeData.length === 0 ? (
          <p className="pt-20 text-center text-sm text-gray-400">
            No transactions found in the last 7 days.
          </p>
        ) : (
          <ResponsiveContainer width="100%" height="100%">
            <AreaChart data={volumeData}>
              <defs>
                <linearGradient
                  id="volumeGradient"
                  x1="0"
                  y1="0"
                  x2="0"
                  y2="1"
                >
                  <stop offset="0%" stopColor="#333333" stopOpacity={0.2} />
                  <stop offset="100%" stopColor="#333333" stopOpacity={0.01} />
                </linearGradient>
              </defs>

              <CartesianGrid strokeDasharray="3 3" stroke="#EEEEEE" />
              <XAxis dataKey="day" tick={{ fontSize: 11 }} />
              <YAxis
                tick={{ fontSize: 11 }}
                tickFormatter={formatNumber}
              />
              <Tooltip
                formatter={(value) => [
                  formatNumber(value),
                  "Transactions",
                ]}
              />

              <Area
                type="monotone"
                dataKey="transactions"
                stroke="#202020"
                strokeWidth={2.5}
                fill="url(#volumeGradient)"
              />
            </AreaChart>
          </ResponsiveContainer>
        )}
      </div>
    </div>
  );
}

export function TransactionDistribution() {
  const [distributionData, setDistributionData] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    const fetchDistribution = async () => {
      try {
        const response = await api.get("/dashboard/distribution");

        const total = response.data.reduce(
          (sum, item) => sum + Number(item.value),
          0
        );

        setDistributionData(
          response.data.map((item) => ({
            ...item,
            value: Number(item.value),
            percentage:
              total > 0
                ? Number(((Number(item.value) / total) * 100).toFixed(2))
                : 0,
          }))
        );
      } catch (err) {
        console.error("Transaction distribution error:", err);
        setError("Unable to load transaction distribution.");
      } finally {
        setLoading(false);
      }
    };

    fetchDistribution();
  }, []);

  const totalTransactions = distributionData.reduce(
    (sum, item) => sum + item.value,
    0
  );

  return (
    <div className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm">
      <h2 className="mb-5 text-lg font-bold text-gray-900">
        Transaction Distribution
      </h2>

      {loading ? (
        <div className="flex h-52 items-center justify-center text-sm text-gray-400">
          Loading distribution...
        </div>
      ) : error ? (
        <div className="flex h-52 items-center justify-center text-sm text-red-500">
          {error}
        </div>
      ) : distributionData.length === 0 ? (
        <div className="flex h-52 items-center justify-center text-sm text-gray-400">
          No transaction data available.
        </div>
      ) : (
        <div className="flex flex-col items-center justify-between gap-5 sm:flex-row">
          <div className="relative h-52 w-52 shrink-0">
            <ResponsiveContainer width="100%" height="100%">
              <PieChart>
                <Pie
                  data={distributionData}
                  dataKey="value"
                  nameKey="name"
                  innerRadius={58}
                  outerRadius={88}
                  paddingAngle={3}
                  stroke="none"
                >
                  {distributionData.map((entry, index) => (
                    <Cell
                      key={entry.name}
                      fill={COLORS[index % COLORS.length]}
                    />
                  ))}
                </Pie>

                <Tooltip
                  formatter={(value) => [
                    formatNumber(value),
                    "Transactions",
                  ]}
                />
              </PieChart>
            </ResponsiveContainer>

            <div className="pointer-events-none absolute inset-0 flex flex-col items-center justify-center">
              <span className="text-2xl font-bold text-gray-900">
                {formatNumber(totalTransactions)}
              </span>
              <span className="text-xs text-gray-500">
                Transactions
              </span>
            </div>
          </div>

          <div className="w-full space-y-4">
            {distributionData.map((item, index) => (
              <div
                key={item.name}
                className="flex items-center justify-between gap-3"
              >
                <div className="flex items-center gap-2">
                  <span
                    className="h-3 w-3 rounded-full"
                    style={{
                      backgroundColor: COLORS[index % COLORS.length],
                    }}
                  />
                  <span className="text-sm text-gray-600">
                    {item.name}
                  </span>
                </div>

                <div className="text-right">
                  <p className="text-sm font-semibold text-gray-900">
                    {item.percentage}%
                  </p>
                  <p className="text-xs text-gray-400">
                    {formatNumber(item.value)}
                  </p>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}
