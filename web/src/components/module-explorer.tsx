"use client";

import type { Icon } from "@phosphor-icons/react";
import {
  CalendarPlus,
  Camera,
  CarProfile,
  ClipboardText,
  QrCode,
  ShieldCheck,
  UsersThree,
  Wallet,
  Wrench,
  Gauge,
} from "@phosphor-icons/react/dist/ssr";
import { useState } from "react";
import { Tile3D } from "./scenes";
import { PlateLabel, StatusChip, type Tone } from "./ui";

type Module = { id: string; icon: Icon; tone: Tone; title: string; summary: string; points: string[] };

const modules: Module[] = [
  {
    id: "randevu",
    icon: CalendarPlus,
    tone: "violet",
    title: "Randevu yönetimi",
    summary: "Muayene, bakım ve onarım randevularını saatlik kapasitenize göre planlayın.",
    points: [
      "Çalışma saatleri ve saat başına araç kapasitesi tanımlanır",
      "Personelin açtığı randevu yönetici onayına düşer",
      "Araç geldiğinde randevudan tek adımda iş emri açılır",
    ],
  },
  {
    id: "is-emri",
    icon: ClipboardText,
    tone: "blue",
    title: "İş emirleri",
    summary: "Araç kabulünden teslime kadar her işlemi parça ve işçilik kalemleriyle kaydedin.",
    points: [
      "Kabul edildi → İşlemde → Teslime hazır → Teslim edildi akışı",
      "Parça ve işçilik kalemleri, usta ataması ve kilometre",
      "Ödeme alındığında tutar otomatik olarak gelire yazılır",
    ],
  },
  {
    id: "arac",
    icon: QrCode,
    tone: "teal",
    title: "Araç kaydı ve QR",
    summary: "Her aracın servis geçmişine plaka ya da QR etiketiyle saniyeler içinde ulaşın.",
    points: [
      "Plaka ile araç kaydı ve tüm servis geçmişi",
      "Araca özel QR etiketi; kamerayla okutarak aracı açma",
      "Kayıtlı olmayan araca alınan randevu, plaka ile otomatik eşleşir",
    ],
  },
  {
    id: "hasar",
    icon: CarProfile,
    tone: "amber",
    title: "Hasar ve parça kaydı",
    summary: "Aracın 3D modeli üzerinde değişen, boyalı ve onarılan parçaları işaretleyin.",
    points: [
      "Değişen, boyalı, lokal boyalı, onarım ve bakım işlemleri",
      "Çizik, göçük, taş izi gibi hasar işaretleri",
      "İşaret başına en fazla 6 fotoğraf",
    ],
  },
  {
    id: "finans",
    icon: Wallet,
    tone: "green",
    title: "Gelir ve gider",
    summary: "Servis gelirlerini ve giderlerinizi aylık olarak izleyin.",
    points: ["Yıllık gelir-gider özeti ve aylık grafik", "Kategori bazında dağılım", "Ay bazında hareket listesi"],
  },
  {
    id: "ekip",
    icon: UsersThree,
    tone: "red",
    title: "Personel ve izin",
    summary: "Ekibinizi, yetkilerini ve izin planını tek yerden yönetin.",
    points: ["Personel hesapları yönetici tarafından açılır", "Aylık ekip izin takvimi ve yıllık bakiye", "İzin talepleri yönetici onayına düşer"],
  },
];

