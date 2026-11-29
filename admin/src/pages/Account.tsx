import { useState } from "react";
import { api } from "../lib/api";
import { PageHeader } from "../components";

export default function Account() {
  const [current, setCurrent] = useState("");
  const [next, setNext] = useState("");
  const [message, setMessage] = useState<{ ok: boolean; text: string } | null>(null);

  return (
    <>
      <PageHeader title="Şifre değiştir" subtitle="Değiştirince diğer cihazlardaki oturumlar kapanır." />
      <form className="card narrow" onSubmit={async (e) => {
        e.preventDefault();
        try {
          // The response carries a fresh session; the current one keeps working until it expires and then renews.
          await api("/auth/password", "PUT", { currentPassword: current, newPassword: next });
          setMessage({ ok: true, text: "Şifre değişti. Bir sonraki girişte yeni şifreyi kullanın." });
          setCurrent("");
          setNext("");
        } catch (err) {
          setMessage({ ok: false, text: (err as Error).message });
        }
      }}>
        <label className="field">
          <span>Mevcut şifre</span>
          <input type="password" autoComplete="current-password" value={current} onChange={(e) => setCurrent(e.target.value)} required />
        </label>
        <label className="field">
          <span>Yeni şifre (en az 8 karakter)</span>
          <input type="password" autoComplete="new-password" minLength={8} value={next} onChange={(e) => setNext(e.target.value)} required />
        </label>
        {message && <div className={`notice ${message.ok ? "notice-ok" : "notice-error"}`}>{message.text}</div>}
        <button className="btn primary">Kaydet</button>
      </form>
    </>
  );
}
