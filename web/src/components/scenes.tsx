import type { Icon } from "@phosphor-icons/react";
import {
  BatteryCharging,
  CalendarCheck,
  Car,
  Check,
  Drop,
  Engine,
  Gauge,
  Lightning,
  MapPin,
  ShieldCheck,
  Truck,
} from "@phosphor-icons/react/dist/ssr";
import type { CSSProperties, ReactNode } from "react";
import type { Tone } from "./ui";

/* Light, base and dark shades of each app tone, used to light the tiles. */
const shades: Record<Tone, [string, string, string]> = {
  violet: ["#a78bfa", "#8b5cf6", "#7c3aed"],
  teal: ["#2bbfb2", "#00a699", "#008c81"],
  green: ["#34a98f", "#128c7e", "#0f7568"],
  red: ["#f5606f", "#f03245", "#d4283a"],
  amber: ["#eb9a2e", "#d97706", "#b86405"],
  blue: ["#5b8def", "#2563eb", "#1e50c8"],
  grey: ["#8d8798", "#6e6878", "#5b5664"],
};

/** Raised tile with a filled icon: a soft top-lit gradient, a thin bottom edge and a short neutral shadow. */
export function Tile3D({
  icon: TileIcon,
  tone,
  size,
  className = "",
  style,
}: {
  icon: Icon;
  tone: Tone;
  size: number;
  className?: string;
  style?: CSSProperties;
}) {
  const [c1, c2, c3] = shades[tone];
  return (
    <span
      className={`tile3d ${className}`}
      style={{ width: size, height: size, "--c1": c1, "--c2": c2, "--c3": c3, ...style } as CSSProperties}
    >
      <TileIcon size={size * 0.48} weight="fill" />
    </span>
  );
}

/** Fixed-size stage so pieces can be placed precisely; it scales down to fit narrow cards. */
function Stage({ children }: { children: ReactNode }) {
  return (
    <div className="scene relative mx-auto h-[230px] w-full max-w-[320px]" aria-hidden>
      <div className="absolute left-1/2 top-0 h-[230px] w-[320px] origin-top -translate-x-1/2 max-[400px]:scale-[0.86]">
        {children}
      </div>
    </div>
  );
}

/** White card used inside the scenes, styled like the app's list cards. */
function Panel({ children, className = "", style }: { children: ReactNode; className?: string; style?: CSSProperties }) {
  return (
    <div className={`panel absolute rounded-2xl ${className}`} style={style}>
      {children}
    </div>
  );
}

/* --------------------------------------------------------------- Oto tamir */

export function RepairScene() {
  const jobs: { icon: Icon; tone: Tone; title: string; meta: string; status: string; statusClass: string }[] = [
    { icon: Engine, tone: "violet", title: "Motor arıza tespiti", meta: "34 ABC 123", status: "İşlemde", statusClass: "bg-amber-soft text-amber" },
    { icon: Lightning, tone: "amber", title: "Şarj sistemi kontrolü", meta: "06 KLM 45", status: "Kabul edildi", statusClass: "bg-blue-soft text-blue" },
    { icon: Car, tone: "blue", title: "Ön tampon onarımı", meta: "35 XY 789", status: "Teslime hazır", statusClass: "bg-green-soft text-green" },
  ];
  return (
    <Stage>
      {jobs.map((job, index) => (
        <Panel key={job.title} className="flex w-[290px] items-center gap-3 p-3" style={{ left: 15, top: 14 + index * 70 }}>
          <Tile3D icon={job.icon} tone={job.tone} size={38} />
          <span className="min-w-0 flex-1">
            <span className="block truncate text-[13px] font-semibold text-ink">{job.title}</span>
            <span className="block text-xs text-muted">{job.meta}</span>
          </span>
          <span className={`rounded-lg px-2 py-1 text-[11px] font-semibold ${job.statusClass}`}>{job.status}</span>
        </Panel>
      ))}
    </Stage>
  );
}

/* --------------------------------------------------------------- Muayene */

export function InspectionScene() {
  const checks = ["Fren sistemi", "Far ve sinyaller", "Lastik diş derinliği", "Egzoz emisyonu"];
  return (
    <Stage>
      <Panel className="w-[250px] p-4" style={{ left: 35, top: 10 }}>
        <div className="flex items-center gap-3">
          <Tile3D icon={ShieldCheck} tone="teal" size={40} />
          <span>
            <span className="block text-[13px] font-semibold text-ink">Muayene öncesi kontrol</span>
            <span className="block text-xs text-muted">34 ABC 123</span>
          </span>
        </div>
        <ul className="mt-3.5 space-y-2.5 border-t border-line pt-3.5">
          {checks.map((item, index) => (
            <li key={item} className="flex items-center justify-between text-[13px]">
              <span className="text-ink">{item}</span>
              {index === 2 ? (
                <span className="rounded-md bg-amber-soft px-1.5 py-0.5 text-[11px] font-semibold text-amber">Değişmeli</span>
              ) : (
                <span className="inline-flex h-5 w-5 items-center justify-center rounded-md bg-green-soft text-green">
                  <Check size={12} weight="bold" />
                </span>
              )}
            </li>
          ))}
        </ul>
      </Panel>
    </Stage>
  );
}

/* --------------------------------------------------------- Periyodik bakım */

