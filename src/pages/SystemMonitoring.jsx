
import { useEffect, useState } from "react";
import api from "../services/api";

export default function SystemMonitoring() {
  const [health, setHealth] = useState(null);
  const [loading, setLoading] = useState(true);
  const [lastChecked, setLastChecked] = useState(null);

  const checkHealth = async () => {
    setLoading(true);

    try {
      const response = await api.get("/actuator/health");
      setHealth({
        status: response.data?.status || "UP",
        details: response.data?.components || {},
        error: null,
      });
    } catch (error) {
      setHealth({
        status: "DOWN",
        details: {},
        error:
          error.response?.data?.message ||
          "Health endpoint unavailable.",
      });
    } finally {
      setLastChecked(new Date());
      setLoading(false);
    }
  };

  useEffect(() => {
    checkHealth();
  }, []);

  const statusColor = (status) => {
    if (status === "UP") return "text-green-600";
    if (status === "DOWN") return "text-red-600";
    return "text-yellow-600";
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold">System Monitoring</h1>
          <p className="mt-2 text-sm text-gray-500">
            Monitor BankFlow backend availability and health.
          </p>
        </div>

        <button
          onClick={checkHealth}
          disabled={loading}
          className="rounded-lg bg-gray-900 px-5 py-3 text-sm font-medium text-white hover:bg-gray-700 disabled:opacity-50"
        >
          {loading ? "Checking..." : "Refresh Status"}
        </button>
      </div>

      <div className="grid grid-cols-1 gap-5 md:grid-cols-2">
        <div className="rounded-xl border border-gray-200 bg-white p-6">
          <p className="text-sm text-gray-500">Backend Status</p>
          <p className={`mt-3 text-3xl font-bold ${statusColor(health?.status)}`}>
            {loading ? "CHECKING" : health?.status || "UNKNOWN"}
          </p>
          <p className="mt-2 text-xs text-gray-400">
            Spring Boot application health
          </p>
        </div>

        <div className="rounded-xl border border-gray-200 bg-white p-6">
          <p className="text-sm text-gray-500">API Availability</p>
          <p className={`mt-3 text-3xl font-bold ${statusColor(health?.status)}`}>
            {loading ? "CHECKING" : health?.status === "UP" ? "AVAILABLE" : "UNAVAILABLE"}
          </p>
          <p className="mt-2 text-xs text-gray-400">
            Health endpoint response
          </p>
        </div>
      </div>

      <section className="rounded-xl border border-gray-200 bg-white p-6">
        <h2 className="mb-5 text-lg font-semibold">
          Component Health
        </h2>

        {loading ? (
          <p className="text-sm text-gray-500">
            Checking application components...
          </p>
        ) : (
          <div className="space-y-4">
            {Object.entries(health?.details || {}).map(([name, component]) => (
              <div
                key={name}
                className="flex items-center justify-between border-b border-gray-100 pb-3"
              >
                <span className="capitalize text-gray-700">{name}</span>
                <span className={`font-semibold ${statusColor(component.status)}`}>
                  {component.status || "UNKNOWN"}
                </span>
              </div>
            ))}

            {Object.keys(health?.details || {}).length === 0 && (
              <p className="text-sm text-gray-500">
                Detailed component health is not exposed by the backend.
              </p>
            )}
          </div>
        )}

        {health?.error && (
          <p className="mt-4 rounded-lg bg-red-50 p-3 text-sm text-red-600">
            {health.error}
          </p>
        )}

        <p className="mt-5 text-xs text-gray-400">
          Last checked: {lastChecked ? lastChecked.toLocaleString() : "Not checked"}
        </p>
      </section>

      <section className="rounded-xl border border-gray-200 bg-white p-6">
        <h2 className="mb-4 text-lg font-semibold">
          Application Information
        </h2>

        <div className="space-y-3 text-sm">
          <div className="flex justify-between gap-4">
            <span className="text-gray-500">Application</span>
            <strong>BankFlow</strong>
          </div>
          <div className="flex justify-between gap-4">
            <span className="text-gray-500">Backend</span>
            <strong>Spring Boot</strong>
          </div>
          <div className="flex justify-between gap-4">
            <span className="text-gray-500">Database</span>
            <strong>MySQL</strong>
          </div>
          <div className="flex justify-between gap-4">
            <span className="text-gray-500">Connection Pool</span>
            <strong>HikariCP</strong>
          </div>
        </div>
      </section>
    </div>
  );
}