/** Module tabs with a sample app screen for each; on phones the tabs become a horizontal strip. */
export function ModuleExplorer() {
  const [activeId, setActiveId] = useState(modules[0].id);
  const active = modules.find((module) => module.id === activeId) ?? modules[0];

  return (
    <div className="mt-12 grid gap-6 lg:grid-cols-[300px_1fr]">
      <div role="tablist" aria-label="Modüller" className="-mx-4 flex gap-2 overflow-x-auto px-4 pb-1 lg:mx-0 lg:flex-col lg:overflow-visible lg:px-0">
        {modules.map((module) => {
          const selected = module.id === activeId;
          return (
            <button
              key={module.id}
              type="button"
              role="tab"
              aria-selected={selected}
              aria-controls="module-panel"
              onClick={() => setActiveId(module.id)}
              className={`flex shrink-0 items-center gap-3 rounded-2xl border px-3 py-3 text-left transition-all duration-300 lg:w-full ${
                selected
                  ? "border-accent bg-white"
                  : "border-transparent bg-transparent hover:border-line hover:bg-white"
              }`}
            >
              <span className={`transition-transform duration-300 ${selected ? "scale-100" : "scale-90 opacity-70"}`}>
                <Tile3D icon={module.icon} tone={module.tone} size={40} />
              </span>
              <span className={`whitespace-nowrap text-[15px] font-semibold ${selected ? "text-ink" : "text-muted"}`}>{module.title}</span>
            </button>
          );
        })}
      </div>

      <div
        id="module-panel"
        role="tabpanel"
        key={active.id}
        className="anim-slide-in grid items-center gap-8 overflow-hidden rounded-3xl border border-line bg-white p-6 sm:p-10 xl:grid-cols-[1fr_380px]"
      >
        <div>
          <h3 className="text-2xl font-semibold tracking-tight">{active.title}</h3>
          <p className="mt-3 text-[15px] leading-relaxed text-muted">{active.summary}</p>
          <ul className="mt-6 space-y-3">
            {active.points.map((point, index) => (
              <li key={point} className="anim-slide-in flex gap-3 text-[15px]" style={{ animationDelay: `${120 + index * 90}ms` }}>
                <span className="mt-2 h-1.5 w-1.5 shrink-0 rounded-full bg-accent" />
                {point}
              </li>
            ))}
          </ul>
        </div>

        <div className="relative rounded-[28px] bg-subtle p-4">
          <p className="mb-3 text-[11px] font-semibold uppercase tracking-[0.08em] text-muted">Örnek ekran</p>
          <div className="rounded-[20px] border border-line bg-white p-4">
            {active.id === "randevu" && <AppointmentsMock />}
            {active.id === "is-emri" && <WorkOrderMock />}
            {active.id === "arac" && <VehicleMock />}
            {active.id === "hasar" && <DamageMock />}
            {active.id === "finans" && <FinanceMock />}
            {active.id === "ekip" && <TeamMock />}
          </div>
        </div>
      </div>
    </div>
  );
}

/* Sample screens, drawn after the mobile app's own cards. */

function MockTitle({ children }: { children: string }) {
  return <p className="mb-3 text-sm font-semibold">{children}</p>;
}

function Row({ children, delay = 0 }: { children: React.ReactNode; delay?: number }) {
  return (
    <div className="anim-slide-in flex items-center gap-3 border-t border-line py-3 first:border-t-0 first:pt-0 last:pb-0" style={{ animationDelay: `${delay}ms` }}>
      {children}
    </div>
  );
}

function AppointmentsMock() {
  const rows: { time: string; plate: string; type: string; icon: Icon; tone: Tone; status: string; statusTone: Tone }[] = [
    { time: "09:00", plate: "34 ABC 123", type: "Araç muayenesi", icon: ShieldCheck, tone: "violet", status: "Onaylandı", statusTone: "violet" },
    { time: "10:30", plate: "06 KLM 45", type: "Periyodik bakım", icon: Gauge, tone: "blue", status: "Onay bekliyor", statusTone: "amber" },
    { time: "14:00", plate: "35 XY 789", type: "Onarım", icon: Wrench, tone: "amber", status: "Tamamlandı", statusTone: "green" },
  ];
  return (
    <>
      <MockTitle>Bugünkü randevular</MockTitle>
      {rows.map((row, index) => (
        <Row key={row.time} delay={index * 90}>
          <span className="w-11 text-sm font-semibold">{row.time}</span>
          <Tile3D icon={row.icon} tone={row.tone} size={32} />
          <span className="min-w-0 flex-1">
            <span className="block truncate text-[13px] font-semibold">{row.plate}</span>
            <span className="block truncate text-xs text-muted">{row.type}</span>
          </span>
          <StatusChip tone={row.statusTone}>{row.status}</StatusChip>
        </Row>
      ))}
    </>
  );
}

