import { useEffect, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { MagnifyingGlass, Warning } from "@phosphor-icons/react";
import { api } from "../lib/api";
import { useLoad } from "../lib/hooks";
import type { AdminBusiness, Verification } from "../lib/types";
import { Badge, PageHeader, State, Tabs, VerificationBadge } from "../components";
import { formatDate } from "../lib/labels";

type Filter = "ALL" | Verification;

export default function Businesses() {
  const [params, setParams] = useSearchParams();
  const filter = (params.get("v") as Filter) || "ALL";
  const [query, setQuery] = useState(params.get("q") ?? "");
  const [debounced, setDebounced] = useState(query);
  useEffect(() => {
    const t = setTimeout(() => setDebounced(query), 250);
    return () => clearTimeout(t);
  }, [query]);

  const all = useLoad(() => api<AdminBusiness[]>(`/admin/businesses?q=${encodeURIComponent(debounced)}`), [debounced]);
  const count = (v: Verification) => all.data?.filter((b) => b.business.verification === v).length;
  const rows = all.data?.filter((b) => filter === "ALL" || b.business.verification === filter) ?? [];

  return (
    <>
      <PageHeader title="İşletmeler" subtitle="Vergi levhası onayı, yayından kaldırma ve şikayetler" />
      <div className="toolbar">
        <Tabs<Filter> value={filter} onChange={(v) => setParams(v === "ALL" ? {} : { v })} options={[
          { value: "ALL", label: "Tümü", count: all.data?.length },
          { value: "PENDING", label: "Onay bekleyen", count: count("PENDING") },
          { value: "VERIFIED", label: "Onaylı", count: count("VERIFIED") },
          { value: "REJECTED", label: "Reddedilen", count: count("REJECTED") },
          { value: "NONE", label: "Belgesiz", count: count("NONE") },
        ]} />
        <label className="search">
          <MagnifyingGlass size={16} />
          <input placeholder="İşletme, il ya da e-posta ara" value={query} onChange={(e) => setQuery(e.target.value)} />
        </label>
      </div>
      <State loading={all.loading} error={all.error} empty={!rows.length}>
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>İşletme</th>
                <th>Sahibi</th>
                <th>Durum</th>
                <th>Belge</th>
                <th>Şikayet</th>
                <th>Kayıt</th>
              </tr>
            </thead>
            <tbody>
              {rows.map((b) => (
                <tr key={b.business.id}>
                  <td>
                    <Link to={`/businesses/${b.business.id}`} className="strong-link">{b.business.name}</Link>
                    <small className="block muted">{b.business.district}, {b.business.city}</small>
                  </td>
                  <td>
                    {b.owner.fullName}
                    <small className="block muted">{b.owner.email}</small>
                  </td>
                  <td>
                    {b.owner.deleted ? <Badge tone="gray">Hesap silindi</Badge>
                      : b.business.active ? <Badge tone="green">Yayında</Badge> : <Badge tone="red">Kaldırıldı</Badge>}
                  </td>
                  <td><VerificationBadge status={b.business.verification} /></td>
                  <td>{b.openReports > 0 ? <Badge tone="red"><Warning size={13} weight="fill" />{b.openReports}</Badge> : <span className="muted">—</span>}</td>
                  <td className="muted nowrap">{formatDate(b.createdAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </State>
    </>
  );
}
