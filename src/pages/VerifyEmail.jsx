
import { useState } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { authAPI } from "../services/api";

export default function VerifyEmail() {
  const navigate = useNavigate();
  const location = useLocation();

  const [form, setForm] = useState({
    email: location.state?.email || "",
    otp: "",
    newPassword: "",
    confirmPassword: "",
  });

  const [loading, setLoading] = useState(false);
  const [resending, setResending] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");

  const handleChange = (event) => {
    const { name, value } = event.target;

    if (name === "otp" && !/^\d{0,6}$/.test(value)) {
      return;
    }

    setForm((current) => ({
      ...current,
      [name]: value,
    }));

    setError("");
  };

  const handleVerify = async (event) => {
    event.preventDefault();

    setError("");
    setSuccess("");

    const email = form.email.trim().toLowerCase();

    if (!/^\d{6}$/.test(form.otp)) {
      setError("Please enter a valid six-digit OTP.");
      return;
    }

    if (form.newPassword.length < 8) {
      setError("Password must contain at least 8 characters.");
      return;
    }

    if (form.newPassword !== form.confirmPassword) {
      setError("Passwords do not match.");
      return;
    }

    setLoading(true);

    try {
      await authAPI.verifyOtp({
        email,
        otp: form.otp,
        newPassword: form.newPassword,
      });

      setSuccess(
        "Email verified successfully! Redirecting you to login..."
      );

      setTimeout(() => {
        navigate("/login", { replace: true });
      }, 1800);
    } catch (err) {
      setError(
        err.response?.data?.message ||
          err.response?.data?.detail ||
          "Verification failed. Please check your OTP and try again."
      );
    } finally {
      setLoading(false);
    }
  };

  const handleResendOtp = async () => {
    setError("");
    setSuccess("");

    const email = form.email.trim().toLowerCase();

    if (!email) {
      setError("Please enter your registered email address first.");
      return;
    }

    setResending(true);

    try {
      await authAPI.resendOtp({ email });

      setSuccess("A new verification OTP has been sent to your email.");

      setForm((current) => ({
        ...current,
        otp: "",
      }));
    } catch (err) {
      setError(
        err.response?.data?.message ||
          err.response?.data?.detail ||
          "Unable to resend OTP. Please try again later."
      );
    } finally {
      setResending(false);
    }
  };

  return (
    <div className="verification-page">
      <div className="verification-card">
        <div className="verification-brand">
          <div className="verification-brand-mark">B</div>
          <span>BankFlow</span>
        </div>

        <div className="verification-heading">
          <span className="verification-eyebrow">
            ACCOUNT ACTIVATION
          </span>

          <h1>Verify your email</h1>

          <p>
            Complete your email verification and create
            your BankFlow login password.
          </p>
        </div>

        {error && (
          <div className="verification-alert error" role="alert">
            {error}
          </div>
        )}

        {success && (
          <div className="verification-alert success" role="status">
            {success}
          </div>
        )}

        <form onSubmit={handleVerify}>
          <div className="verification-field">
            <label htmlFor="email">Email address</label>

            <input
              id="email"
              type="email"
              name="email"
              value={form.email}
              onChange={handleChange}
              placeholder="Enter your registered email"
              autoComplete="email"
              maxLength={160}
              required
            />
          </div>

          <div className="verification-field">
            <label htmlFor="otp">Email verification OTP</label>

            <input
              id="otp"
              type="text"
              name="otp"
              value={form.otp}
              onChange={handleChange}
              placeholder="Enter 6-digit OTP"
              inputMode="numeric"
              autoComplete="one-time-code"
              maxLength={6}
              required
            />

            <small>
              Enter the six-digit OTP sent to your registered email.
            </small>
          </div>

          <div className="verification-field">
            <label htmlFor="newPassword">Create password</label>

            <input
              id="newPassword"
              type="password"
              name="newPassword"
              value={form.newPassword}
              onChange={handleChange}
              placeholder="Create a new password"
              autoComplete="new-password"
              minLength={8}
              required
            />
          </div>

          <div className="verification-field">
            <label htmlFor="confirmPassword">
              Confirm password
            </label>

            <input
              id="confirmPassword"
              type="password"
              name="confirmPassword"
              value={form.confirmPassword}
              onChange={handleChange}
              placeholder="Confirm your password"
              autoComplete="new-password"
              minLength={8}
              required
            />
          </div>

          <button
            type="submit"
            className="verification-submit"
            disabled={loading || resending}
          >
            {loading ? "Verifying..." : "Verify Account"}
            <span>→</span>
          </button>
        </form>

        <button
          type="button"
          className="verification-resend"
          onClick={handleResendOtp}
          disabled={resending || loading}
        >
          {resending ? "Sending OTP..." : "Didn't receive OTP? Resend"}
        </button>

        <div className="verification-footer">
          Already verified? <Link to="/login">Sign in</Link>
        </div>

        <div className="verification-security">
          Your account is protected with secure email verification.
        </div>
      </div>
    </div>
  );
}