export function MaintenanceScene() {
  const items = [
    { label: "Motor yağı", done: true },
    { label: "Yağ filtresi", done: true },
    { label: "Hava filtresi", done: false },
  ];
  return (
    <Stage>
      <Panel className="w-[250px] p-4" style={{ left: 35, top: 10 }}>
        <div className="flex items-center gap-3">
          <Tile3D icon={Gauge} tone="blue" size={40} />
          <span className="flex-1">
            <span className="block text-[13px] font-semibold text-ink">15.000 km bakımı</span>
            <span className="block text-xs text-muted">Sıradaki: 30.000 km</span>
          </span>
        </div>
        <div className="mt-3.5 h-1.5 overflow-hidden rounded-full bg-subtle">
          <span className="block h-full w-2/3 rounded-full bg-blue" />
        </div>
        <ul className="mt-3.5 space-y-2.5">
          {items.map((item) => (
            <li key={item.label} className="flex items-center gap-2.5 text-[13px]">
              <span
                className={`inline-flex h-5 w-5 items-center justify-center rounded-md ${
                  item.done ? "bg-blue text-white" : "border border-line bg-white"
                }`}
              >
                {item.done && <Check size={12} weight="bold" />}
              </span>
              <span className={item.done ? "text-ink" : "text-muted"}>{item.label}</span>
            </li>
          ))}
        </ul>
      </Panel>
      <Panel className="flex items-center gap-2.5 px-3 py-2.5" style={{ left: 150, top: 182 }}>
        <Tile3D icon={CalendarCheck} tone="violet" size={28} />
        <span className="text-xs font-semibold text-ink">Cuma · 10:30</span>
      </Panel>
    </Stage>
  );
}

/* ------------------------------------------------------- Seyyar oto yıkama */

export function WashScene() {
  const packages = [
    { name: "Dış yıkama", time: "30 dk", selected: false },
    { name: "İç ve dış temizlik", time: "60 dk", selected: true },
    { name: "Detaylı temizlik", time: "120 dk", selected: false },
  ];
  return (
    <Stage>
      <Panel className="w-[250px] p-4" style={{ left: 35, top: 10 }}>
        <div className="flex items-center gap-3">
          <Tile3D icon={Drop} tone="blue" size={40} />
          <span>
            <span className="block text-[13px] font-semibold text-ink">Adreste yıkama</span>
            <span className="flex items-center gap-1 text-xs text-muted">
              <MapPin size={12} /> Ev adresi
            </span>
          </span>
        </div>
        <ul className="mt-3.5 space-y-2">
          {packages.map((item) => (
            <li
              key={item.name}
              className={`flex items-center justify-between rounded-[10px] border px-3 py-2 text-[13px] ${
                item.selected ? "border-accent bg-violet-soft font-semibold text-accent-text" : "border-line text-ink"
              }`}
            >
              {item.name}
              <span className={item.selected ? "" : "text-muted"}>{item.time}</span>
            </li>
          ))}
        </ul>
      </Panel>
    </Stage>
  );
}

/* ------------------------------------------------------------ Lastik ve akü */

export function TyreScene() {
  return (
    <Stage>
      {/* Tyre seen from the side: tread, sidewall and a spoked rim. */}
      <div
        className="absolute left-[24px] top-[30px] h-[150px] w-[150px] rounded-full"
        style={{
          background: "repeating-conic-gradient(#25212b 0 7deg, #322d39 7deg 14deg)",
          boxShadow: "0 14px 24px -14px rgb(29 26 36 / 0.45)",
        }}
      >
        <div className="absolute inset-[15px] rounded-full bg-[#2b2732]" />
        <div
          className="absolute inset-[33px] rounded-full"
          style={{
            background:
              "radial-gradient(circle, #e9e7ee 0 16%, #8f8a99 17% 21%, transparent 22%), repeating-conic-gradient(#d6d2dd 0 18deg, #f1f0f4 18deg 72deg)",
            boxShadow: "inset 0 0 0 4px #c2bdca",
          }}
        />
      </div>
      <Panel className="w-[150px] p-3.5" style={{ left: 150, top: 92 }}>
        <div className="flex items-center gap-2.5">
          <Tile3D icon={BatteryCharging} tone="amber" size={32} />
          <span className="text-[13px] font-semibold text-ink">Akü testi</span>
        </div>
        <div className="mt-3 flex items-end justify-between">
          <span className="text-xl font-semibold tabular-nums text-ink">12,6 V</span>
          <span className="rounded-md bg-green-soft px-1.5 py-0.5 text-[11px] font-semibold text-green">İyi</span>
        </div>
      </Panel>
    </Stage>
  );
}

/* ----------------------------------------------------- Yol yardım ve çekici */

export function RoadsideScene() {
  return (
    <Stage>
      {/* Simple street map behind the request card. */}
      <div
        className="absolute left-[10px] top-[8px] h-[214px] w-[300px] overflow-hidden rounded-2xl border border-line"
        style={{
          background:
            "linear-gradient(90deg, transparent 46%, #fff 46% 54%, transparent 54%), linear-gradient(0deg, transparent 38%, #fff 38% 46%, transparent 46%), linear-gradient(115deg, transparent 70%, #fff 70% 74%, transparent 74%), #eeecf2",
        }}
      >
        <span className="absolute left-[134px] top-[96px] inline-flex h-8 w-8 items-center justify-center rounded-full bg-red text-white shadow-md">
          <MapPin size={18} weight="fill" />
        </span>
      </div>
      <Panel className="flex w-[260px] items-center gap-3 p-3" style={{ left: 30, top: 150 }}>
        <Tile3D icon={Truck} tone="red" size={38} />
        <span className="flex-1">
          <span className="block text-[13px] font-semibold text-ink">Çekici yolda</span>
          <span className="block text-xs text-muted">Tahmini varış 18 dk</span>
        </span>
      </Panel>
    </Stage>
  );
}
