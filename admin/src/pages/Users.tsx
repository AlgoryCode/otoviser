import { useEffect, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { LockSimple, LockSimpleOpen, MagnifyingGlass } from "@phosphor-icons/react";
import { api } from "../lib/api";
import { useLoad } from "../lib/hooks";
import type { AdminUser } from "../lib/types";
import { Badge, PageHeader, State, Tabs } from "../components";
import { formatDate } from "../lib/labels";

type Filter = "ALL" | "CUSTOMER" | "PROVIDER";

export default function Users() {
  const [params, setParams] = useSearchParams();
  const role = (params.get("role") as Filter) || "ALL";
  const [query, setQuery] = useState("");
  const [debounced, setDebounced] = useState("");
  const [error, setError] = useState<string | null>(null);
  useEffect(() => {
    const t = setTimeout(() => setDebounced(query), 250);
    return () => clearTimeout(t);
  }, [query]);

  const list = useLoad(() => {
    const p = new URLSearchParams();
    if (role !== "ALL") p.set("role", role);
    if (debounced) p.set("q", debounced);
    return api<AdminUser[]>(`/admin/users?${p}`);
  }, [role, debounced]);

  const toggle = async (u: AdminUser) => {
    const blocking = u.person.active;
    if (blocking && !confirm(`${u.person.fullName} engellensin mi? Tüm cihazlarda oturumu kapanır ve giriş yapamaz.`)) return;
    try {
      const updated = await api<AdminUser>(`/admin/users/${u.person.id}/active`, "PUT", { active: !blocking });
      list.setData((rows) => rows?.map((r) => (r.person.id === updated.person.id ? updated : r)) ?? null);
      setError(null);
    } catch (e) {
      setError((e as Error).message);
    }
  };

  return (
    <>
      <PageHeader title="Kullanıcılar" subtitle="Müşteri ve işletme hesapları (en yeni 200)" />
      <div className="toolbar">
        <Tabs<Filter> value={role} onChange={(v) => setParams(v === "ALL" ? {} : { role: v })} options={[
          { value: "ALL", label: "Tümü" },
          { value: "CUSTOMER", label: "Müşteriler" },
          { value: "PROVIDER", label: "İşletmeler" },
        ]} />
        <label className="search">
          <MagnifyingGlass size={16} />
          <input placeholder="Ad, e-posta ya da telefon ara" value={query} onChange={(e) => setQuery(e.target.value)} />
        </label>
      </div>
      {error && <div className="notice notice-error">{error}</div>}
      <State loading={list.loading} error={list.error} empty={!list.data?.length}>
        <div className="table-wrap">
          <table>
            <thead>
              <tr><th>Ad</th><th>Rol</th><th>Telefon</th><th>İşletme</th><th>Durum</th><th>Kayıt</th><th /></tr>
            </thead>
            <tbody>
              {list.data?.map((u) => (
                <tr key={u.person.id} className={u.person.deleted ? "dimmed" : ""}>
                  <td>{u.person.fullName}<small className="block muted">{u.person.deleted ? "—" : u.person.email}</small></td>
                  <td>{u.person.role === "CUSTOMER" ? "Müşteri" : "İşletme"}</td>
                  <td className="nowrap">{u.person.phone ?? "—"}</td>
                  <td>{u.business ? <Link to={`/businesses/${u.business.id}`} className="strong-link">{u.business.name}</Link> : <span className="muted">—</span>}</td>
                  <td>{u.person.deleted ? <Badge tone="gray">Silindi</Badge>
                    : u.person.active ? <Badge tone="green">Aktif</Badge> : <Badge tone="red">Engelli</Badge>}</td>
                  <td className="muted nowrap">{formatDate(u.createdAt)}</td>
                  <td className="right">
                    {!u.person.deleted && (
                      <button className={u.person.active ? "btn danger-ghost sm" : "btn ghost sm"} onClick={() => void toggle(u)}>
                        {u.person.active ? <><LockSimple size={15} /> Engelle</> : <><LockSimpleOpen size={15} /> Engeli kaldır</>}
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </State>
    </>
  );
}
