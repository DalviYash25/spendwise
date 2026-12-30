import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import { ensureCsrfToken, setUnauthorizedHandler } from '../services/apiClient';
import {
  getCurrentUser,
  loginUser,
  logoutUser,
  registerUser,
} from '../services/authService';
import { startDemoSession, resetDemoData } from '../services/demoService';
import { useTheme } from './ThemeContext';

const AuthContext = createContext(null);
const AUTH_CHANNEL_NAME = 'spendwise-auth';

function broadcastAuthEvent(type) {
  if (typeof BroadcastChannel === 'undefined') {
    return;
  }
  try {
    const channel = new BroadcastChannel(AUTH_CHANNEL_NAME);
    channel.postMessage({ type });
    channel.close();
  } catch {
    // Ignore restricted/private browser contexts where BroadcastChannel is unavailable.
  }
}

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);
  const [authError, setAuthError] = useState(null);
  const [sessionExpiredNotice, setSessionExpiredNotice] = useState(false);
  const { setThemePreference } = useTheme();
  const userRef = useRef(null);

  useEffect(() => {
    userRef.current = user;
  }, [user]);

  const applyUser = useCallback(
    (nextUser) => {
      userRef.current = nextUser;
      setUser(nextUser);
      if (nextUser?.themePreference) {
        setThemePreference(nextUser.themePreference);
      }
    },
    [setThemePreference]
  );

  const loadCurrentUser = useCallback(
    async (signal) => {
      try {
        const current = await getCurrentUser(signal);
        applyUser(current);
        setAuthError(null);
        return current;
      } catch (err) {
        if (err?.name === 'CanceledError' || err?.code === 'ERR_CANCELED') {
          return null;
        }
        setUser(null);
        if (err?.response?.status !== 401) {
          setAuthError(err?.response?.data?.message || null);
        }
        return null;
      } finally {
        setLoading(false);
      }
    },
    [applyUser]
  );

  useEffect(() => {
    const controller = new AbortController();
    let active = true;

    getCurrentUser(controller.signal)
      .then((current) => {
        if (active) {
          applyUser(current);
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

    setUnauthorizedHandler((error) => {
      const wasDemo = Boolean(userRef.current?.isDemo);
      const serverMsg = error?.response?.data?.message || '';
      if (userRef.current) {
        setSessionExpiredNotice(
          wasDemo || /demo session has expired/i.test(serverMsg) ? 'demo' : 'session'
        );
      }
      userRef.current = null;
      setUser(null);
    });

    let authChannel = null;
    if (typeof BroadcastChannel !== 'undefined') {
      try {
        authChannel = new BroadcastChannel(AUTH_CHANNEL_NAME);
        authChannel.onmessage = (event) => {
          if (event?.data?.type === 'LOGOUT') {
            userRef.current = null;
            setUser(null);
            setAuthError(null);
            setSessionExpiredNotice(false);
          }
        };
      } catch {
        authChannel = null;
      }
    }

    return () => {
      active = false;
      controller.abort();
      setUnauthorizedHandler(null);
      if (authChannel) {
        authChannel.close();
      }
    };
  }, [applyUser]);

  const login = useCallback(
    async (credentials) => {
      setAuthError(null);
      setSessionExpiredNotice(false);
      const authenticatedUser = await loginUser(credentials);
      applyUser(authenticatedUser);
      return authenticatedUser;
    },
    [applyUser]
  );

  const register = useCallback(
    async (payload) => {
      setAuthError(null);
      setSessionExpiredNotice(false);
      const createdUser = await registerUser(payload);
      applyUser(createdUser);
      return createdUser;
    },
    [applyUser]
  );

  const startDemo = useCallback(async () => {
    setAuthError(null);
    setSessionExpiredNotice(false);
    const demoUser = await startDemoSession();
    applyUser(demoUser);
    return demoUser;
  }, [applyUser]);

  const resetDemo = useCallback(async () => {
    return resetDemoData();
  }, []);

  const logout = useCallback(async () => {
    try {
      await logoutUser();
    } finally {
      userRef.current = null;
      setUser(null);
      setAuthError(null);
      setSessionExpiredNotice(false);
      broadcastAuthEvent('LOGOUT');
    }
  }, []);

  const clearSessionAfterPasswordChange = useCallback(async () => {
    userRef.current = null;
    setUser(null);
    setAuthError(null);
    setSessionExpiredNotice(false);
    broadcastAuthEvent('LOGOUT');
    try {
      await ensureCsrfToken(true);
    } catch {
      // Next mutation will re-bootstrap CSRF token safely
    }
  }, []);

  const clearError = useCallback(() => setAuthError(null), []);
  const clearExpiredNotice = useCallback(() => setSessionExpiredNotice(false), []);

  const value = useMemo(
    () => ({
      user,
      // SpendWise stores and reports all ledger amounts in INR without FX conversion;
      // keep ledger formatting pinned to INR so amounts are never misleadingly relabeled.
      currency: 'INR',
      preferredCurrency: user?.preferredCurrency || 'INR',
      isAuthenticated: Boolean(user),
      isDemo: Boolean(user?.isDemo),
      loading,
      authError,
      sessionExpiredNotice,
      login,
      register,
      startDemo,
      resetDemo,
      logout,
      updateUser: applyUser,
      refreshUser: loadCurrentUser,
      clearSessionAfterPasswordChange,
      clearError,
      clearExpiredNotice,
    }),
    [
      user,
      loading,
      authError,
      sessionExpiredNotice,
      login,
      register,
      startDemo,
      resetDemo,
      logout,
      applyUser,
      loadCurrentUser,
      clearSessionAfterPasswordChange,
      clearError,
      clearExpiredNotice,
    ]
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
