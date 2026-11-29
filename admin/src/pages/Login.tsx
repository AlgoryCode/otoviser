import { useState } from "react";
import { API_TARGET, ENV_NAME, login } from "../lib/api";

export default function Login() {
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  return (
    <div className="login">
      <form className="login-card" onSubmit={async (e) => {
        e.preventDefault();
        setBusy(true);
        setError(null);
        try {
          await login(email, password);
        } catch (err) {
          setError((err as Error).message);
          setBusy(false);
        }
      }}>
        <div className="brand">
          <span className="brand-mark">O</span>
          <div>
            <strong>OtoViser</strong>
            <small>Yönetim paneli</small>
          </div>
        </div>
        <label className="field">
          <span>E-posta</span>
          <input type="email" autoComplete="username" value={email} onChange={(e) => setEmail(e.target.value)} required />
        </label>
        <label className="field">
          <span>Şifre</span>
          <input type="password" autoComplete="current-password" value={password} onChange={(e) => setPassword(e.target.value)} required />
        </label>
        {error && <div className="notice notice-error">{error}</div>}
        <button className="btn primary block" disabled={busy}>{busy ? "Giriş yapılıyor…" : "Giriş yap"}</button>
        <div className={`env env-${ENV_NAME} center`}>
          <span className="dot" />
          {ENV_NAME.toUpperCase()} · {API_TARGET.replace(/^https?:\/\//, "")}
        </div>
      </form>
    </div>
  );
}
