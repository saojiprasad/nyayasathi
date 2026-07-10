import { AlertTriangle, CheckCircle2, ExternalLink, Info, PhoneCall, ShieldCheck } from 'lucide-react';
import { useState } from 'react';
import type { Citation } from '../types';
import { Badge, Button } from './ui';
import { useI18n } from '../i18n/I18nProvider';

export function SafetyBanner({ compact = false }: { compact?: boolean }) {
  const { t } = useI18n();
  return <aside className={compact ? 'safety-banner safety-banner--compact' : 'safety-banner'} aria-label="Emergency support">
    <ShieldCheck aria-hidden="true" size={22} /><div><strong>{t('safety.title')}</strong><span>{t('safety.copy')}</span></div>
    {!compact && <a className="button button--secondary button--sm" href="tel:112"><PhoneCall size={16} /> Call 112</a>}
  </aside>;
}

export function LegalDisclaimer({ compact = false }: { compact?: boolean }) {
  const { t } = useI18n();
  return <aside className={compact ? 'disclaimer disclaimer--compact' : 'disclaimer'}><Info size={18} aria-hidden="true" /><p>{t('disclaimer')}</p></aside>;
}

export function Confidence({ score }: { score: number }) {
  const percent = Math.round(score * 100);
  const tone = score >= .8 ? 'success' : score >= .6 ? 'warning' : 'danger';
  const label = score >= .8 ? 'High confidence' : score >= .6 ? 'Check important details' : 'Human review recommended';
  return <span className="confidence" title={`Model confidence ${percent}%`}><Badge tone={tone}>{label} · {percent}%</Badge></span>;
}

export function CitationList({ citations }: { citations: Citation[] }) {
  const [expanded, setExpanded] = useState(false);
  return <div className="citations">
    <Button variant="ghost" size="sm" aria-expanded={expanded} onClick={() => setExpanded(v => !v)}><CheckCircle2 size={16} /> {citations.length} verified source{citations.length === 1 ? '' : 's'}</Button>
    {expanded && <ol>{citations.map((citation, index) => <li key={citation.id}><span className="citation-number">{index + 1}</span><div><strong>{citation.title}</strong><p>{citation.section ? `${citation.section} · ` : ''}{citation.source}</p><small>Checked {citation.verifiedAt}</small></div>{citation.url && <a href={citation.url} target="_blank" rel="noreferrer" aria-label={`Open ${citation.title} source`}><ExternalLink size={16} /></a>}</li>)}</ol>}
  </div>;
}

export function UrgentHelpCard() {
  return <aside className="urgent-card"><AlertTriangle aria-hidden="true" /><div><h2>Need urgent or confidential help?</h2><p>For immediate danger call 112. Women can call 181, children 1098, and cyber fraud victims 1930. Clear your browser history if someone monitors your device.</p><div className="inline-actions"><a href="tel:112">Emergency 112</a><a href="tel:181">Women 181</a><a href="tel:1930">Cyber fraud 1930</a></div></div></aside>;
}
