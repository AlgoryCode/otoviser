import { useEffect, useState } from "react";
import { NavLink, Navigate, Route, Routes } from "react-router-dom";
import { Buildings, ChartPieSlice, Flag, Key, Lifebuoy, SignOut, Users } from "@phosphor-icons/react";
import { API_TARGET, ENV_NAME, currentUser, logout, onSessionChange } from "./lib/api";
import Login from "./pages/Login";
import Dashboard from "./pages/Dashboard";
import Businesses from "./pages/Businesses";
import BusinessDetail from "./pages/BusinessDetail";
import Reports from "./pages/Reports";
import Support from "./pages/Support";
import UsersPage from "./pages/Users";
import Account from "./pages/Account";

export default function App() {
  const [user, setUser] = useState(currentUser());
  useEffect(() => onSessionChange(() => setUser(currentUser())), []);

  if (!user) return <Login />;

  const nav = [
    { to: "/", label: "Genel bakış", icon: ChartPieSlice, end: true },
    { to: "/businesses", label: "İşletmeler", icon: Buildings },
    { to: "/reports", label: "Şikayetler", icon: Flag },
    { to: "/support", label: "Destek", icon: Lifebuoy },
    { to: "/users", label: "Kullanıcılar", icon: Users },
  ];

  return (
    <div className="shell">
      <aside className="sidebar">
        <div className="brand">
          <span className="brand-mark">O</span>
          <div>
            <strong>OtoViser</strong>
            <small>Yönetim paneli</small>
          </div>
        </div>
        <nav>
          {nav.map(({ to, label, icon: Icon, end }) => (
            <NavLink key={to} to={to} end={end} className={({ isActive }) => (isActive ? "nav active" : "nav")}>
              <Icon size={19} weight="duotone" />
              <span>{label}</span>
            </NavLink>
          ))}
        </nav>
        <div className="sidebar-foot">
          <div className={`env env-${ENV_NAME}`} title={API_TARGET}>
            <span className="dot" />
            {ENV_NAME.toUpperCase()}
            <small>{API_TARGET.replace(/^https?:\/\//, "")}</small>
          </div>
          <div className="me">
            <strong>{user.fullName}</strong>
            <small>{user.email}</small>
          </div>
          <div className="row">
            <NavLink to="/account" className="btn ghost sm"><Key size={15} /> Şifre</NavLink>
            <button className="btn ghost sm" onClick={() => void logout()}><SignOut size={15} /> Çıkış</button>
          </div>
        </div>
      </aside>
      <main className="content">
        <Routes>
          <Route path="/" element={<Dashboard />} />
          <Route path="/businesses" element={<Businesses />} />
          <Route path="/businesses/:id" element={<BusinessDetail />} />
          <Route path="/reports" element={<Reports />} />
          <Route path="/support" element={<Support />} />
          <Route path="/users" element={<UsersPage />} />
          <Route path="/account" element={<Account />} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </main>
    </div>
  );
}
