
import { useState } from "react";
import { Navigate, useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "../context/AuthContext";

export default function Login() {
  const { login, isAuthenticated, user, loading } = useAuth();

  const navigate = useNavigate();
  const location = useLocation();

  const [form, setForm] = useState({
    email: "",
    password: "",
  });

  const [error, setError] = useState("");

  const destination = (loggedInUser) =>
    loggedInUser?.role === "ADMIN"
      ? "/admin/dashboard"
      : "/customer/dashboard";

  if (isAuthenticated) {
    return <Navigate to={destination(user)} replace />;
  }

  const handleChange = (event) => {
    const { name, value } = event.target;

    setForm((current) => ({
      ...current,
      [name]: value,
    }));
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    setError("");

    const email = form.email.trim().toLowerCase();

    try {
      const loggedInUser = await login({
        email,
        password: form.password,
      });

      const requestedPath = location.state?.from?.pathname;

      // Keep users within their authorized role routes.
      const roleHome = destination(loggedInUser);

      const safeRequestedPath =
        loggedInUser.role === "ADMIN"
          ? requestedPath?.startsWith("/admin/")
          : requestedPath?.startsWith("/customer/");

      navigate(
        safeRequestedPath ? requestedPath : roleHome,
        { replace: true }
      );
    } catch (err) {
      const message =
        err.response?.data?.message ||
        err.response?.data?.error ||
        "Invalid email or password. Please try again.";

      const lowerMessage = message.toLowerCase();

      // Redirect customers who need first-time email verification.
      const requiresVerification =
        lowerMessage.includes("verify") ||
        lowerMessage.includes("not active") ||
        lowerMessage.includes("inactive") ||
        lowerMessage.includes("unverified");

      if (requiresVerification) {
        navigate("/verify-email", {
          state: { email },
        });
        return;
      }

      setError(message);
    }
  };

  return (
    <main className="auth-page">
      <section className="auth-brand-panel">
        <div className="auth-brand-content">
          <div className="auth-logo">
            <span className="auth-logo-mark">B</span>
            <span>BANKFLOW</span>
          </div>

          <div>
            <p className="auth-eyebrow">
              PRIVATE DIGITAL BANKING
            </p>

            <h1>Banking built around your world.</h1>

            <p className="auth-description">
              A smarter way to manage accounts, monitor transactions,
              and stay in control of your finances.
            </p>
          </div>

          <div className="auth-brand-footer">
            SECURE BANKING EXPERIENCE
          </div>
        </div>
      </section>

      <section className="auth-form-panel">
        <div className="auth-form-container">
          <div className="auth-mobile-logo">
            <span className="auth-logo-mark">B</span>
            BANKFLOW
          </div>

          <p className="auth-eyebrow">WELCOME BACK</p>

          <h2>Sign in to your account</h2>

          <p className="auth-subtitle">
            Enter your credentials to continue to BankFlow.
          </p>

          {error && (
            <div className="auth-error" role="alert">
              {error}
            </div>
          )}

          <form onSubmit={handleSubmit}>
            <div className="auth-field">
              <label htmlFor="email">
                Email address
              </label>

              <input
                id="email"
                type="email"
                name="email"
                placeholder="you@example.com"
                value={form.email}
                onChange={handleChange}
                autoComplete="username"
                required
              />
            </div>

            <div className="auth-field">
              <label htmlFor="password">
                Password
              </label>

              <input
                id="password"
                type="password"
                name="password"
                placeholder="Enter your password"
                value={form.password}
                onChange={handleChange}
                autoComplete="current-password"
                required
              />
            </div>

            <button
              className="auth-submit-button"
              type="submit"
              disabled={loading}
            >
              {loading ? "Signing in..." : "Sign in"}

              {!loading && (
                <span aria-hidden="true">→</span>
              )}
            </button>
          </form>

          <p className="auth-security-note">
            Your banking session is protected with secure authentication.
          </p>
        </div>
      </section>
    </main>
  );
}
