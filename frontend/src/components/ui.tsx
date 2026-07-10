import { X } from 'lucide-react';
import { useEffect, useId, type ButtonHTMLAttributes, type ReactNode } from 'react';
import clsx from 'clsx';
import type { StatusTone } from '../types';

export function Button({ className, variant = 'primary', size = 'md', ...props }: ButtonHTMLAttributes<HTMLButtonElement> & { variant?: 'primary' | 'secondary' | 'ghost' | 'danger'; size?: 'sm' | 'md' | 'lg' | 'icon' }) {
  return <button className={clsx('button', `button--${variant}`, `button--${size}`, className)} {...props} />;
}

export function Card({ children, className, as: Tag = 'section' }: { children: ReactNode; className?: string; as?: 'section' | 'article' | 'div' }) {
  return <Tag className={clsx('card', className)}>{children}</Tag>;
}

export function Badge({ children, tone = 'neutral' }: { children: ReactNode; tone?: StatusTone }) {
  return <span className={clsx('badge', `badge--${tone}`)}>{children}</span>;
}

export function PageHeader({ eyebrow, title, description, actions }: { eyebrow?: string; title: string; description?: string; actions?: ReactNode }) {
  return <header className="page-header">
    <div>{eyebrow && <p className="eyebrow">{eyebrow}</p>}<h1>{title}</h1>{description && <p className="page-header__description">{description}</p>}</div>
    {actions && <div className="page-header__actions">{actions}</div>}
  </header>;
}

export function StatCard({ label, value, detail, icon, trend }: { label: string; value: string; detail?: string; icon?: ReactNode; trend?: string }) {
  return <Card className="stat-card"><div className="stat-card__icon" aria-hidden="true">{icon}</div><div><p className="stat-card__label">{label}</p><p className="stat-card__value">{value}</p>{detail && <p className="stat-card__detail">{detail} {trend && <span className="trend">{trend}</span>}</p>}</div></Card>;
}

export function Progress({ value, label }: { value: number; label: string }) {
  return <div className="progress-wrap"><div className="progress-label"><span>{label}</span><span>{value}%</span></div><div className="progress" role="progressbar" aria-label={label} aria-valuemin={0} aria-valuemax={100} aria-valuenow={value}><span style={{ width: `${value}%` }} /></div></div>;
}

export function EmptyState({ icon, title, description, action }: { icon?: ReactNode; title: string; description: string; action?: ReactNode }) {
  return <div className="empty-state"><div className="empty-state__icon" aria-hidden="true">{icon}</div><h2>{title}</h2><p>{description}</p>{action}</div>;
}

export function Skeleton({ lines = 3 }: { lines?: number }) {
  return <div className="skeleton" aria-label="Loading" aria-busy="true">{Array.from({ length: lines }, (_, i) => <span key={i} style={{ width: i === lines - 1 ? '62%' : '100%' }} />)}</div>;
}

export function Modal({ open, title, description, children, onClose }: { open: boolean; title: string; description?: string; children: ReactNode; onClose: () => void }) {
  const titleId = useId();
  useEffect(() => {
    if (!open) return;
    const onKey = (event: KeyboardEvent) => { if (event.key === 'Escape') onClose(); };
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, [open, onClose]);
  if (!open) return null;
  return <div className="modal-backdrop" role="presentation" onMouseDown={(e) => { if (e.currentTarget === e.target) onClose(); }}>
    <section className="modal" role="dialog" aria-modal="true" aria-labelledby={titleId}>
      <div className="modal__header"><div><h2 id={titleId}>{title}</h2>{description && <p>{description}</p>}</div><Button variant="ghost" size="icon" onClick={onClose} aria-label="Close dialog"><X size={20} /></Button></div>
      {children}
    </section>
  </div>;
}

export function SegmentedControl({ label, options, value, onChange }: { label: string; options: Array<{ value: string; label: string }>; value: string; onChange: (value: string) => void }) {
  return <fieldset className="segmented"><legend className="sr-only">{label}</legend>{options.map(option => <button key={option.value} type="button" className={value === option.value ? 'active' : ''} aria-pressed={value === option.value} onClick={() => onChange(option.value)}>{option.label}</button>)}</fieldset>;
}
