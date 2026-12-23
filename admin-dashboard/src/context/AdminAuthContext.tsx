import React, { createContext, useContext, useState } from 'react';
import { ADMIN_PROFILE_KEY, ADMIN_TOKEN_KEY, adminApi } from '../api/client';
import type { AdminProfile } from '../types';

interface AdminAuthContextValue {
  admin: AdminProfile | null;
  token: string | null;
  login: (username: string, password: string) => Promise<void>;
  logout: () => void;
}

const AdminAuthContext = createContext<AdminAuthContextValue | null>(null);

export function AdminAuthProvider({ children }: { children: React.ReactNode }) {
  const [token, setToken] = useState<string | null>(() => sessionStorage.getItem(ADMIN_TOKEN_KEY));
  const [admin, setAdmin] = useState<AdminProfile | null>(() => {
    const raw = sessionStorage.getItem(ADMIN_PROFILE_KEY);
    return raw ? (JSON.parse(raw) as AdminProfile) : null;
  });

  const login = async (username: string, password: string) => {
    const res = await adminApi.login(username, password);
    sessionStorage.setItem(ADMIN_TOKEN_KEY, res.accessToken);
    sessionStorage.setItem(ADMIN_PROFILE_KEY, JSON.stringify(res.admin));
    setToken(res.accessToken);
    setAdmin(res.admin);
  };

  const logout = () => {
    sessionStorage.removeItem(ADMIN_TOKEN_KEY);
    sessionStorage.removeItem(ADMIN_PROFILE_KEY);
    setToken(null);
    setAdmin(null);
  };

  return (
    <AdminAuthContext.Provider value={{ admin, token, login, logout }}>
      {children}
    </AdminAuthContext.Provider>
  );
}

export function useAdminAuth() {
  const ctx = useContext(AdminAuthContext);
  if (!ctx) throw new Error('useAdminAuth must be used inside AdminAuthProvider');
  return ctx;
}
