import { useState } from "react";
import { Link, useParams } from "react-router-dom";
import { ArrowLeft, CheckCircle, Eye, EyeSlash, FilePdf, Prohibit, ArrowCounterClockwise, XCircle } from "@phosphor-icons/react";
import { api } from "../lib/api";
import { useFile, useLoad } from "../lib/hooks";
import type { AdminBusiness, AdminReport, AdminReview } from "../lib/types";
import { Badge, NoteDialog, PageHeader, State, Stars, VerificationBadge } from "../components";
import { categoryLabel, formatDate, reasonLabel, reportStatusLabel } from "../lib/labels";
import { ReportActions } from "./Reports";

type Dialog = "reject" | "suspend" | null;

export default function BusinessDetail() {
  const id = Number(useParams().id);
  const detail = useLoad(() => api<AdminBusiness>(`/admin/businesses/${id}`), [id]);
  const reviews = useLoad(() => api<AdminReview[]>(`/admin/businesses/${id}/reviews`), [id]);
  const reports = useLoad(() => api<AdminReport[]>(`/admin/businesses/${id}/reports`), [id]);
  const [dialog, setDialog] = useState<Dialog>(null);
  const [error, setError] = useState<string | null>(null);

  const d = detail.data;
  const b = d?.business;

  const reloadAll = async () => {
    await Promise.all([detail.reload(), reviews.reload(), reports.reload()]);
  };

  const run = async (action: () => Promise<unknown>) => {
    setError(null);
    try {
      await action();
      await reloadAll();
    } catch (e) {
      setError((e as Error).message);
    }
  };

  return (
    <>
      <Link to="/businesses" className="back"><ArrowLeft size={16} /> İşletmeler</Link>
      <State loading={detail.loading} error={detail.error} empty={!d}>
        {d && b && (
          <>
            <PageHeader
              title={b.name}
              subtitle={`${b.district}, ${b.city} · #${b.id}`}
              actions={d.owner.deleted ? <Badge tone="gray">Sahibi hesabını sildi</Badge> : b.active ? (
                <button className="btn danger-ghost" onClick={() => setDialog("suspend")}><Prohibit size={16} /> Yayından kaldır</button>
              ) : (
                <button className="btn ghost" onClick={() => void run(() => api(`/admin/businesses/${id}/suspension`, "PUT", { suspended: false }))}>
                  <ArrowCounterClockwise size={16} /> Yeniden yayına al
                </button>
              )}
            />
            {error && <div className="notice notice-error">{error}</div>}
            {!b.active && b.suspendedReason && (
              <div className="notice notice-warn">Yayından kaldırıldı: {b.suspendedReason}</div>
            )}

            <div className="grid-2">
              <section className="card">
                <div className="card-head">
                  <h2>Onay başvurusu</h2>
                  <VerificationBadge status={b.verification} />
                </div>
                {d.documentContentType || b.taxNumber ? (
                  <>
                    {b.taxNumber && (
                      <dl className="facts">
                        <dt>{b.taxNumber.length === 11 ? "TC kimlik no" : "Vergi kimlik no"}</dt><dd>{b.taxNumber}</dd>
                        <dt>Vergi dairesi</dt><dd>{b.taxOffice}</dd>
                      </dl>
                    )}
                    {d.documentContentType ? (
                      <>
                        <DocumentPreview id={id} version={d.documentUploadedAt} />
                        <p className="muted small">Levha yüklendi: {formatDate(d.documentUploadedAt)}</p>
                      </>
                    ) : (
                      <p className="muted small">Vergi levhası yüklenmedi; numara GİB vergi levhası sorgusundan kontrol edilebilir.</p>
                    )}
                    {d.verifiedAt && <p className="muted small">Onaylandı: {formatDate(d.verifiedAt)}</p>}
                    {b.verification === "REJECTED" && b.verificationNote && (
                      <div className="notice notice-warn">Ret nedeni: {b.verificationNote}</div>
                    )}
                    <div className="row">
                      {b.verification !== "VERIFIED" && (
                        <button className="btn success" onClick={() => void run(() =>
                          api(`/admin/businesses/${id}/verification`, "PUT", { decision: "APPROVE" }))}>
                          <CheckCircle size={16} /> Onayla
                        </button>
                      )}
                      {b.verification !== "REJECTED" && (
                        <button className="btn danger-ghost" onClick={() => setDialog("reject")}>
                          <XCircle size={16} /> {b.verification === "VERIFIED" ? "Onayı kaldır" : "Reddet"}
                        </button>
                      )}
                    </div>
                  </>
                ) : (
                  <div className="empty">İşletme henüz başvurmadı (vergi numarası ya da levha yok).</div>
                )}
              </section>

              <section className="card">
                <div className="card-head"><h2>Bilgiler</h2></div>
                {b.photoVersion && <CoverPhoto id={id} version={b.photoVersion} />}
                <dl className="facts">
                  <dt>Sahibi</dt><dd>{d.owner.fullName}<small className="block muted">{d.owner.email}</small></dd>
                  <dt>Telefon</dt><dd>{b.phone}</dd>
                  <dt>Adres</dt><dd>{b.address}</dd>
                  <dt>Hizmetler</dt><dd>{b.categories.map((c) => categoryLabel[c] ?? c).join(", ")}</dd>
                  <dt>Puan</dt><dd>{b.ratingAverage ? `${b.ratingAverage} (${b.ratingCount})` : "Henüz yok"}</dd>
                  <dt>Kayıt</dt><dd>{formatDate(d.createdAt)}</dd>
                  {b.description && <><dt>Açıklama</dt><dd>{b.description}</dd></>}
                </dl>
              </section>
            </div>

            <section className="card">
              <div className="card-head"><h2>Şikayetler</h2></div>
              <State loading={reports.loading} error={reports.error} empty={!reports.data?.length}>
                <ul className="list">
                  {reports.data?.map((r) => (
                    <li key={r.id} className="list-row static">
                      <div>
                        <strong>{reasonLabel[r.reason]} · {r.target === "REVIEW" ? "Değerlendirme" : "İşletme"}</strong>
                        <small>{r.description ?? "Açıklama yok"} — {r.reporter.fullName}, {formatDate(r.createdAt)}</small>
                        {r.review && <small className="quote">“{r.review.comment ?? "Yorum yok"}” <Stars value={r.review.rating} /></small>}
                      </div>
                      {r.status === "OPEN" ? <ReportActions report={r} onDone={reloadAll} /> : (
                        <Badge tone={r.status === "RESOLVED" ? "green" : "gray"}>{reportStatusLabel[r.status]}</Badge>
                      )}
                    </li>
                  ))}
                </ul>
              </State>
            </section>

            <section className="card">
              <div className="card-head"><h2>Değerlendirmeler</h2></div>
              <State loading={reviews.loading} error={reviews.error} empty={!reviews.data?.length}>
                <ul className="list">
                  {reviews.data?.map((r) => (
                    <li key={r.id} className={r.hidden ? "list-row static dimmed" : "list-row static"}>
                      <div>
                        <strong><Stars value={r.rating} /> {r.customerName}</strong>
                        <small>{r.comment ?? "Yorum yok"} · {formatDate(r.createdAt)}</small>
                      </div>
                      <button className="btn ghost sm" onClick={() => void run(() =>
                        api(`/admin/reviews/${r.id}/hidden`, "PUT", { hidden: !r.hidden }))}>
                        {r.hidden ? <><Eye size={15} /> Göster</> : <><EyeSlash size={15} /> Gizle</>}
                      </button>
                    </li>
                  ))}
                </ul>
              </State>
            </section>

            {dialog === "reject" && (
              <NoteDialog title="Belgeyi reddet" label="Ret nedeni (işletmeye bildirim olarak gider)" confirm="Reddet"
                tone="danger" required onClose={() => setDialog(null)}
                onSubmit={async (note) => {
                  await api(`/admin/businesses/${id}/verification`, "PUT", { decision: "REJECT", note });
                  await reloadAll();
                }} />
            )}
            {dialog === "suspend" && (
              <NoteDialog title="Yayından kaldır" label="Neden (işletmeye bildirim olarak gider)" confirm="Yayından kaldır"
                tone="danger" required onClose={() => setDialog(null)}
                onSubmit={async (reason) => {
                  await api(`/admin/businesses/${id}/suspension`, "PUT", { suspended: true, reason });
                  await reloadAll();
                }} />
            )}
          </>
        )}
      </State>
    </>
  );
}

function DocumentPreview({ id, version }: { id: number; version: string | null }) {
  const { file, error } = useFile(`/admin/businesses/${id}/document?v=${version ?? ""}`);
  if (error) return <div className="notice notice-error">{error}</div>;
  if (!file) return <div className="doc-frame muted">Yükleniyor…</div>;
  return (
    <div className="doc">
      {file.type === "application/pdf"
        ? <iframe src={file.url} title="Vergi levhası" className="doc-frame" />
        : <img src={file.url} alt="Vergi levhası" className="doc-frame" />}
      <a href={file.url} target="_blank" rel="noreferrer" className="link small">
        <FilePdf size={14} /> Yeni sekmede aç
      </a>
    </div>
  );
}

function CoverPhoto({ id, version }: { id: number; version: string }) {
  const { file } = useFile(`/admin/businesses/${id}/photo?v=${version}`);
  return file ? <img src={file.url} alt="Kapak fotoğrafı" className="cover" /> : <div className="cover" />;
}
