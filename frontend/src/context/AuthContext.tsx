import { createContext, useContext, useMemo, useState, type ReactNode } from 'react';
import { demoUsers } from '../data/demo';
import { api } from '../services/api';
import type { User, UserRole } from '../types';

interface AuthValue {
  user: User;
  authenticated: boolean;
  demoMode: boolean;
  signIn: (role?: UserRole) => void;
  signInUser: (user: User) => void;
  signOut: () => void;
  switchRole: (role: UserRole) => void;
}

const AuthContext = createContext<AuthValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const demoMode = import.meta.env.VITE_ENABLE_DEMO_FALLBACK === 'true';
  const [role, setRole] = useState<UserRole>(() => (localStorage.getItem('nyaya-demo-role') as UserRole) || 'citizen');
  const [sessionUser, setSessionUser] = useState<User | null>(null);
  const [authenticated, setAuthenticated] = useState(() => demoMode && localStorage.getItem('nyaya-demo-auth') === 'true');
  const value = useMemo<AuthValue>(() => ({
    user: sessionUser || demoUsers[role], authenticated, demoMode,
    signIn: (nextRole = 'citizen') => { if (!demoMode) return; setSessionUser(null); setRole(nextRole); setAuthenticated(true); localStorage.setItem('nyaya-demo-auth', 'true'); localStorage.setItem('nyaya-demo-role', nextRole); },
    signInUser: (nextUser) => { setSessionUser(nextUser); setRole(nextUser.role); setAuthenticated(true); },
    signOut: () => { setAuthenticated(false); setSessionUser(null); api.auth.clearLocalToken(); localStorage.removeItem('nyaya-demo-auth'); },
    switchRole: (nextRole) => { if (!demoMode) return; setSessionUser(null); setRole(nextRole); setAuthenticated(true); localStorage.setItem('nyaya-demo-auth', 'true'); localStorage.setItem('nyaya-demo-role', nextRole); }
  }), [role, authenticated, demoMode, sessionUser]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) throw new Error('useAuth must be used inside AuthProvider');
  return context;
}
