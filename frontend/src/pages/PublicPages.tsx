import { useState, type FormEvent, type ReactNode } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { AlertCircle, ArrowRight, BookOpenCheck, Bot, Check, CheckCircle2, FilePenLine, Fingerprint, Globe2, Languages, LockKeyhole, Mail, MessageSquareText, Scale, ShieldCheck, Sparkles, Upload, UserCheck, Users } from 'lucide-react';
import { PublicLayout } from '../components/PublicLayout';
import { Button, Card } from '../components/ui';
import { useAuth } from '../context/AuthContext';
import { api, ApiError } from '../services/api';
import type { User, UserRole } from '../types';

export function LandingPage() {
  return <PublicLayout>
    <section className="hero"><div className="hero__content"><div className="hero__copy"><p className="hero__eyebrow"><Sparkles size={16} /> Understand your rights. Take the next step.</p><h1>Legal help that speaks <em>your language.</em></h1><p className="hero__lead">Get clear, source-backed legal information, prepare documents and connect with verified advocates—without the confusing jargon.</p><div className="hero__actions"><Link className="button button--primary button--lg" to="/login?mode=create">Ask a legal question <ArrowRight size={18} /></Link><Link className="button button--secondary button--lg" to="/app/learn">Explore legal guides</Link></div><div className="hero__trust"><span><CheckCircle2 /> Private by design</span><span><CheckCircle2 /> 10 Indian languages</span><span><CheckCircle2 /> Sources shown</span></div></div><HeroIllustration /></div></section>
    <section className="proof-strip" aria-label="Platform reach"><div><strong>10</strong><span>Indian languages</span></div><div><strong>24×7</strong><span>Guided information</span></div><div><strong>100%</strong><span>Source transparency</span></div><div><strong>112</strong><span>Safety-first escalation</span></div></section>
    <section id="services" className="landing-section"><div className="section-heading"><p className="eyebrow">One trusted place</p><h2>From confusion to a clear next step</h2><p>NyayaSathi helps with everyday legal needs while keeping you in control.</p></div><div className="feature-grid">
      <Feature icon={<MessageSquareText />} title="Ask in plain language" copy="Share what happened by typing or voice. Get a structured answer with sources, confidence and practical next steps." link="Try the legal assistant" />
      <Feature icon={<FilePenLine />} title="Create and explain documents" copy="Build notices and complaints with guided questions, or upload a document for a clause-by-clause explanation." link="Explore documents" />
      <Feature icon={<UserCheck />} title="Speak to a verified advocate" copy="Compare expertise, languages, fees and availability before booking a confidential consultation." link="Find an advocate" />
    </div></section>
    <section id="how-it-works" className="landing-section landing-section--tinted"><div className="split-section"><div><p className="eyebrow">How it works</p><h2>Help that meets you where you are</h2><p className="large-copy">No legal vocabulary needed. NyayaSathi asks one clear question at a time and shows why each detail matters.</p><ol className="steps"><li><span>1</span><div><strong>Tell us what happened</strong><p>Choose a topic or describe it in your own words.</p></div></li><li><span>2</span><div><strong>Review trusted information</strong><p>See relevant law, uncertainty and state-specific caveats.</p></div></li><li><span>3</span><div><strong>Choose your next step</strong><p>Save a matter, prepare a document or book an advocate.</p></div></li></ol></div><div className="language-showcase"><div className="language-showcase__head"><Languages /><div><strong>Built for India’s languages</strong><span>Switch at any time</span></div></div><div className="language-cloud"><span>English</span><span>हिन्दी</span><span>বাংলা</span><span>తెలుగు</span><span>मराठी</span><span>தமிழ்</span><span>ગુજરાતી</span><span>ಕನ್ನಡ</span><span>മലയാളം</span><span>ਪੰਜਾਬੀ</span></div><p><Globe2 size={17} /> Answers preserve legal terms while explaining them in familiar words.</p></div></div></section>
    <section id="trust" className="landing-section"><div className="section-heading"><p className="eyebrow">Responsible by design</p><h2>Trust is a product feature</h2></div><div className="trust-grid"><div><ShieldCheck /><h3>Safety before answers</h3><p>Urgent risks are routed to official helplines and human support.</p></div><div><BookOpenCheck /><h3>Sources you can inspect</h3><p>Important claims link to legislation and official guidance.</p></div><div><Fingerprint /><h3>You control your data</h3><p>Clear consent, purpose limits and one-place deletion controls.</p></div><div><Users /><h3>Human review</h3><p>High-impact drafts and uncertain answers can reach qualified advocates.</p></div></div></section>
    <section className="cta-section"><Scale aria-hidden="true" /><h2>You do not have to figure it out alone.</h2><p>Start with a question. NyayaSathi will help you organise the rest.</p><Link to="/login?mode=create" className="button button--primary button--lg">Get started free <ArrowRight size={18} /></Link></section>
  </PublicLayout>;
}

