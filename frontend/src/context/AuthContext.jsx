import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { setUnauthorizedHandler } from '../services/apiClient';
import {
  getCurrentUser,
  loginUser,
  logoutUser,
  registerUser,
} from '../services/authService';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);
  const [authError, setAuthError] = useState(null);

  const loadCurrentUser = useCallback(async (signal) => {
    try {
      const current = await getCurrentUser(signal);
      setUser(current);
      setAuthError(null);
      return current;
    } catch (err) {
      if (err?.name === 'CanceledError' || err?.code === 'ERR_CANCELED') {
        return null;
      }
      if (err?.response?.status === 401) {
        setUser(null);
        return null;
      }
      setUser(null);
      setAuthError(err?.response?.data?.message || null);
      return null;
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    let active = true;

    getCurrentUser(controller.signal)
      .then((current) => {
        if (active) {
          setUser(current);
          setAuthError(null);
        }
      })
      .catch((err) => {
        if (!active || err?.name === 'CanceledError' || err?.code === 'ERR_CANCELED') {
          return;
        }
        setUser(null);
        if (err?.response?.status !== 401) {
          setAuthError(err?.response?.data?.message || null);
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });

    setUnauthorizedHandler(() => {
      setUser(null);
    });

    return () => {
      active = false;
      controller.abort();
      setUnauthorizedHandler(null);
    };
  }, []);

  const login = useCallback(async (credentials) => {
    setAuthError(null);
    const authenticatedUser = await loginUser(credentials);
    setUser(authenticatedUser);
    return authenticatedUser;
  }, []);

  const register = useCallback(async (payload) => {
    setAuthError(null);
    const createdUser = await registerUser(payload);
    setUser(createdUser);
    return createdUser;
  }, []);

  const logout = useCallback(async () => {
    try {
      await logoutUser();
    } finally {
      setUser(null);
      setAuthError(null);
    }
  }, []);

  const clearError = useCallback(() => setAuthError(null), []);

  const value = useMemo(
    () => ({
      user,
      isAuthenticated: Boolean(user),
      loading,
      authError,
      login,
      register,
      logout,
      refreshUser: loadCurrentUser,
      clearError,
    }),
    [user, loading, authError, login, register, logout, loadCurrentUser, clearError]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

// eslint-disable-next-line react-refresh/only-export-components
export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return ctx;
}
