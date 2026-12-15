
import axios from "axios";

const API_BASE_URL =
    import.meta.env.VITE_API_BASE_URL ||
    "http://localhost:8080/api";

const api = axios.create({
    baseURL: API_BASE_URL,
    headers: {
        "Content-Type": "application/json",
    },
});

api.interceptors.request.use(
    (config) => {
        const token = localStorage.getItem("bankflow_token");

        if (token) {
            config.headers.Authorization = `Bearer ${token}`;
        }

        return config;
    },
    (error) => Promise.reject(error)
);

api.interceptors.response.use(
    (response) => response,
    (error) => {
        if (error.response?.status === 401) {
            const url = error.config?.url || "";

            const publicAuthEndpoints = [
                "/auth/login",
                "/auth/signup",
                "/auth/verify-otp",
                "/auth/resend-otp",
            ];

            const isPublicAuthRequest =
                publicAuthEndpoints.some((endpoint) =>
                    url.includes(endpoint)
                );

            if (!isPublicAuthRequest) {
                localStorage.removeItem("bankflow_token");
                localStorage.removeItem("bankflow_user");
                window.location.href = "/login";
            }
        }

        return Promise.reject(error);
    }
);

export const authAPI = {
    login: (credentials) =>
        api.post("/auth/login", credentials),

    signup: (data) =>
        api.post("/auth/signup", data),

    me: () =>
        api.get("/auth/me"),

    verifyOtp: (data) =>
        api.post("/auth/verify-otp", data),

    resendOtp: (data) =>
        api.post("/auth/resend-otp", data),
};

export const adminAPI = {
    createCustomer: (data) =>
        api.post("/auth/admin/create-customer", data),
};

export const dashboardAPI = {
    getStats: () =>
        api.get("/dashboard/stats"),
};

export const getDashboardStats = () =>
    api.get("/dashboard/stats");

export const accountAPI = {
    getAll: (params = {}) =>
        api.get("/accounts", { params }),

    block: (accountNo) =>
        api.patch(
            `/accounts/${encodeURIComponent(accountNo)}/block`
        ),
};

export const transactionAPI = {
    getAll: (params = {}) =>
        api.get("/transactions", { params }),

    create: (transaction) =>
        api.post("/transactions", transaction),
};

export const processTransaction = (transaction) =>
    api.post("/transactions", transaction);

export const reportsAPI = {
    getSummary: (params = {}) =>
        api.get("/reports/summary", { params }),

    getTrends: (params = {}) =>
        api.get("/reports/trends", { params }),

    getDistribution: (params = {}) =>
        api.get("/reports/distribution", { params }),

    getTransactions: (params = {}) =>
        api.get("/reports/transactions", { params }),

    getTopAccounts: (params = {}) =>
        api.get("/reports/top-accounts", { params }),

    getFailedByReason: (params = {}) =>
        api.get("/reports/failed-by-reason", { params }),

    getDailyAmountByType: (params = {}) =>
        api.get("/reports/daily-amount-by-type", { params }),

    getAccountsAboveThreshold: (params = {}) =>
        api.get("/reports/accounts-above-threshold", { params }),
};

export default api;
