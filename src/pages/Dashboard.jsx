
import { useEffect, useState } from "react";

import {
  Users,
  Wallet,
  ArrowLeftRight,
  CheckCircle2,
  AlertCircle,
  ShieldCheck,
  Activity,
  CalendarDays,
  ArrowUpRight,
  CreditCard,
} from "lucide-react";

import {
  TransactionVolume,
  TransactionDistribution,
} from "../components/TransactionChart";

import RecentTransactions from "../components/RecentTransaction";
import { getDashboardStats } from "../services/api";

const StatCard = ({ title, value, subtitle, icon: Icon, accent }) => (
  <div className="group relative overflow-hidden rounded-2xl border border-[#E9EDF2] bg-white p-6 shadow-[0_4px_20px_rgba(29,45,67,0.04)] transition-all duration-300 hover:-translate-y-1 hover:shadow-[0_12px_30px_rgba(29,45,67,0.09)]">

    <div className="flex items-start justify-between">
      <div>
        <p className="text-sm font-medium text-[#788395]">{title}</p>
        <h2 className="mt-3 text-2xl font-bold tracking-tight text-[#202938]">
          {value}
        </h2>
        <p className="mt-2 text-xs text-[#929CAB]">{subtitle}</p>
      </div>

      <div className={`rounded-xl p-3 ${accent}`}>
        <Icon size={21} strokeWidth={1.8} />
      </div>
    </div>

    <div className="absolute -bottom-8 -right-5 h-24 w-24 rounded-full bg-[#F7F8FA] opacity-70 transition-transform duration-300 group-hover:scale-150" />
  </div>
);

const SummaryCard = ({ title, value, icon: Icon, color, description }) => (
  <div className="flex items-center gap-4 rounded-2xl border border-[#E9EDF2] bg-white p-5 shadow-[0_4px_20px_rgba(29,45,67,0.035)]">
    <div className={`rounded-xl p-3 ${color}`}>
      <Icon size={20} />
    </div>

    <div className="min-w-0">
      <p className="text-xs font-medium text-[#929CAB]">{title}</p>
      <p className="mt-1 text-xl font-bold text-[#202938]">{value}</p>
      <p className="mt-1 text-xs text-[#929CAB]">{description}</p>
    </div>
  </div>
);