function HeroIllustration() {
  return <div className="hero-visual" aria-label="Example NyayaSathi legal assistant answer"><div className="hero-visual__glow" /><div className="assistant-preview"><div className="assistant-preview__top"><span className="brand__mark"><Scale size={19} /></span><div><strong>NyayaSathi Assistant</strong><small><span /> Source-aware · Private</small></div></div><div className="preview-question">My landlord has not returned my ₹40,000 deposit. What can I do?</div><div className="preview-answer"><span className="preview-spark"><Bot /></span><div><p>Start with a written demand and keep your agreement, payment records and move-out evidence.</p><ul><li><Check /> Set a clear 7–15 day deadline</li><li><Check /> Save every message and receipt</li><li><Check /> Check your state’s rent authority</li></ul><div className="preview-sources"><span>82% confidence</span><span>2 verified sources</span></div></div></div><div className="preview-disclaimer"><LockKeyhole /> Your conversation is encrypted and never public.</div></div><div className="floating-card floating-card--one"><ShieldCheck /> Safety checked</div><div className="floating-card floating-card--two"><Upload /> Draft notice ready</div></div>;
}

function Feature({ icon, title, copy, link }: { icon: ReactNode; title: string; copy: string; link: string }) {
  return <article className="feature-card"><div className="feature-card__icon">{icon}</div><h3>{title}</h3><p>{copy}</p><Link to="/login">{link} <ArrowRight size={16} /></Link></article>;
}

