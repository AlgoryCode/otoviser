import { useState } from "react";
import { Link } from "react-router-dom";
import { CheckCircle, EyeSlash, Prohibit, XCircle } from "@phosphor-icons/react";
import { api } from "../lib/api";
import { useLoad } from "../lib/hooks";
import type { AdminReport, ReportStatus } from "../lib/types";
import { Badge, NoteDialog, PageHeader, Stars, State, Tabs } from "../components";
import { formatDate, reasonLabel, reportStatusLabel } from "../lib/labels";

type Filter = ReportStatus | "ALL";

export default function Reports() {
  const [filter, setFilter] = useState<Filter>("OPEN");
  const list = useLoad(() => api<AdminReport[]>(filter === "ALL" ? "/admin/reports" : `/admin/reports?status=${filter}`), [filter]);

  return (
    <>
      <PageHeader title="Şikayetler" subtitle="Kullanıcıların bildirdiği işletmeler ve değerlendirmeler" />
      <div className="toolbar">
        <Tabs<Filter> value={filter} onChange={setFilter} options={[
          { value: "OPEN", label: "Açık" },
          { value: "RESOLVED", label: "Çözülen" },
          { value: "DISMISSED", label: "Geçersiz" },
          { value: "ALL", label: "Tümü" },
        ]} />
      </div>
      <State loading={list.loading} error={list.error} empty={!list.data?.length}>
        <div className="cards">
          {list.data?.map((r) => (
            <article key={r.id} className="card report">
              <div className="card-head">
                <div className="row">
                  <Badge tone="red">{reasonLabel[r.reason]}</Badge>
                  <Badge tone="gray">{r.target === "REVIEW" ? "Değerlendirme" : "İşletme"}</Badge>
                  {r.status !== "OPEN" && <Badge tone={r.status === "RESOLVED" ? "green" : "gray"}>{reportStatusLabel[r.status]}</Badge>}
                </div>
                <small className="muted">#{r.id} · {formatDate(r.createdAt)}</small>
              </div>
              <p>
                <Link to={`/businesses/${r.business.id}`} className="strong-link">{r.business.name}</Link>
                <span className="muted"> · {r.business.city}{!r.business.active && " · yayında değil"}</span>
              </p>
              {r.review && (
                <blockquote className={r.review.hidden ? "dimmed" : ""}>
                  <Stars value={r.review.rating} /> <strong>{r.review.customerName}</strong>
                  <div>{r.review.comment ?? "Yorum yok"}</div>
                  {r.review.hidden && <small className="muted">Gizlendi</small>}
                </blockquote>
              )}
              <p className="small">
                <strong>Bildiren:</strong> {r.reporter.fullName} ({r.reporter.email}) — {r.description ?? "açıklama yazmadı"}
              </p>
              {r.adminNote && <p className="small muted">Not: {r.adminNote}</p>}
              {r.status === "OPEN" && <ReportActions report={r} onDone={list.reload} />}
            </article>
          ))}
        </div>
      </State>
    </>
  );
}

type Pending = "resolve" | "dismiss" | "suspend" | null;

/** Buttons for an open report: act on the target (which also resolves it) or close it with a note. */
export function ReportActions({ report, onDone }: { report: AdminReport; onDone: () => Promise<void> | void }) {
  const [pending, setPending] = useState<Pending>(null);
  const [error, setError] = useState<string | null>(null);

  return (
    <div className="actions">
      {report.review && !report.review.hidden && (
        <button className="btn danger-ghost sm" onClick={async () => {
          try {
            await api(`/admin/reviews/${report.review!.id}/hidden`, "PUT", { hidden: true });
            await onDone();
          } catch (e) {
            setError((e as Error).message);
          }
        }}><EyeSlash size={15} /> Değerlendirmeyi gizle</button>
      )}
      {report.target === "BUSINESS" && report.business.active && (
        <button className="btn danger-ghost sm" onClick={() => setPending("suspend")}><Prohibit size={15} /> İşletmeyi kaldır</button>
      )}
      <button className="btn ghost sm" onClick={() => setPending("resolve")}><CheckCircle size={15} /> Çözüldü</button>
      <button className="btn ghost sm" onClick={() => setPending("dismiss")}><XCircle size={15} /> Geçersiz</button>
      {error && <div className="notice notice-error">{error}</div>}
      {pending === "suspend" && (
        <NoteDialog title="İşletmeyi yayından kaldır" label="Neden (işletmeye bildirim olarak gider)" confirm="Yayından kaldır"
          tone="danger" required initial={reasonLabel[report.reason]} onClose={() => setPending(null)}
          onSubmit={async (reason) => {
            await api(`/admin/businesses/${report.business.id}/suspension`, "PUT", { suspended: true, reason });
            await onDone();
          }} />
      )}
      {(pending === "resolve" || pending === "dismiss") && (
        <NoteDialog title={pending === "resolve" ? "Çözüldü olarak kapat" : "Geçersiz say"} label="İç not (isteğe bağlı)"
          confirm="Kapat" onClose={() => setPending(null)}
          onSubmit={async (note) => {
            await api(`/admin/reports/${report.id}`, "PUT", { status: pending === "resolve" ? "RESOLVED" : "DISMISSED", note });
            await onDone();
          }} />
      )}
    </div>
  );
}
