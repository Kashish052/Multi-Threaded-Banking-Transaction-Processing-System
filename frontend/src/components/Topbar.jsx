
import { Search, Bell, ChevronDown } from "lucide-react";

export default function Topbar() {
  return (
    <header className="flex h-20 items-center justify-between border-b border-gray-200 bg-white px-8">

      {/* Search */}
      <div className="flex w-96 items-center gap-3 rounded-xl border border-gray-200 bg-[#F8F8F8] px-4 py-3">
        <Search size={19} className="text-gray-400" />

        <input
          type="text"
          placeholder="Search accounts, transactions..."
          className="w-full bg-transparent text-sm outline-none placeholder:text-gray-400"
        />

        <span className="whitespace-nowrap text-xs text-gray-400">
          Ctrl + K
        </span>
      </div>

      {/* Right Actions */}
      <div className="flex items-center gap-6">

        <button className="relative rounded-full p-2 transition hover:bg-gray-100">
          <Bell size={21} className="text-gray-600" />

          <span className="absolute right-1 top-1 h-2 w-2 rounded-full bg-red-500" />
        </button>

        <div className="h-8 w-px bg-gray-200" />

        <button className="flex items-center gap-3">
          <div className="flex h-10 w-10 items-center justify-center rounded-full bg-[#171717] text-sm font-semibold text-white">
            KA
          </div>

          <span className="text-sm font-semibold text-gray-800">
            Kashish
          </span>

          <ChevronDown size={16} className="text-gray-500" />
        </button>

      </div>
    </header>
  );
}