function WorkOrderMock() {
  const stages: { label: string; tone: Tone }[] = [
    { label: "Kabul edildi", tone: "blue" },
    { label: "İşlemde", tone: "amber" },
    { label: "Teslime hazır", tone: "green" },
  ];
  return (
    <>
      <div className="mb-3 flex items-center justify-between">
        <p className="text-sm font-semibold">İş emri #128</p>
        <StatusChip tone="amber">İşlemde</StatusChip>
      </div>
      <PlateLabel plate="34 ABC 123" />
      <div className="mt-4 flex gap-1">
        {stages.map((stage, index) => (
          <span key={stage.label} className={`h-1.5 flex-1 rounded-full ${index <= 1 ? "bg-accent" : "bg-line"}`} />
        ))}
      </div>
      <div className="mt-4 space-y-2 text-[13px]">
        {[
          ["Parça", "Fren balatası"],
          ["İşçilik", "Fren bakımı"],
          ["Parça", "Fren hidroliği"],
        ].map(([kind, name], index) => (
          <div key={name} className="anim-slide-in flex items-center justify-between rounded-xl bg-subtle px-3 py-2" style={{ animationDelay: `${index * 80}ms` }}>
            <span className="text-muted">{kind}</span>
            <span className="font-medium">{name}</span>
          </div>
        ))}
      </div>
    </>
  );
}

function VehicleMock() {
  // Deterministic pattern standing in for a QR code.
  const cells = Array.from({ length: 81 }, (_, index) => ((index * 37) % 7 < 3 || index % 10 === 0 ? 1 : 0));
  return (
    <>
      <div className="flex items-start justify-between gap-3">
        <div>
          <PlateLabel plate="34 ABC 123" />
          <p className="mt-2 text-xs text-muted">Sedan · 2019 · 84.200 km</p>
        </div>
        <div className="grid h-16 w-16 grid-cols-9 gap-px rounded-lg border border-line p-1.5">
          {cells.map((on, index) => (
            <span key={index} className={on ? "bg-ink" : "bg-white"} />
          ))}
        </div>
      </div>
      <p className="mb-1 mt-5 text-[11px] font-semibold uppercase tracking-[0.08em] text-muted">Servis geçmişi</p>
      {[
        { date: "12 Eki", text: "Periyodik bakım", dot: "bg-green" },
        { date: "03 Haz", text: "Ön tampon onarımı", dot: "bg-blue" },
        { date: "18 Şub", text: "Muayene öncesi kontrol", dot: "bg-teal" },
      ].map((item, index) => (
        <Row key={item.date} delay={index * 80}>
          <span className={`h-2 w-2 rounded-full ${item.dot}`} />
          <span className="flex-1 text-[13px]">{item.text}</span>
          <span className="text-xs text-muted">{item.date}</span>
        </Row>
      ))}
    </>
  );
}

