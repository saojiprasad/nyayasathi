import { useState, type ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { Languages, Menu, X } from 'lucide-react';
import { Brand } from './AppShell';
import { languages, useI18n } from '../i18n/I18nProvider';

export function PublicLayout({ children }: { children: ReactNode }) {
  const [open, setOpen] = useState(false);
  const { language, setLanguage } = useI18n();
  return <div className="public-layout">
    <a className="skip-link" href="#main-content">Skip to main content</a>
    <header className="public-header"><div className="public-header__inner"><Brand /><button className="public-menu" onClick={() => setOpen(v => !v)} aria-expanded={open} aria-label="Toggle menu">{open ? <X /> : <Menu />}</button><nav className={open ? 'public-nav public-nav--open' : 'public-nav'} aria-label="Main navigation"><a href="#how-it-works">How it works</a><a href="#services">Services</a><a href="#trust">Trust & safety</a><label className="language-select"><Languages size={16} /><span className="sr-only">Choose language</span><select value={language} onChange={e => setLanguage(e.target.value as typeof language)}>{languages.map(item => <option key={item.code} value={item.code}>{item.nativeName}</option>)}</select></label><Link className="button button--secondary button--sm" to="/login">Sign in</Link><Link className="button button--primary button--sm" to="/login?mode=create">Get started</Link></nav></div></header>
    <main id="main-content" tabIndex={-1}>{children}</main>
    <footer className="public-footer"><div className="public-footer__grid"><div><Brand light /><p>Legal information and guided support, built for India’s languages and everyday realities.</p></div><div><h2>Platform</h2><a href="#services">Legal assistant</a><a href="#services">Documents</a><a href="#services">Lawyers</a></div><div><h2>Trust</h2><a href="#trust">Safety</a><Link to="/privacy">Privacy</Link><a href="mailto:grievance@nyayasathi.in">Grievance officer</a></div><div><h2>Important helplines</h2><a href="tel:112">Emergency · 112</a><a href="tel:181">Women · 181</a><a href="tel:1930">Cyber fraud · 1930</a></div></div><div className="public-footer__bottom"><span>© 2026 NyayaSathi. Built for access to justice.</span><span>Legal information, not a substitute for an advocate.</span></div></footer>
  </div>;
}
