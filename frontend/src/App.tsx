import { Navigate, Route, Routes, useLocation } from 'react-router-dom';
import { useEffect, type ReactNode } from 'react';
import { AlertTriangle, ArrowRight, ServerCog, ShieldCheck } from 'lucide-react';
import { AppShell } from './components/AppShell';
import { PwaPrompt } from './components/PwaPrompt';
import { useAuth } from './context/AuthContext';
import type { UserRole } from './types';
import { LandingPage, LoginPage, PrivacyPage, VerifyEmailPage } from './pages/PublicPages';
import { CasesPage, CitizenDashboardPage, DocumentsPage, LawyersPage, LearningPage, LegalChatPage, ProfilePage } from './pages/CitizenPages';
import { AppointmentsPage, EarningsPage, LawyerDashboardPage, LawyerProfilePage, ReviewQueuePage } from './pages/LawyerPages';
import { AdminDashboardPage, AnalyticsPage, AuditLogPage, KnowledgeBasePage, ModerationPage, VerificationPage } from './pages/AdminPages';

function RoleLayout({ role, children }: { role: UserRole; children: ReactNode }) {
  const { authenticated, user, demoMode } = useAuth();
  if (!authenticated) return <Navigate to="/login" replace />;
  if (user.role !== role) {
    const home: Record<UserRole, string> = { citizen: '/app', lawyer: '/lawyer', admin: '/admin' };
    return <Navigate to={home[user.role]} replace />;
  }
  if (!demoMode) return <AppShell role={role}><LiveWorkspaceUnavailable role={role} /></AppShell>;
  return <AppShell role={role}>{children}</AppShell>;
}

function LiveWorkspaceUnavailable({ role }: { role: UserRole }) {
  const { signOut } = useAuth();
  const title = role === 'citizen' ? 'Citizen workspace' : role === 'lawyer' ? 'Advocate workspace' : 'Administration workspace';
  return <div className="live-workspace-gate"><section><span className="live-workspace-gate__icon"><ServerCog /></span><p className="eyebrow">Live integration status</p><h1>{title} is not enabled in this frontend build</h1><p>Your account is authenticated, but this source version has not connected every workspace loader and action to the live platform API. To protect you from mistaking fictional showcase records for real legal data, the workspace is intentionally unavailable.</p><div className="gate-safety"><ShieldCheck /><span>No demo records were loaded and no legal action was submitted.</span></div><div className="gate-actions"><a className="button button--secondary" href="mailto:support@nyayasathi.in">Contact deployment support</a><button className="button button--primary" onClick={() => signOut()}>Sign out <ArrowRight /></button></div><aside><AlertTriangle /><span>Developers can evaluate all designed journeys by explicitly enabling the labelled demo flag described in the frontend README. Never enable it in production.</span></aside></section></div>;
}

function RouteAnnouncer() {
  const { pathname } = useLocation();
  useEffect(() => { window.scrollTo({ top: 0, behavior: 'auto' }); }, [pathname]);
  return null;
}

function NotFoundPage() {
  return <main className="not-found"><div><span>404</span><h1>This page could not be found</h1><p>The link may be old, or you may not have access to this workspace.</p><a className="button button--primary" href="/">Return to NyayaSathi</a></div></main>;
}

export default function App() {
  return <><RouteAnnouncer /><Routes>
    <Route path="/" element={<LandingPage />} />
    <Route path="/login" element={<LoginPage />} />
    <Route path="/verify-email" element={<VerifyEmailPage />} />
    <Route path="/privacy" element={<PrivacyPage />} />
    <Route path="/app" element={<RoleLayout role="citizen"><CitizenDashboardPage /></RoleLayout>} />
    <Route path="/app/chat" element={<RoleLayout role="citizen"><LegalChatPage /></RoleLayout>} />
    <Route path="/app/documents" element={<RoleLayout role="citizen"><DocumentsPage /></RoleLayout>} />
    <Route path="/app/cases" element={<RoleLayout role="citizen"><CasesPage /></RoleLayout>} />
    <Route path="/app/lawyers" element={<RoleLayout role="citizen"><LawyersPage /></RoleLayout>} />
    <Route path="/app/learn" element={<RoleLayout role="citizen"><LearningPage /></RoleLayout>} />
    <Route path="/app/profile" element={<RoleLayout role="citizen"><ProfilePage /></RoleLayout>} />
    <Route path="/lawyer" element={<RoleLayout role="lawyer"><LawyerDashboardPage /></RoleLayout>} />
    <Route path="/lawyer/appointments" element={<RoleLayout role="lawyer"><AppointmentsPage /></RoleLayout>} />
    <Route path="/lawyer/review-queue" element={<RoleLayout role="lawyer"><ReviewQueuePage /></RoleLayout>} />
    <Route path="/lawyer/earnings" element={<RoleLayout role="lawyer"><EarningsPage /></RoleLayout>} />
    <Route path="/lawyer/profile" element={<RoleLayout role="lawyer"><LawyerProfilePage /></RoleLayout>} />
    <Route path="/admin" element={<RoleLayout role="admin"><AdminDashboardPage /></RoleLayout>} />
    <Route path="/admin/verification" element={<RoleLayout role="admin"><VerificationPage /></RoleLayout>} />
    <Route path="/admin/moderation" element={<RoleLayout role="admin"><ModerationPage /></RoleLayout>} />
    <Route path="/admin/knowledge" element={<RoleLayout role="admin"><KnowledgeBasePage /></RoleLayout>} />
    <Route path="/admin/audit" element={<RoleLayout role="admin"><AuditLogPage /></RoleLayout>} />
    <Route path="/admin/analytics" element={<RoleLayout role="admin"><AnalyticsPage /></RoleLayout>} />
    <Route path="*" element={<NotFoundPage />} />
  </Routes><PwaPrompt /></>;
}
