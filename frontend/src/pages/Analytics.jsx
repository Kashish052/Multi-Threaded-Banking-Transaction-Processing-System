
import React, { useCallback, useEffect, useMemo, useState } from "react";
import {
    Activity,
    ArrowDownLeft,
    ArrowUpRight,
    BarChart3,
    CalendarDays,
    CheckCircle2,
    IndianRupee,
    RefreshCw,
    TrendingUp,
    Wallet,
    XCircle,
} from "lucide-react";

import {
    ResponsiveContainer,
    AreaChart,
    Area,
    BarChart,
    Bar,
    PieChart,
    Pie,
    Cell,
    CartesianGrid,
    XAxis,
    YAxis,
    Tooltip,
    Legend,
} from "recharts";

import { reportsAPI } from "../services/api";

const COLORS = ["#6366f1", "#06b6d4", "#f59e0b"];

const formatCurrency = (value) => {
    const amount = Number(value || 0);

    return new Intl.NumberFormat("en-IN", {
        style: "currency",
        currency: "INR",
        maximumFractionDigits: 2,
    }).format(amount);
};

const formatNumber = (value) => {
    return new Intl.NumberFormat("en-IN").format(Number(value || 0));
};

const getDateString = (date) => {
    const year = date.getFullYear();
    const month = String(date.getMonth() + 1).padStart(2, "0");
    const day = String(date.getDate()).padStart(2, "0");

    return `${year}-${month}-${day}`;
};

const getInitialDates = () => {
    const today = new Date();
    const previousDate = new Date();

    previousDate.setDate(today.getDate() - 29);

    return {
        from: getDateString(previousDate),
        to: getDateString(today),
    };
};

const normalizeArray = (response) => {
    if (Array.isArray(response)) return response;

    if (Array.isArray(response?.content)) return response.content;
    if (Array.isArray(response?.data)) return response.data;
    if (Array.isArray(response?.trends)) return response.trends;
    if (Array.isArray(response?.distribution)) return response.distribution;

    return [];
};

const StatCard = ({
    title,
    value,
    subtitle,
    icon: Icon,
    color,
}) => (
    <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm transition hover:-translate-y-1 hover:shadow-md">
        <div className="flex items-start justify-between">
            <div>
                <p className="text-sm font-medium text-slate-500">
                    {title}
                </p>

                <h3 className="mt-3 text-2xl font-bold tracking-tight text-slate-900">
                    {value}
                </h3>

                {subtitle && (
                    <p className="mt-2 text-xs text-slate-500">
                        {subtitle}
                    </p>
                )}
            </div>

            <div className={`rounded-xl p-3 ${color}`}>
                <Icon size={21} />
            </div>
        </div>
    </div>
);

const ChartCard = ({ title, subtitle, children }) => (
    <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
        <div className="mb-5">
            <h3 className="text-base font-semibold text-slate-900">
                {title}
            </h3>

            {subtitle && (
                <p className="mt-1 text-sm text-slate-500">
                    {subtitle}
                </p>
            )}
        </div>

        {children}
    </div>
);

const CustomTooltip = ({ active, payload, label }) => {
    if (!active || !payload?.length) return null;

    return (
        <div className="rounded-xl border border-slate-200 bg-white p-3 shadow-lg">
            <p className="mb-2 text-sm font-semibold text-slate-800">
                {label}
            </p>

            {payload.map((item, index) => (
                <p
                    key={index}
                    className="text-sm text-slate-600"
                >
                    {item.name}:{" "}
                    <span className="font-semibold text-slate-900">
                        {item.dataKey?.toLowerCase().includes("amount")
                            ? formatCurrency(item.value)
                            : formatNumber(item.value)}
                    </span>
                </p>
            ))}
        </div>
    );
};

