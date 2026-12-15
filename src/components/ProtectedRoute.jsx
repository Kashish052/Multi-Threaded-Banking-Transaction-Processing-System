
import { Navigate, Outlet, useLocation } from "react-router-dom";
import { useAuth } from "../context/AuthContext";

export default function ProtectedRoute({ allowedRoles }) {
  const { isAuthenticated, user } = useAuth();
  const location = useLocation();

  if (!isAuthenticated) {
    return (
      <Navigate
        to="/login"
        replace
        state={{ from: location }}
      />
    );
  }

  if (allowedRoles && !allowedRoles.includes(user?.role)) {
    const destination =
      user?.role === "ADMIN"
        ? "/admin/dashboard"
        : "/customer/dashboard";

    return <Navigate to={destination} replace />;
  }

  return <Outlet />;
}
