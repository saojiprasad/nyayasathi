import { useEffect, useState, type ReactNode } from 'react';
import { Link, NavLink, useLocation, useNavigate } from 'react-router-dom';
import { BarChart3, BookOpen, BriefcaseBusiness, CalendarDays, ChevronDown, CircleDollarSign, ClipboardCheck, FileClock, FileText, Gavel, Home, Languages, LayoutDashboard, Menu, MessageSquareText, Scale, Search, ShieldCheck, UserCircle, Users, X } from 'lucide-react';
import clsx from 'clsx';
import { useAuth } from '../context/AuthContext';
import { languages, useI18n } from '../i18n/I18nProvider';
import type { UserRole } from '../types';

const citizenNav = [
  { to: '/app', labelKey: 'nav.home', icon: Home, end: true }, { to: '/app/chat', labelKey: 'nav.chat', icon: MessageSquareText },
  { to: '/app/documents', labelKey: 'nav.documents', icon: FileText }, { to: '/app/cases', labelKey: 'nav.matters', icon: BriefcaseBusiness },
  { to: '/app/lawyers', labelKey: 'nav.lawyers', icon: Search }, { to: '/app/learn', labelKey: 'nav.learn', icon: BookOpen }, { to: '/app/profile', labelKey: 'nav.profile', icon: UserCircle }
] as const;
const lawyerNav = [
  { to: '/lawyer', label: 'Overview', icon: LayoutDashboard, end: true }, { to: '/lawyer/appointments', label: 'Appointments', icon: CalendarDays },
  { to: '/lawyer/review-queue', label: 'AI review queue', icon: ClipboardCheck }, { to: '/lawyer/earnings', label: 'Earnings', icon: CircleDollarSign },
  { to: '/lawyer/profile', label: 'Public profile', icon: UserCircle }
] as const;
const adminNav = [
  { to: '/admin', label: 'Overview', icon: LayoutDashboard, end: true }, { to: '/admin/verification', label: 'Lawyer verification', icon: ShieldCheck },
  { to: '/admin/moderation', label: 'Safety & moderation', icon: Gavel }, { to: '/admin/knowledge', label: 'Knowledge base', icon: BookOpen },
  { to: '/admin/audit', label: 'Audit log', icon: FileClock }, { to: '/admin/analytics', label: 'Analytics', icon: BarChart3 }
] as const;

export function AppShell({ children, role }: { children: ReactNode; role: UserRole }) {
  const [open, setOpen] = useState(false);
  const { pathname } = useLocation();
  const navigate = useNavigate();
  const { user, switchRole, demoMode } = useAuth();
  const { language, setLanguage, t } = useI18n();
  useEffect(() => setOpen(false), [pathname]);
  const nav = role === 'citizen' ? citizenNav : role === 'lawyer' ? lawyerNav : adminNav;
  const roleHome: Record<UserRole, string> = { citizen: '/app', lawyer: '/lawyer', admin: '/admin' };
  const changeRole = (next: UserRole) => { switchRole(next); navigate(roleHome[next]); };
  return <div className="app-shell">
    <a className="skip-link" href="#main-content">Skip to main content</a>
    <header className="mobile-header"><button className="icon-button" onClick={() => setOpen(true)} aria-label="Open navigation"><Menu /></button><Brand compact />{demoMode && <span className="demo-chip">Demo</span>}</header>
    <div className={clsx('shell-overlay', open && 'shell-overlay--open')} onClick={() => setOpen(false)} aria-hidden="true" />
    <aside className={clsx('sidebar', open && 'sidebar--open')} aria-label={`${role} navigation`}>
      <div className="sidebar__top"><Brand /><button className="icon-button sidebar__close" onClick={() => setOpen(false)} aria-label="Close navigation"><X /></button></div>
      <div className="workspace-pill"><span>{role === 'citizen' ? 'Personal workspace' : role === 'lawyer' ? 'Advocate workspace' : 'Administration'}</span><small>{demoMode ? 'Secure demo environment' : 'Authenticated workspace'}</small></div>
      <nav className="sidebar__nav">{nav.map(item => {
        const Icon = item.icon;
        const label = 'labelKey' in item ? t(item.labelKey) : item.label;
        return <NavLink key={item.to} to={item.to} end={'end' in item && item.end} className={({ isActive }) => clsx('nav-link', isActive && 'nav-link--active')}><Icon size={20} aria-hidden="true" /><span>{label}</span></NavLink>;
      })}</nav>
      <div className="sidebar__footer">{demoMode && <div className="demo-role"><label htmlFor="role-switch">View demo as</label><select id="role-switch" value={role} onChange={e => changeRole(e.target.value as UserRole)}><option value="citizen">Citizen</option><option value="lawyer">Lawyer</option><option value="admin">Administrator</option></select><ChevronDown size={15} aria-hidden="true" /></div>}<Link to="/" className="sidebar-home-link">About NyayaSathi</Link></div>
    </aside>
    <div className="shell-content">
      <header className="topbar"><div><p className="topbar__welcome">Welcome back,</p><strong>{user.name}</strong></div><div className="topbar__actions"><label className="language-select"><Languages size={17} aria-hidden="true" /><span className="sr-only">{t('common.language')}</span><select value={language} onChange={e => setLanguage(e.target.value as typeof language)}>{languages.map(item => <option value={item.code} key={item.code}>{item.nativeName}</option>)}</select></label>{demoMode && <span className="demo-chip">Demo mode</span>}<span className="avatar" aria-hidden="true">{user.name.split(' ').filter(part => !part.endsWith('.')).slice(0, 2).map(part => part[0]).join('')}</span></div></header>
      <main id="main-content" className="main-content" tabIndex={-1}>{children}</main>
    </div>
  </div>;
}

export function Brand({ compact = false, light = false }: { compact?: boolean; light?: boolean }) {
  return <Link to="/" className={clsx('brand', compact && 'brand--compact', light && 'brand--light')} aria-label="NyayaSathi home"><span className="brand__mark"><Scale size={compact ? 19 : 22} /></span><span className="brand__text"><strong>NyayaSathi</strong>{!compact && <small>न्याय, सरल भाषा में</small>}</span></Link>;
}