function DamageMock() {
  const legend: { label: string; className: string }[] = [
    { label: "Değişen", className: "bg-red" },
    { label: "Boyalı", className: "bg-amber" },
    { label: "Onarım", className: "bg-blue" },
  ];
  return (
    <>
      <MockTitle>Araç durumu</MockTitle>
      {/* Top view of a car built from rounded blocks; coloured parts carry a record. */}
      <div className="relative mx-auto h-[190px] w-[110px]">
        <div className="absolute inset-0 rounded-[40px] border-2 border-line bg-subtle" />
        <div className="absolute inset-x-3 top-3 h-12 rounded-t-[30px] rounded-b-lg bg-amber/80" />
        <div className="absolute inset-x-4 top-[62px] h-8 rounded-md bg-ink/15" />
        <div className="absolute inset-x-4 top-[98px] h-12 rounded-md bg-white" />
        <div className="absolute inset-x-4 bottom-[30px] h-5 rounded-md bg-ink/15" />
        <div className="absolute inset-x-3 bottom-3 h-4 rounded-b-[28px] rounded-t-md bg-red/80" />
        <div className="absolute -left-1.5 top-[96px] h-14 w-2.5 rounded-full bg-blue/80" />
        {[
          { top: 26, left: 50, tone: "bg-amber" },
          { top: 120, left: -4, tone: "bg-blue" },
          { top: 172, left: 50, tone: "bg-red" },
        ].map((dot, index) => (
          <span key={index} className="absolute h-3 w-3" style={{ top: dot.top, left: dot.left }}>
            <span className={`absolute inset-0 rounded-full border-2 border-white ${dot.tone}`} />
          </span>
        ))}
        <span className="absolute -right-10 top-2">
          <Tile3D icon={Camera} tone="violet" size={32} />
        </span>
      </div>
      <div className="mt-4 flex justify-center gap-3">
        {legend.map((item) => (
          <span key={item.label} className="flex items-center gap-1.5 text-xs text-muted">
            <span className={`h-2 w-2 rounded-full ${item.className}`} />
            {item.label}
          </span>
        ))}
      </div>
    </>
  );
}

function FinanceMock() {
  const months: { label: string; income: number; expense: number }[] = [
    { label: "May", income: 55, expense: 30 },
    { label: "Haz", income: 70, expense: 35 },
    { label: "Tem", income: 62, expense: 40 },
    { label: "Ağu", income: 80, expense: 38 },
    { label: "Eyl", income: 74, expense: 42 },
    { label: "Eki", income: 92, expense: 45 },
  ];
  return (
    <>
      <MockTitle>Aylık gelir ve gider</MockTitle>
      <div className="flex h-36 items-end justify-between gap-2 border-b border-line pb-1">
        {months.map((month, index) => (
          <div key={month.label} className="flex flex-1 items-end justify-center gap-0.5">
            <span
              className="anim-slide-in w-2.5 rounded-t bg-accent"
              style={{ height: `${month.income}%`, animationDelay: `${index * 60}ms` }}
            />
            <span
              className="anim-slide-in w-2.5 rounded-t bg-violet/30"
              style={{ height: `${month.expense}%`, animationDelay: `${index * 60 + 30}ms` }}
            />
          </div>
        ))}
      </div>
      <div className="mt-1.5 flex justify-between text-[10px] text-muted">
        {months.map((month) => (
          <span key={month.label} className="flex-1 text-center">
            {month.label}
          </span>
        ))}
      </div>
      <div className="mt-4 flex gap-4 text-xs text-muted">
        <span className="flex items-center gap-1.5">
          <span className="h-2 w-2 rounded-sm bg-accent" /> Gelir
        </span>
        <span className="flex items-center gap-1.5">
          <span className="h-2 w-2 rounded-sm bg-violet/30" /> Gider
        </span>
      </div>
    </>
  );
}

function TeamMock() {
  const people: { initials: string; role: string; status?: { label: string; tone: Tone } }[] = [
    { initials: "AY", role: "Yönetici" },
    { initials: "MK", role: "Usta", status: { label: "İzinde", tone: "amber" } },
    { initials: "SD", role: "Usta" },
    { initials: "EB", role: "Kalfa", status: { label: "İzin talebi", tone: "violet" } },
  ];
  return (
    <>
      <MockTitle>Ekip</MockTitle>
      {people.map((person, index) => (
        <Row key={person.initials} delay={index * 80}>
          <span className="inline-flex h-9 w-9 items-center justify-center rounded-xl bg-violet-soft text-xs font-semibold text-accent-text">
            {person.initials}
          </span>
          <span className="flex-1 text-[13px] font-medium">{person.role}</span>
          {person.status && <StatusChip tone={person.status.tone}>{person.status.label}</StatusChip>}
        </Row>
      ))}
    </>
  );
}
