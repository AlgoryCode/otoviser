import { Link } from "react-router-dom";
import { Buildings, CalendarCheck, Flag, SealCheck, Storefront, UserCircle, HourglassMedium, Lifebuoy } from "@phosphor-icons/react";
import { api } from "../lib/api";
import { useLoad } from "../lib/hooks";
import type { AdminBusiness, AdminReport, Stats } from "../lib/types";
import { PageHeader, State, Badge } from "../components";
import { formatDate, reasonLabel } from "../lib/labels";

export default function Dashboard() {
  const stats = useLoad(() => api<Stats>("/admin/stats"), []);
  const pending = useLoad(() => api<AdminBusiness[]>("/admin/businesses?verification=PENDING"), []);
  const reports = useLoad(() => api<AdminReport[]>("/admin/reports?status=OPEN"), []);
  const s = stats.data;

  const tiles = s ? [
    { label: "Onay bekleyen", value: s.pendingVerifications, icon: HourglassMedium, tone: "amber", to: "/businesses?v=PENDING" },
    { label: "Açık şikayet", value: s.openReports, icon: Flag, tone: "red", to: "/reports" },
    { label: "Açık destek", value: s.openSupportTickets, icon: Lifebuoy, tone: "amber", to: "/support" },
    { label: "Yayındaki işletme", value: s.activeBusinesses, icon: Storefront, tone: "violet", to: "/businesses" },
    { label: "Onaylı işletme", value: s.verifiedBusinesses, icon: SealCheck, tone: "green", to: "/businesses?v=VERIFIED" },
    { label: "Müşteri", value: s.customers, icon: UserCircle, tone: "gray", to: "/users?role=CUSTOMER" },
    { label: "İşletme hesabı", value: s.providers, icon: Buildings, tone: "gray", to: "/users?role=PROVIDER" },
    { label: "Son 30 gün randevu", value: s.bookingsLast30Days, icon: CalendarCheck, tone: "gray" },
  ] : [];

  return (
    <>
      <PageHeader title="Genel bakış" subtitle="Bekleyen işler ve platformun durumu" />
      <State loading={stats.loading} error={stats.error} empty={!s}>
        <div className="tiles">
          {tiles.map((t) => {
            const body = (
              <>
                <span className={`tile-icon tone-${t.tone}`}><t.icon size={22} weight="duotone" /></span>
                <div>
                  <strong>{t.value.toLocaleString("tr-TR")}</strong>
                  <small>{t.label}</small>
                </div>
              </>
            );
            return t.to ? <Link key={t.label} to={t.to} className="tile">{body}</Link> : <div key={t.label} className="tile">{body}</div>;
          })}
        </div>
      </State>

      <div className="grid-2">
        <section className="card">
          <div className="card-head">
            <h2>Onay bekleyen belgeler</h2>
            <Link to="/businesses?v=PENDING" className="link">Tümü</Link>
          </div>
          <State loading={pending.loading} error={pending.error} empty={!pending.data?.length}>
            <ul className="list">
              {pending.data?.slice(0, 6).map((b) => (
                <li key={b.business.id}>
                  <Link to={`/businesses/${b.business.id}`} className="list-row">
                    <div>
                      <strong>{b.business.name}</strong>
                      <small>{b.business.city} · {b.owner.email}</small>
                    </div>
                    <small className="muted">{formatDate(b.documentUploadedAt)}</small>
                  </Link>
                </li>
              ))}
            </ul>
          </State>
        </section>
        <section className="card">
          <div className="card-head">
            <h2>Açık şikayetler</h2>
            <Link to="/reports" className="link">Tümü</Link>
          </div>
          <State loading={reports.loading} error={reports.error} empty={!reports.data?.length}>
            <ul className="list">
              {reports.data?.slice(0, 6).map((r) => (
                <li key={r.id}>
                  <Link to={`/businesses/${r.business.id}`} className="list-row">
                    <div>
                      <strong>{r.business.name}</strong>
                      <small>{r.target === "REVIEW" ? "Değerlendirme" : "İşletme"} · {r.description ?? "Açıklama yok"}</small>
                    </div>
                    <Badge tone="red">{reasonLabel[r.reason]}</Badge>
                  </Link>
                </li>
              ))}
            </ul>
          </State>
        </section>
      </div>
    </>
  );
}