export default function Analytics() {
    const initialDates = useMemo(() => getInitialDates(), []);

    const [dates, setDates] = useState(initialDates);
    const [appliedDates, setAppliedDates] = useState(initialDates);

    const [summary, setSummary] = useState({});
    const [trends, setTrends] = useState([]);
    const [distribution, setDistribution] = useState([]);

    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");

    const fetchAnalytics = useCallback(async () => {
        setLoading(true);
        setError("");

        try {
            const params = {
                from: appliedDates.from,
                to: appliedDates.to,
            };

            const [summaryResponse, trendsResponse, distributionResponse] =
                await Promise.all([
                    reportsAPI.getSummary(params),
                    reportsAPI.getTrends({
                        ...params,
                        groupBy: "DAY",
                    }),
                    reportsAPI.getDistribution(params),
                ]);

            setSummary(summaryResponse.data || {});

            setTrends(normalizeArray(trendsResponse.data));

            setDistribution(
                normalizeArray(distributionResponse.data)
            );

        } catch (err) {
            console.error("Analytics loading error:", err);

            setError(
                err.response?.data?.message ||
                err.response?.data?.error ||
                "Unable to load analytics. Please try again."
            );
        } finally {
            setLoading(false);
        }
    }, [appliedDates]);

    useEffect(() => {
        fetchAnalytics();
    }, [fetchAnalytics]);

    const handleApplyFilters = () => {
        if (!dates.from || !dates.to) {
            setError("Please select both dates.");
            return;
        }

        if (dates.from > dates.to) {
            setError("Start date cannot be after end date.");
            return;
        }

        setAppliedDates({ ...dates });
    };

    const handleReset = () => {
        const defaults = getInitialDates();

        setDates(defaults);
        setAppliedDates(defaults);
    };

    const trendData = useMemo(() => {
        return trends.map((item) => ({
            ...item,
            period: item.period || item.date || item.day || "N/A",
            transactionCount: Number(item.transactionCount || 0),
            totalAmount: Number(item.totalAmount || 0),
        }));
    }, [trends]);

    const distributionData = useMemo(() => {
        return distribution.map((item) => ({
            ...item,
            transactionType: item.transactionType || "OTHER",
            transactionCount: Number(item.transactionCount || 0),
        }));
    }, [distribution]);

    const totalTransactions = Number(summary.totalTransactions || 0);
    const successfulTransactions = Number(summary.successfulTransactions || 0);
    const failedTransactions = Number(summary.failedTransactions || 0);
    const rejectedTransactions = Number(summary.rejectedTransactions || 0);

    const successRate = Number(summary.successRate || 0);

    return (
        <div className="min-h-screen space-y-6 bg-slate-50 p-4 md:p-6">

            {/* HEADER */}
            <div className="flex flex-col justify-between gap-4 md:flex-row md:items-center">
                <div>
                    <div className="flex items-center gap-2">
                        <div className="rounded-xl bg-indigo-100 p-2 text-indigo-600">
                            <BarChart3 size={23} />
                        </div>

                        <h1 className="text-2xl font-bold tracking-tight text-slate-900">
                            Analytics
                        </h1>
                    </div>

                    <p className="mt-2 text-sm text-slate-500">
                        Monitor banking performance, transactions and financial activity.
                    </p>
                </div>

                <button
                    onClick={fetchAnalytics}
                    disabled={loading}
                    className="flex items-center justify-center gap-2 rounded-xl border border-slate-200 bg-white px-4 py-2.5 text-sm font-semibold text-slate-700 shadow-sm transition hover:bg-slate-100 disabled:cursor-not-allowed disabled:opacity-50"
                >
                    <RefreshCw
                        size={16}
                        className={loading ? "animate-spin" : ""}
                    />
                    Refresh
                </button>
            </div>

            {/* DATE FILTER */}
            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
                <div className="mb-4 flex items-center gap-2">
                    <CalendarDays size={18} className="text-indigo-600" />

                    <h2 className="font-semibold text-slate-800">
                        Analytics Period
                    </h2>
                </div>

                <div className="flex flex-col gap-3 md:flex-row md:items-end">
                    <div className="flex-1">
                        <label className="mb-2 block text-xs font-semibold text-slate-500">
                            FROM DATE
                        </label>

                        <input
                            type="date"
                            value={dates.from}
                            max={dates.to || undefined}
                            onChange={(e) =>
                                setDates((previous) => ({
                                    ...previous,
                                    from: e.target.value,
                                }))
                            }
                            className="w-full rounded-xl border border-slate-200 bg-slate-50 px-4 py-3 text-sm outline-none transition focus:border-indigo-500 focus:ring-2 focus:ring-indigo-100"
                        />
                    </div>

                    <div className="flex-1">
                        <label className="mb-2 block text-xs font-semibold text-slate-500">
                            TO DATE
                        </label>

                        <input
                            type="date"
                            value={dates.to}
                            min={dates.from || undefined}
                            onChange={(e) =>
                                setDates((previous) => ({
                                    ...previous,
                                    to: e.target.value,
                                }))
                            }
                            className="w-full rounded-xl border border-slate-200 bg-slate-50 px-4 py-3 text-sm outline-none transition focus:border-indigo-500 focus:ring-2 focus:ring-indigo-100"
                        />
                    </div>

                    <button
                        onClick={handleApplyFilters}
                        className="rounded-xl bg-indigo-600 px-6 py-3 text-sm font-semibold text-white transition hover:bg-indigo-700"
                    >
                        Apply Filters
                    </button>

                    <button
                        onClick={handleReset}
                        className="rounded-xl border border-slate-200 bg-white px-5 py-3 text-sm font-semibold text-slate-600 transition hover:bg-slate-50"
                    >
                        Reset
                    </button>
                </div>
            </div>

            {/* ERROR */}
            {error && (
                <div className="flex items-center gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
                    <XCircle size={19} />
                    {error}
                </div>
            )}

            {/* LOADING */}
            {loading ? (
                <div className="flex min-h-[300px] flex-col items-center justify-center rounded-2xl border border-slate-200 bg-white">
                    <RefreshCw
                        size={30}
                        className="animate-spin text-indigo-600"
                    />

                    <p className="mt-4 text-sm font-medium text-slate-500">
                        Loading analytics...
                    </p>
                </div>
            ) : (
                <>
                    {/* KPI CARDS */}
                    <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
                        <StatCard
                            title="Total Transactions"
                            value={formatNumber(totalTransactions)}
                            subtitle="All transaction records"
                            icon={Activity}
                            color="bg-indigo-100 text-indigo-600"
                        />

                        <StatCard
                            title="Successful Transactions"
                            value={formatNumber(successfulTransactions)}
                            subtitle={`${successRate.toFixed(2)}% success rate`}
                            icon={CheckCircle2}
                            color="bg-emerald-100 text-emerald-600"
                        />

                        <StatCard
                            title="Failed Transactions"
                            value={formatNumber(failedTransactions)}
                            subtitle="Transactions that failed"
                            icon={XCircle}
                            color="bg-red-100 text-red-600"
                        />

                        <StatCard
                            title="Average Transaction"
                            value={formatCurrency(summary.averageTransactionAmount)}
                            subtitle="Average transaction amount"
                            icon={IndianRupee}
                            color="bg-amber-100 text-amber-600"
                        />
                    </div>

                    {/* FINANCIAL SUMMARY */}
                    <div>
                        <div className="mb-4 flex items-center gap-2">
                            <Wallet size={19} className="text-indigo-600" />

                            <h2 className="text-lg font-bold text-slate-900">
                                Financial Overview
                            </h2>
                        </div>

                        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
                            <StatCard
                                title="Deposit Amount"
                                value={formatCurrency(summary.depositAmount)}
                                subtitle="Total deposited"
                                icon={ArrowDownLeft}
                                color="bg-emerald-100 text-emerald-600"
                            />

                            <StatCard
                                title="Withdrawal Amount"
                                value={formatCurrency(summary.withdrawalAmount)}
                                subtitle="Total withdrawn"
                                icon={ArrowUpRight}
                                color="bg-rose-100 text-rose-600"
                            />

                            <StatCard
                                title="Transfer Amount"
                                value={formatCurrency(summary.transferAmount)}
                                subtitle="Total transferred"
                                icon={RefreshCw}
                                color="bg-cyan-100 text-cyan-600"
                            />

                            <StatCard
                                title="Net Cash Flow"
                                value={formatCurrency(summary.netCashFlow)}
                                subtitle="Deposits minus withdrawals"
                                icon={TrendingUp}
                                color="bg-violet-100 text-violet-600"
                            />
                        </div>
                    </div>

                    {/* TRANSACTION STATUS */}
                    <ChartCard
                        title="Transaction Status"
                        subtitle="Distribution of successful, failed and rejected transactions"
                    >
                        <div className="grid grid-cols-1 items-center gap-6 md:grid-cols-2">
                            <div className="h-[260px]">
                                <ResponsiveContainer width="100%" height="100%">
                                    <PieChart>
                                        <Pie
                                            data={[
                                                {
                                                    name: "Successful",
                                                    value: successfulTransactions,
                                                },
                                                {
                                                    name: "Failed",
                                                    value: failedTransactions,
                                                },
                                                {
                                                    name: "Rejected",
                                                    value: rejectedTransactions,
                                                },
                                            ]}
                                            dataKey="value"
                                            nameKey="name"
                                            cx="50%"
                                            cy="50%"
                                            innerRadius={65}
                                            outerRadius={95}
                                            paddingAngle={4}
                                        >
                                            <Cell fill="#10b981" />
                                            <Cell fill="#ef4444" />
                                            <Cell fill="#f59e0b" />
                                        </Pie>

                                        <Tooltip
                                            formatter={(value) => formatNumber(value)}
                                        />

                                        <Legend />
                                    </PieChart>
                                </ResponsiveContainer>
                            </div>

                            <div className="space-y-4">
                                {[
                                    {
                                        label: "Successful",
                                        value: successfulTransactions,
                                        color: "bg-emerald-500",
                                    },
                                    {
                                        label: "Failed",
                                        value: failedTransactions,
                                        color: "bg-red-500",
                                    },
                                    {
                                        label: "Rejected",
                                        value: rejectedTransactions,
                                        color: "bg-amber-500",
                                    },
                                ].map((item) => (
                                    <div key={item.label}>
                                        <div className="mb-2 flex items-center justify-between">
                                            <div className="flex items-center gap-2">
                                                <span className={`h-2.5 w-2.5 rounded-full ${item.color}`} />

                                                <span className="text-sm font-medium text-slate-600">
                                                    {item.label}
                                                </span>
                                            </div>

                                            <span className="text-sm font-bold text-slate-900">
                                                {formatNumber(item.value)}
                                            </span>
                                        </div>

                                        <div className="h-2 overflow-hidden rounded-full bg-slate-100">
                                            <div
                                                className={`h-full rounded-full ${item.color}`}
                                                style={{
                                                    width: `${
                                                        totalTransactions > 0
                                                            ? Math.min(
                                                                100,
                                                                (item.value / totalTransactions) * 100
                                                            )
                                                            : 0
                                                    }%`,
                                                }}
                                            />
                                        </div>
                                    </div>
                                ))}
                            </div>
                        </div>
                    </ChartCard>

                    {/* TRANSACTION TRENDS */}
                    <div className="grid grid-cols-1 gap-5 xl:grid-cols-2">
                        <ChartCard
                            title="Transaction Amount Trends"
                            subtitle="Daily transaction amount over the selected period"
                        >
                            {trendData.length > 0 ? (
                                <div className="h-[320px]">
                                    <ResponsiveContainer width="100%" height="100%">
                                        <AreaChart data={trendData}>
                                            <defs>
                                                <linearGradient
                                                    id="amountGradient"
                                                    x1="0"
                                                    y1="0"
                                                    x2="0"
                                                    y2="1"
                                                >
                                                    <stop
                                                        offset="5%"
                                                        stopColor="#6366f1"
                                                        stopOpacity={0.3}
                                                    />
                                                    <stop
                                                        offset="95%"
                                                        stopColor="#6366f1"
                                                        stopOpacity={0}
                                                    />
                                                </linearGradient>
                                            </defs>

                                            <CartesianGrid
                                                strokeDasharray="3 3"
                                                vertical={false}
                                            />

                                            <XAxis
                                                dataKey="period"
                                                tick={{ fontSize: 11 }}
                                                axisLine={false}
                                                tickLine={false}
                                            />

                                            <YAxis
                                                tickFormatter={(value) =>
                                                    `₹${Number(value).toLocaleString("en-IN")}`
                                                }
                                                tick={{ fontSize: 11 }}
                                                axisLine={false}
                                                tickLine={false}
                                                width={85}
                                            />

                                            <Tooltip content={<CustomTooltip />} />

                                            <Area
                                                type="monotone"
                                                dataKey="totalAmount"
                                                name="Total Amount"
                                                stroke="#6366f1"
                                                strokeWidth={3}
                                                fill="url(#amountGradient)"
                                            />
                                        </AreaChart>
                                    </ResponsiveContainer>
                                </div>
                            ) : (
                                <div className="flex h-[320px] items-center justify-center text-sm text-slate-400">
                                    No transaction trend data available.
                                </div>
                            )}
                        </ChartCard>

                        <ChartCard
                            title="Daily Transaction Volume"
                            subtitle="Number of transactions processed each day"
                        >
                            {trendData.length > 0 ? (
                                <div className="h-[320px]">
                                    <ResponsiveContainer width="100%" height="100%">
                                        <BarChart data={trendData}>
                                            <CartesianGrid
                                                strokeDasharray="3 3"
                                                vertical={false}
                                            />

                                            <XAxis
                                                dataKey="period"
                                                tick={{ fontSize: 11 }}
                                                axisLine={false}
                                                tickLine={false}
                                            />

                                            <YAxis
                                                allowDecimals={false}
                                                tick={{ fontSize: 11 }}
                                                axisLine={false}
                                                tickLine={false}
                                            />

                                            <Tooltip content={<CustomTooltip />} />

                                            <Bar
                                                dataKey="transactionCount"
                                                name="Transactions"
                                                fill="#06b6d4"
                                                radius={[6, 6, 0, 0]}
                                            />
                                        </BarChart>
                                    </ResponsiveContainer>
                                </div>
                            ) : (
                                <div className="flex h-[320px] items-center justify-center text-sm text-slate-400">
                                    No transaction volume data available.
                                </div>
                            )}
                        </ChartCard>
                    </div>

                    {/* TRANSACTION TYPE DISTRIBUTION */}
                    <ChartCard
                        title="Transaction Type Distribution"
                        subtitle="Transaction count by deposit, withdrawal and transfer"
                    >
                        {distributionData.length > 0 ? (
                            <div className="h-[320px]">
                                <ResponsiveContainer width="100%" height="100%">
                                    <BarChart
                                        data={distributionData}
                                        margin={{
                                            top: 10,
                                            right: 20,
                                            left: 10,
                                            bottom: 10,
                                        }}
                                    >
                                        <CartesianGrid
                                            strokeDasharray="3 3"
                                            vertical={false}
                                        />

                                        <XAxis
                                            dataKey="transactionType"
                                            tick={{ fontSize: 12 }}
                                            axisLine={false}
                                            tickLine={false}
                                        />

                                        <YAxis
                                            allowDecimals={false}
                                            tick={{ fontSize: 12 }}
                                            axisLine={false}
                                            tickLine={false}
                                        />

                                        <Tooltip content={<CustomTooltip />} />

                                        <Bar
                                            dataKey="transactionCount"
                                            name="Transaction Count"
                                            radius={[8, 8, 0, 0]}
                                        >
                                            {distributionData.map((item, index) => (
                                                <Cell
                                                    key={`${item.transactionType}-${index}`}
                                                    fill={COLORS[index % COLORS.length]}
                                                />
                                            ))}
                                        </Bar>
                                    </BarChart>
                                </ResponsiveContainer>
                            </div>
                        ) : (
                            <div className="flex h-[250px] items-center justify-center text-sm text-slate-400">
                                No transaction distribution data available.
                            </div>
                        )}
                    </ChartCard>

                    {/* SUMMARY FOOTER */}
                    <div className="rounded-2xl border border-indigo-100 bg-indigo-50 p-5">
                        <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
                            <div>
                                <h3 className="font-semibold text-indigo-950">
                                    Analytics Summary
                                </h3>

                                <p className="mt-1 text-sm text-indigo-700">
                                    Showing transaction analytics from{" "}
                                    <strong>{appliedDates.from}</strong> to{" "}
                                    <strong>{appliedDates.to}</strong>.
                                </p>
                            </div>

                            <div className="text-sm font-semibold text-indigo-700">
                                {formatNumber(totalTransactions)} transactions analyzed
                            </div>
                        </div>
                    </div>
                </>
            )}
        </div>
    );
}
