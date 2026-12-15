
import { useAuth } from "../context/AuthContext";

export default function Settings() {
  const { user, logout } = useAuth();

  const handleLogout = () => {
    logout();
    window.location.href = "/login";
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-gray-900">
          Settings
        </h1>
        <p className="mt-1 text-sm text-gray-500">
          Manage your BankFlow administrator profile and session.
        </p>
      </div>

      <section className="rounded-xl border border-gray-200 bg-white p-6 shadow-sm">
        <h2 className="text-lg font-semibold text-gray-900">
          Administrator Profile
        </h2>

        <div className="mt-5 grid gap-5 sm:grid-cols-2">
          <div>
            <p className="text-sm text-gray-500">Name</p>
            <p className="mt-1 font-medium text-gray-900">
              {user?.fullName || user?.name || "Administrator"}
            </p>
          </div>

          <div>
            <p className="text-sm text-gray-500">Email</p>
            <p className="mt-1 font-medium text-gray-900">
              {user?.email || "Not available"}
            </p>
          </div>

          <div>
            <p className="text-sm text-gray-500">Role</p>
            <p className="mt-1 font-medium text-gray-900">
              {user?.role || "ADMIN"}
            </p>
          </div>

          <div>
            <p className="text-sm text-gray-500">Account Status</p>
            <p className="mt-1 font-medium text-green-600">
              Active
            </p>
          </div>
        </div>
      </section>

      <section className="rounded-xl border border-gray-200 bg-white p-6 shadow-sm">
        <h2 className="text-lg font-semibold text-gray-900">
          Application Information
        </h2>

        <div className="mt-5 space-y-3 text-sm">
          <div className="flex justify-between gap-4">
            <span className="text-gray-500">Application</span>
            <span className="font-medium text-gray-900">BankFlow</span>
          </div>

          <div className="flex justify-between gap-4">
            <span className="text-gray-500">Platform</span>
            <span className="font-medium text-gray-900">
              Banking Transaction Management
            </span>
          </div>

          <div className="flex justify-between gap-4">
            <span className="text-gray-500">Access Level</span>
            <span className="font-medium text-gray-900">
              Administrator
            </span>
          </div>
        </div>
      </section>

      <section className="rounded-xl border border-red-100 bg-white p-6 shadow-sm">
        <h2 className="text-lg font-semibold text-gray-900">
          Session Management
        </h2>

        <p className="mt-2 text-sm text-gray-500">
          Sign out of your administrator session on this device.
        </p>

        <button
          onClick={handleLogout}
          className="mt-4 rounded-lg bg-red-600 px-5 py-2.5 text-sm font-medium text-white hover:bg-red-700"
        >
          Sign Out
        </button>
      </section>
    </div>
  );
}