export default function Dashboard() {
  const [stats, setStats] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    const fetchStats = async () => {
      try {
        const data = await getDashboardStats();
        setStats(data);
      } catch (err) {
        console.error("Dashboard API error:", err);
        setError("Unable to load dashboard statistics.");
      } finally {
        setLoading(false);
      }
    };

    fetchStats();
  }, []);

  const formatNumber = (value) =>
    Number(value ?? 0).toLocaleString("en-IN");

  const formatCurrency = (value) =>
    Number(value ?? 0).toLocaleString("en-IN", {
      style: "currency",
      currency: "INR",
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    });

  const successRate =
    stats && stats.totalTransactions > 0
      ? (
          (stats.successfulTransactions / stats.totalTransactions) *
          100
        ).toFixed(2)
      : "0.00";

  const today = new Date().toLocaleDateString("en-IN", {
    day: "2-digit",
    month: "long",
    year: "numeric",
  });

  return (
    <div className="space-y-8 pb-6">

      {/* Welcome Header */}
      <section className="relative overflow-hidden rounded-2xl bg-[#17243A] px-7 py-8 text-white shadow-[0_10px_30px_rgba(23,36,58,0.12)] sm:px-9">

        <div className="absolute -right-12 -top-24 h-72 w-72 rounded-full border border-white/10" />
        <div className="absolute -right-2 -top-14 h-52 w-52 rounded-full border border-white/10" />
        <div className="absolute bottom-[-85px] right-48 h-48 w-48 rounded-full bg-[#8296B2]/10 blur-2xl" />

        <div className="relative z-10 flex flex-col justify-between gap-6 sm:flex-row sm:items-center">

          <div>
            <div className="mb-4 flex items-center gap-2">
              <span className="h-2 w-2 rounded-full bg-[#91C7B2]" />
              <span className="text-xs font-semibold uppercase tracking-[2px] text-[#C2CCDA]">
                BANKFLOW / OVERVIEW
              </span>
            </div>

            <h1 className="text-3xl font-bold tracking-tight text-white sm:text-4xl">
              Banking Overview
            </h1>

            <p className="mt-3 max-w-lg text-sm leading-6 text-[#B7C3D2]">
              A complete view of your banking operations, account
              activity and transaction performance.
            </p>
          </div>

          <div className="flex items-center gap-3 self-start rounded-xl border border-white/10 bg-white/5 px-4 py-3 backdrop-blur-sm sm:self-center">
            <CalendarDays size={19} className="text-[#A8B9CE]" />
            <div>
              <p className="text-[10px] uppercase tracking-wider text-[#A8B9CE]">
                Today's date
              </p>
              <p className="mt-1 text-sm font-semibold text-white">
                {today}
              </p>
            </div>
          </div>

        </div>
      </section>

      {/* Section Heading */}
      <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
        <div>
          <h2 className="text-xl font-bold text-[#202938]">
            Financial Summary
          </h2>
          <p className="mt-1 text-sm text-[#929CAB]">
            Key metrics from your banking database
          </p>
        </div>

        <div className="flex w-fit items-center gap-2 rounded-full border border-[#DCE9E3] bg-[#F0F7F3] px-3 py-2">
          <span className="h-2 w-2 rounded-full bg-[#3D9878]" />
          <span className="text-xs font-semibold text-[#3D8068]">
            Live database
          </span>
        </div>
      </div>

      {/* Loading State */}
      {loading && (
        <div className="rounded-2xl border border-[#E9EDF2] bg-white p-8 text-center">
          <Activity className="mx-auto mb-3 animate-pulse text-[#8296B2]" size={26} />
          <p className="text-sm font-medium text-[#788395]">
            Loading banking statistics...
          </p>
        </div>
      )}

      {/* Error State */}
      {error && (
        <div className="flex items-center gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-600">
          <AlertCircle size={19} />
          {error}
        </div>
      )}

      {/* Main Statistics */}
      {stats && (
        <>
          <section className="grid grid-cols-1 gap-5 sm:grid-cols-2 xl:grid-cols-4">

            <StatCard
              title="Total Customers"
              value={formatNumber(stats.totalCustomers)}
              subtitle="Registered customers"
              icon={Users}
              accent="bg-[#EDF2F8] text-[#476587]"
            />

            <StatCard
              title="Total Accounts"
              value={formatNumber(stats.totalAccounts)}
              subtitle={`${formatNumber(stats.activeAccounts)} active accounts`}
              icon={Wallet}
              accent="bg-[#F0EFF9] text-[#7770A9]"
            />

            <StatCard
              title="Total Transactions"
              value={formatNumber(stats.totalTransactions)}
              subtitle={`${formatNumber(stats.successfulTransactions)} successful`}
              icon={ArrowLeftRight}
              accent="bg-[#EDF5F5] text-[#568A91]"
            />

            <StatCard
              title="Total Balance"
              value={formatCurrency(stats.totalBalance)}
              subtitle="Combined account balance"
              icon={CreditCard}
              accent="bg-[#F7F1E9] text-[#A58454]"
            />

          </section>

          {/* Operational Summary */}
          <section>
            <div className="mb-4">
              <h2 className="text-lg font-bold text-[#202938]">
                Operational Insights
              </h2>
              <p className="mt-1 text-sm text-[#929CAB]">
                Transaction health and account status
              </p>
            </div>

            <div className="grid grid-cols-1 gap-4 md:grid-cols-3">

              <SummaryCard
                title="Transaction Success Rate"
                value={`${successRate}%`}
                icon={ShieldCheck}
                color="bg-[#EAF4EF] text-[#43866D]"
                description="Successful transactions"
              />

              <SummaryCard
                title="Failed Transactions"
                value={formatNumber(stats.failedTransactions)}
                icon={AlertCircle}
                color="bg-[#FBEDEF] text-[#C76D78]"
                description="Transactions not completed"
              />

              <SummaryCard
                title="Inactive Accounts"
                value={formatNumber(stats.inactiveAccounts)}
                icon={Users}
                color="bg-[#F1F3F6] text-[#788395]"
                description="Currently inactive accounts"
              />

            </div>
          </section>
        </>
      )}

      {/* Analytics */}
      <section>
        <div className="mb-5">
          <h2 className="text-lg font-bold text-[#202938]">
            Transaction Analytics
          </h2>
          <p className="mt-1 text-sm text-[#929CAB]">
            Visual insights into transaction activity and distribution
          </p>
        </div>

        <div className="grid grid-cols-1 gap-6 xl:grid-cols-5">
          <div className="min-w-0 xl:col-span-3">
            <TransactionVolume />
          </div>

          <div className="min-w-0 xl:col-span-2">
            <TransactionDistribution />
          </div>
        </div>
      </section>

      {/* Recent Transactions */}
      <section>
        <div className="mb-5 flex items-center justify-between gap-3">
          <div>
            <h2 className="text-lg font-bold text-[#202938]">
              Recent Transactions
            </h2>
            <p className="mt-1 text-sm text-[#929CAB]">
              Latest activity across your banking system
            </p>
          </div>

          <div className="hidden items-center gap-1 text-xs font-semibold text-[#8296B2] sm:flex">
            <Activity size={15} />
            Live activity
          </div>
        </div>

        <RecentTransactions />
      </section>

      {/* Footer */}
      <footer className="flex flex-col justify-between gap-3 border-t border-[#E5E9EF] pt-5 text-xs text-[#929CAB] sm:flex-row sm:items-center">
        <p>© 2026 BANKFLOW. Banking Transaction Management System.</p>

        <div className="flex items-center gap-2">
          <span className="flex items-center gap-1.5">
            <ShieldCheck size={14} />
            Secure Banking
          </span>
          <span className="text-[#D4D9E0]">|</span>
          <span>Reliable. Scalable.</span>
        </div>
      </footer>

    </div>
  );
}