export function LoginPage() {
  const { signIn, signInUser, demoMode } = useAuth();
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const [creating, setCreating] = useState(params.get('mode') === 'create');
  const [role, setRole] = useState<UserRole>('citizen');
  const [step, setStep] = useState<'details' | 'otp'>('details');
  const [phone, setPhone] = useState('');
  const [otp, setOtp] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [displayName, setDisplayName] = useState('');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [busy, setBusy] = useState(false);
  const submit = async (event: FormEvent) => {
    event.preventDefault();
    setError('');
    if (demoMode) {
      if (step === 'details') { setStep('otp'); return; }
      signIn(role);
      navigate(role === 'citizen' ? '/app' : role === 'lawyer' ? '/lawyer' : '/admin');
      return;
    }
    setBusy(true);
    try {
      if (creating) {
        const accepted = await api.auth.register({ email, password, displayName });
        setNotice(accepted.data.message);
        setCreating(false);
        setPassword('');
        return;
      }
      const session = await api.auth.login({ email, password });
      const candidate = String(session.data.roles?.[0] || 'CITIZEN').toLowerCase();
      const accountRole: UserRole = candidate === 'lawyer' || candidate === 'admin' ? candidate : 'citizen';
      const account: User = { id: session.data.userId, name: displayName || email.split('@')[0], email, phone: '', role: accountRole, language: 'en', state: 'Not set' };
      signInUser(account);
      navigate(accountRole === 'citizen' ? '/app' : accountRole === 'lawyer' ? '/lawyer' : '/admin');
    } catch (reason) {
      setError(reason instanceof ApiError ? reason.message : 'Sign-in could not be completed. Please try again.');
    } finally { setBusy(false); }
  };
  const resendVerification = async () => {
    setError(''); setNotice('');
    if (!email || !password) { setError('Enter your email and password first.'); return; }
    setBusy(true);
    try { const accepted = await api.auth.resendVerification({ email, password }); setNotice(accepted.data.message); }
    catch (reason) { setError(reason instanceof ApiError ? reason.message : 'A verification email could not be requested.'); }
    finally { setBusy(false); }
  };
  return <div className="auth-page"><div className="auth-page__brand"><Link to="/"><Scale /><strong>NyayaSathi</strong></Link><div><p>“Justice is the sum of all moral duty.”</p><span>— William Godwin</span></div><small>Secure · Inclusive · Source-aware</small></div><main className="auth-panel"><Link to="/" className="auth-back">← Back to home</Link><Card className="auth-card"><p className="eyebrow">{creating ? 'Create your account' : 'Welcome back'}</p><h1>{creating ? 'Start with NyayaSathi' : 'Sign in securely'}</h1><p>{demoMode ? 'Use any demo mobile number and OTP to explore.' : 'Use your registered email and password.'}</p><div className="auth-tabs"><button type="button" className={!creating ? 'active' : ''} onClick={() => setCreating(false)}>Sign in</button><button type="button" className={creating ? 'active' : ''} onClick={() => setCreating(true)}>Create account</button></div><form onSubmit={submit}>
    {demoMode ? <><fieldset><legend>Choose workspace <span>(demo)</span></legend><div className="role-options">{(['citizen', 'lawyer', 'admin'] as UserRole[]).map(item => <label key={item}><input type="radio" name="role" value={item} checked={role === item} onChange={() => setRole(item)} /><span>{item === 'citizen' ? 'Citizen' : item === 'lawyer' ? 'Advocate' : 'Administrator'}</span></label>)}</div></fieldset>{step === 'details' ? <label className="field"><span>Mobile number</span><div className="phone-field"><span>+91</span><input required inputMode="tel" pattern="[0-9]{10}" maxLength={10} value={phone} onChange={e => setPhone(e.target.value.replace(/\D/g, ''))} placeholder="10-digit number" /></div><small>Fictional demo input is kept only in this browser.</small></label> : <div><label className="field"><span>Enter 6-digit OTP</span><input required autoFocus inputMode="numeric" pattern="[0-9]{6}" maxLength={6} value={otp} onChange={e => setOtp(e.target.value.replace(/\D/g, ''))} placeholder="• • • • • •" /></label><button type="button" className="text-button" onClick={() => setStep('details')}>Change number</button></div>}</> : <>{creating && <label className="field"><span>Display name</span><input required autoComplete="name" value={displayName} onChange={e => setDisplayName(e.target.value)} /></label>}<label className="field"><span>Email address</span><input required type="email" autoComplete="email" value={email} onChange={e => setEmail(e.target.value)} /></label><label className="field"><span>Password</span><input required type="password" minLength={12} autoComplete={creating ? 'new-password' : 'current-password'} value={password} onChange={e => setPassword(e.target.value)} /><small>Use at least 12 characters.</small></label></>}
    {!demoMode && !creating && <button type="button" className="text-button" disabled={busy} onClick={() => void resendVerification()}>Resend verification email</button>}
    {notice && <div className="toast-inline" role="status"><CheckCircle2 size={17} />{notice}</div>}
    {error && <div className="form-error" role="alert"><AlertCircle size={17} />{error}</div>}
    <Button size="lg" className="full-width" type="submit" disabled={busy}>{busy ? 'Please wait…' : demoMode ? step === 'details' ? 'Continue securely' : 'Verify and continue' : creating ? 'Create account' : 'Sign in'} <ArrowRight size={18} /></Button>
    {creating && <label className="consent-check"><input required type="checkbox" /><span>I agree to the Terms and acknowledge the Privacy Notice. I understand NyayaSathi provides legal information, not legal advice.</span></label>}
  </form>{demoMode && <div className="demo-note"><Sparkles /> Demo mode accepts any 10-digit number and any 6-digit OTP.</div>}</Card><p className="auth-help">Having trouble? <a href="mailto:support@nyayasathi.in">Contact support</a></p></main></div>;
}

