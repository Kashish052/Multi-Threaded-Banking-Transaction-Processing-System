
import {
  createContext,
  useCallback,
  useContext,
  useMemo,
  useState,
} from "react";

import { authAPI } from "../services/api";

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [token, setToken] = useState(
    () => localStorage.getItem("bankflow_token")
  );

  const [user, setUser] = useState(() => {
    try {
      const savedUser = localStorage.getItem("bankflow_user");
      return savedUser ? JSON.parse(savedUser) : null;
    } catch {
      localStorage.removeItem("bankflow_user");
      return null;
    }
  });

  const [loading, setLoading] = useState(false);

  const saveSession = useCallback((authData) => {
    localStorage.setItem("bankflow_token", authData.token);

    const userData = {
      userId: authData.userId,
      fullName: authData.fullName,
      email: authData.email,
      role: authData.role,
      customerId: authData.customerId,
    };

    localStorage.setItem("bankflow_user", JSON.stringify(userData));

    setToken(authData.token);
    setUser(userData);

    return userData;
  }, []);

  const login = useCallback(
    async (credentials) => {
      setLoading(true);

      try {
        const response = await authAPI.login(credentials);
        return saveSession(response.data);
      } finally {
        setLoading(false);
      }
    },
    [saveSession]
  );

  const signup = useCallback(
    async (details) => {
      setLoading(true);

      try {
        const response = await authAPI.signup(details);
        return saveSession(response.data);
      } finally {
        setLoading(false);
      }
    },
    [saveSession]
  );

  const refreshUser = useCallback(async () => {
    if (!localStorage.getItem("bankflow_token")) {
      return null;
    }

    try {
      const response = await authAPI.me();
      const userData = response.data;

      localStorage.setItem("bankflow_user", JSON.stringify(userData));
      setUser(userData);

      return userData;
    } catch (error) {
      localStorage.removeItem("bankflow_token");
      localStorage.removeItem("bankflow_user");

      setToken(null);
      setUser(null);

      throw error;
    }
  }, []);

  const logout = useCallback(() => {
    localStorage.removeItem("bankflow_token");
    localStorage.removeItem("bankflow_user");

    setToken(null);
    setUser(null);
  }, []);

  const value = useMemo(
    () => ({
      token,
      user,
      loading,
      isAuthenticated: Boolean(token && user),
      isAdmin: user?.role === "ADMIN",
      isCustomer: user?.role === "CUSTOMER",
      login,
      signup,
      logout,
      refreshUser,
    }),
    [token, user, loading, login, signup, logout, refreshUser]
  );

  return (
    <AuthContext.Provider value={value}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const context = useContext(AuthContext);

  if (!context) {
    throw new Error("useAuth must be used inside AuthProvider.");
  }

  return context;
}

