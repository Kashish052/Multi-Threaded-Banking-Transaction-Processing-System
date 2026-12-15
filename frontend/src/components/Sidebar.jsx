
import {
  LayoutDashboard,
  Wallet,
  ArrowLeftRight,
  History,
  ChartNoAxesCombined,
  Activity,
  Settings,
  Landmark,
} from "lucide-react";

const navigation = [
  { name: "Dashboard", icon: LayoutDashboard },
  { name: "Accounts", icon: Wallet },
  { name: "Transactions", icon: ArrowLeftRight },
  { name: "Transaction History", icon: History },
  { name: "Reports", icon: ChartNoAxesCombined },
  { name: "System Monitoring", icon: Activity },
  { name: "Settings", icon: Settings },
];

export default function Sidebar({ activePage, setActivePage }) {
  return (
    <aside className="fixed left-0 top-0 z-40 flex h-screen w-64 flex-col bg-[#171717] px-5 py-6 text-white">

      {/* Logo */}
      <div className="mb-10 flex items-center gap-3 px-2">
        <Landmark size={38} strokeWidth={1.8} />

        <div>
          <h1 className="text-xl font-bold tracking-wide">
            BANKFLOW
          </h1>
          <p className="text-xs text-gray-400">
            Banking Transaction Management
          </p>
        </div>
      </div>

      {/* Navigation */}
      <nav className="flex-1 space-y-2">
        {navigation.map((item) => {
          const Icon = item.icon;
          const isActive = activePage === item.name;

          return (
            <button
              key={item.name}
              onClick={() => setActivePage(item.name)}
              className={`flex w-full items-center gap-3 rounded-xl px-4 py-3 text-left text-sm transition-all duration-200 ${
                isActive
                  ? "bg-[#333333] text-white shadow-sm"
                  : "text-gray-400 hover:bg-[#292929] hover:text-white"
              }`}
            >
              <Icon size={19} strokeWidth={1.8} />
              <span>{item.name}</span>
            </button>
          );
        })}
      </nav>

      {/* System Status */}
      <div className="rounded-xl border border-[#383838] bg-[#202020] p-4">
        <div className="mb-2 flex items-center gap-2">
          <span className="h-2 w-2 rounded-full bg-green-500" />
          <span className="text-sm font-medium text-green-400">
            System Online
          </span>
        </div>

        <p className="text-xs leading-5 text-gray-400">
          Banking transaction services are ready.
        </p>
      </div>

      <p className="mt-5 text-center text-xs text-gray-600">
        BANKFLOW v1.0
      </p>
    </aside>
  );
}