export function VerifyEmailPage() {
  const [params] = useSearchParams();
  const token = params.get('token') || '';
  const [status, setStatus] = useState<'ready' | 'working' | 'done' | 'error'>(token ? 'ready' : 'error');
  const [message, setMessage] = useState(token ? 'Confirm this email to activate your NyayaSathi account.' : 'This verification link is missing its token.');
  const verify = async () => {
    if (!token) return;
    setStatus('working');
    try {
      await api.auth.verifyEmail(token);
      setStatus('done');
      setMessage('Your email is verified. You can now sign in.');
    } catch {
      setStatus('error');
      setMessage('This link is invalid or expired. Request a fresh verification email from sign in.');
    }
  };
  return <div className="auth-page"><div className="auth-page__brand"><Link to="/"><Scale /><strong>NyayaSathi</strong></Link><div><p>Verify once. Keep your account protected.</p></div><small>Secure · Inclusive · Source-aware</small></div><main className="auth-panel"><Card className="auth-card email-verification"><span className={status === 'done' ? 'verification-symbol success' : status === 'error' ? 'verification-symbol error' : 'verification-symbol'}>{status === 'done' ? <CheckCircle2 /> : status === 'error' ? <AlertCircle /> : <Mail />}</span><p className="eyebrow">Account verification</p><h1>{status === 'done' ? 'Email verified' : 'Confirm your email'}</h1><p>{message}</p>{status === 'ready' && <Button size="lg" className="full-width" onClick={() => void verify()}>Verify email <ArrowRight /></Button>}{status === 'working' && <Button size="lg" className="full-width" disabled>Verifying…</Button>}{status === 'done' && <Link className="button button--primary button--lg full-width" to="/login">Continue to sign in</Link>}{status === 'error' && <Link className="button button--secondary button--lg full-width" to="/login">Back to sign in</Link>}</Card></main></div>;
}

export function PrivacyPage() {
  return <PublicLayout><article className="legal-page"><p className="eyebrow">Privacy centre</p><h1>Your information. Your choices.</h1><p className="legal-page__lead">This product-ready summary explains how NyayaSathi handles personal data. Deployment counsel should align the final notice with applicable Indian data-protection rules and actual processors.</p><nav aria-label="Privacy page sections"><a href="#collect">What we collect</a><a href="#use">How we use it</a><a href="#rights">Your choices</a><a href="#security">Security</a></nav><section id="collect"><h2>What we collect</h2><p>Account details, the legal information you choose to share, documents you upload, appointments, consents, device security signals and service logs. We ask you not to submit Aadhaar numbers, passwords, bank PINs or unrelated sensitive information.</p></section><section id="use"><h2>How we use information</h2><p>To provide requested features, secure accounts, improve quality with appropriate safeguards, meet legal duties and connect you with an advocate when you ask. We do not sell personal information or use private legal conversations for advertising.</p></section><section id="rights"><h2>Your controls</h2><p>Access, correct, download or request deletion from Profile & privacy. You can separately control product analytics, quality improvement, reminders and advocate sharing. Some records may be retained where law or dispute handling requires it.</p></section><section id="security"><h2>Security and retention</h2><p>Encryption in transit and at rest, role-based access, audit logs, short-lived sessions and periodic review protect data. Retention is purpose-based; deleted items enter a documented deletion workflow.</p></section><section><h2>Contact and grievance</h2><p>Email <a href="mailto:grievance@nyayasathi.in">grievance@nyayasathi.in</a>. Include your account phone’s last four digits, not full identity documents. For an account request, use the authenticated privacy centre where possible.</p></section><p className="legal-page__updated">Last updated: 1 July 2026 · Version 1.0</p></article></PublicLayout>;
}
