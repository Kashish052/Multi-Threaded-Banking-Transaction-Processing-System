
import { TrendingUp } from "lucide-react";

export default function StatCard({
  title,
  value,
  change,
  icon: Icon,
  positive = true,
}) {
  return (
    <div className="relative overflow-hidden rounded-2xl border border-gray-100 bg-white p-6 shadow-sm transition hover:-translate-y-1 hover:shadow-md">

      <div className="flex items-center justify-between">
        <div className="flex h-12 w-12 items-center justify-center rounded-full bg-gray-100">
          <Icon size={23} className="text-gray-800" />
        </div>

        <div className="text-right">
          <h3 className="text-2xl font-bold tracking-tight text-gray-900">
            {value}
          </h3>
          <p className="mt-1 text-sm text-gray-500">{title}</p>
        </div>
      </div>

      <div className={`mt-5 flex items-center gap-1 text-sm font-medium ${
        positive ? "text-green-600" : "text-red-500"
      }`}>
        <TrendingUp size={15} />
        {change}
      </div>
    </div>
  );
}
