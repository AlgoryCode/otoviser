import { useState, type ReactNode } from "react";
import { SealCheck } from "@phosphor-icons/react";
import { verificationLabel, verificationTone } from "./lib/labels";
import type { Verification } from "./lib/types";

export function Badge({ tone, children }: { tone: string; children: ReactNode }) {
  return <span className={`badge badge-${tone}`}>{children}</span>;
}

export function VerificationBadge({ status }: { status: Verification }) {
  return (
    <Badge tone={verificationTone[status]}>
      {status === "VERIFIED" && <SealCheck size={13} weight="fill" />}
      {verificationLabel[status]}
    </Badge>
  );
}

export function PageHeader({ title, subtitle, actions }: { title: string; subtitle?: string; actions?: ReactNode }) {
  return (
    <div className="page-header">
      <div>
        <h1>{title}</h1>
        {subtitle && <p className="muted">{subtitle}</p>}
      </div>
      {actions && <div className="row">{actions}</div>}
    </div>
  );
}

export function Tabs<T extends string>({ value, options, onChange }: {
  value: T;
  options: { value: T; label: string; count?: number }[];
  onChange: (v: T) => void;
}) {
  return (
    <div className="tabs" role="tablist">
      {options.map((o) => (
        <button key={o.value} role="tab" aria-selected={o.value === value}
          className={o.value === value ? "tab active" : "tab"} onClick={() => onChange(o.value)}>
          {o.label}
          {o.count !== undefined && <span className="tab-count">{o.count}</span>}
        </button>
      ))}
    </div>
  );
}

export function State({ loading, error, empty, children }: {
  loading: boolean; error: string | null; empty?: boolean; children: ReactNode;
}) {
  if (error) return <div className="notice notice-error">{error}</div>;
  if (loading && empty) return <div className="muted pad">Yükleniyor…</div>;
  if (empty) return <div className="empty">Kayıt yok.</div>;
  return <>{children}</>;
}

/** Asks for an optional or required note before running an action. */
export function NoteDialog({ title, label, confirm, tone = "primary", required = false, initial = "", onSubmit, onClose }: {
  title: string; label: string; confirm: string; tone?: "primary" | "danger"; required?: boolean; initial?: string;
  onSubmit: (note: string) => Promise<void>; onClose: () => void;
}) {
  const [note, setNote] = useState(initial);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  return (
    <div className="overlay" onClick={onClose}>
      <form className="dialog" onClick={(e) => e.stopPropagation()} onSubmit={async (e) => {
        e.preventDefault();
        setBusy(true);
        try {
          await onSubmit(note.trim());
          onClose();
        } catch (err) {
          setError((err as Error).message);
          setBusy(false);
        }
      }}>
        <h2>{title}</h2>
        <label className="field">
          <span>{label}</span>
          <textarea value={note} maxLength={300} rows={4} autoFocus onChange={(e) => setNote(e.target.value)} />
        </label>
        {error && <div className="notice notice-error">{error}</div>}
        <div className="row end">
          <button type="button" className="btn ghost" onClick={onClose}>Vazgeç</button>
          <button className={`btn ${tone}`} disabled={busy || (required && !note.trim())}>{confirm}</button>
        </div>
      </form>
    </div>
  );
}

export function Stars({ value }: { value: number }) {
  return <span className="stars" aria-label={`${value} yıldız`}>{"★".repeat(value)}<span className="stars-off">{"★".repeat(5 - value)}</span></span>;
}
