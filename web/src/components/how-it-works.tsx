"use client";

import type { Icon } from "@phosphor-icons/react";
import {
  CalendarPlus,
  Check,
  CheckCircle,
  Clock,
  Drop,
  Gauge,
  ListChecks,
  MagnifyingGlass,
  ShieldCheck,
  Storefront,
  Tire,
  Truck,
  Wrench,
  Car,
} from "@phosphor-icons/react/dist/ssr";
import { useEffect, useRef, useState } from "react";
import { Tile3D } from "./scenes";
import { StatusChip, type Tone } from "./ui";

const STEP_MS = 5000;

const steps: { icon: Icon; title: string; text: string }[] = [
  { icon: MagnifyingGlass, title: "Hizmeti seçin", text: "İhtiyacınız olan hizmeti ve konumunuzu belirleyin." },
  { icon: ListChecks, title: "İşletmeyi karşılaştırın", text: "Bölgenizdeki servisleri hizmet kapsamı ve uygunluğa göre inceleyin." },
  { icon: CalendarPlus, title: "Randevu oluşturun", text: "Uygun saati seçin; işletme onayladığında bilgilendirilirsiniz." },
  { icon: CheckCircle, title: "Süreci takip edin", text: "Aracınızın işlem durumunu uygulama üzerinden izleyin." },
];

/**
 * Step list on the left, a phone-sized preview on the right. While the section is on screen the steps advance
 * on their own and a bar shows the time left; picking a step shows it and restarts the timer from there.
 * Off screen the timer stops, so a visitor who scrolls down always sees a full run from the current step.
 */
export function HowItWorks() {
  const [active, setActive] = useState(0);
  // Bumped whenever the timer should start over without the step changing (click on the open step, re-entry).
  const [cycle, setCycle] = useState(0);
  const [inView, setInView] = useState(false);
  const rootRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const root = rootRef.current;
    if (!root) return;
    const observer = new IntersectionObserver(
      ([entry]) => {
        setInView(entry.isIntersecting);
        if (entry.isIntersecting) setCycle((value) => value + 1);
      },
      { threshold: 0.3 },
    );
    observer.observe(root);
    return () => observer.disconnect();
  }, []);

  useEffect(() => {
    if (!inView) return;
    const timer = setTimeout(() => setActive((current) => (current + 1) % steps.length), STEP_MS);
    return () => clearTimeout(timer);
  }, [active, cycle, inView]);

  function select(index: number) {
    setActive(index);
    setCycle((value) => value + 1);
  }

  return (
    <div ref={rootRef} className="mt-14 grid gap-8 lg:grid-cols-[1fr_1.5fr] lg:gap-6">
      <ol className="flex flex-col">
        {steps.map((step, index) => {
          const isActive = index === active;
          return (
            <li key={step.title} className="relative border-t border-line">
              {/* Time left on the open step; restarted with the timer through its key. */}
              {isActive && (
                <span
                  key={`bar-${active}-${cycle}`}
                  className={`absolute -top-px left-0 h-0.5 w-full bg-accent ${inView ? "anim-progress" : "origin-left scale-x-0"}`}
                  style={{ "--duration": `${STEP_MS}ms` } as React.CSSProperties}
                />
              )}
              <button
                type="button"
                onClick={() => select(index)}
                aria-expanded={isActive}
                className="group flex w-full items-start gap-4 py-6 text-left focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-accent"
              >
                <span
                  className={`inline-flex h-11 w-11 shrink-0 items-center justify-center rounded-[14px] transition-colors duration-300 ${
                    isActive ? "bg-accent text-white" : "bg-subtle text-muted group-hover:text-ink"
                  }`}
                >
                  <step.icon size={22} />
                </span>
                <span className="flex-1">
                  <span className="flex items-center justify-between gap-3">
                    <span className={`text-lg font-semibold transition-colors ${isActive ? "text-ink" : "text-muted group-hover:text-ink"}`}>
                      {step.title}
                    </span>
                    <span className="text-sm font-semibold tabular-nums text-muted/60">0{index + 1}</span>
                  </span>
                  {/* Grid-rows trick animates the description open and closed. */}
                  <span
                    className={`grid transition-[grid-template-rows,opacity] duration-500 ease-out ${
                      isActive ? "grid-rows-[1fr] opacity-100" : "grid-rows-[0fr] opacity-0"
                    }`}
                  >
                    <span className="overflow-hidden">
                      <span className="block pt-2 text-[15px] leading-relaxed text-muted">{step.text}</span>
                    </span>
                  </span>
                </span>
              </button>
            </li>
          );
        })}
      </ol>

      <div className="relative flex min-h-[460px] items-center justify-center overflow-hidden rounded-2xl border border-line bg-subtle p-6 sm:p-10">
        <div key={active} className="anim-slide-in relative w-full max-w-[340px] rounded-[28px] border border-line bg-white p-5">
          {active === 0 && <ChooseService />}
          {active === 1 && <CompareBusinesses />}
          {active === 2 && <PickSlot />}
          {active === 3 && <TrackStatus />}
        </div>
      </div>
    </div>
  );
}

function PreviewTitle({ children, sub }: { children: string; sub: string }) {
  return (
    <div className="mb-4">
      <p className="text-base font-semibold">{children}</p>
      <p className="text-xs text-muted">{sub}</p>
    </div>
  );
}

function ChooseService() {
  const items: { icon: Icon; tone: Tone; label: string }[] = [
    { icon: Wrench, tone: "violet", label: "Oto tamir" },
    { icon: ShieldCheck, tone: "teal", label: "Muayene" },
    { icon: Gauge, tone: "blue", label: "Bakım" },
    { icon: Drop, tone: "blue", label: "Yıkama" },
    { icon: Tire, tone: "amber", label: "Lastik" },
    { icon: Truck, tone: "red", label: "Yol yardım" },
  ];
  return (
    <>
      <PreviewTitle sub="Bir hizmet alanı seçin">Hangi hizmete ihtiyacınız var?</PreviewTitle>
      <div className="grid grid-cols-3 gap-2.5">
        {items.map((item, index) => (
          <div
            key={item.label}
            className={`anim-slide-in flex flex-col items-center gap-2.5 rounded-2xl border px-1 pb-3 pt-4 ${
              index === 0 ? "border-accent bg-violet-soft" : "border-line"
            }`}
            style={{ animationDelay: `${index * 60}ms` }}
          >
            <Tile3D icon={item.icon} tone={item.tone} size={40} />
            <span className={`text-xs font-semibold ${index === 0 ? "text-accent-text" : ""}`}>{item.label}</span>
          </div>
        ))}
      </div>
    </>
  );
}

function CompareBusinesses() {
  // Sample listings; the names are illustrative, not real businesses.
  const rows: { name: string; meta: string; chip: string; tone?: Tone; selected?: boolean }[] = [
    { name: "Usta Oto Servis", meta: "Mekanik · 1,2 km", chip: "Bugün uygun", tone: "green", selected: true },
    { name: "Merkez Oto Elektrik", meta: "Elektrik · 2,4 km", chip: "Yarın" },
    { name: "Yıldız Kaporta", meta: "Kaporta · 3,1 km", chip: "Bugün uygun", tone: "green" },
  ];
  return (
    <>
      <PreviewTitle sub="Oto tamir · Yakınınızda">Servis işletmeleri</PreviewTitle>
      <ul className="space-y-2.5">
        {rows.map((row, index) => (
          <li
            key={row.name}
            className={`anim-slide-in flex items-center gap-3 rounded-2xl border p-3 ${row.selected ? "border-accent bg-violet-soft/60" : "border-line"}`}
            style={{ animationDelay: `${index * 90}ms` }}
          >
            <Tile3D icon={Storefront} tone="violet" size={40} />
            <span className="min-w-0 flex-1">
              <span className="block truncate text-[13px] font-semibold">{row.name}</span>
              <span className="block truncate text-xs text-muted">{row.meta}</span>
            </span>
            <StatusChip tone={row.tone}>{row.chip}</StatusChip>
          </li>
        ))}
      </ul>
    </>
  );
}

function PickSlot() {
  const slots = ["09:00", "09:30", "10:00", "10:30", "11:00", "11:30"];
  const full = new Set(["09:00", "11:00"]);
  return (
    <>
      <div className="mb-4 flex items-center gap-3">
        <Tile3D icon={ShieldCheck} tone="teal" size={40} />
        <div>
          <p className="text-base font-semibold">Muayene öncesi kontrol</p>
          <p className="text-xs text-muted">Cuma · 30 dk</p>
        </div>
      </div>
      <p className="mb-2.5 text-[11px] font-semibold uppercase tracking-[0.08em] text-muted">Saat seçin</p>
      <div className="grid grid-cols-3 gap-2">
        {slots.map((slot, index) => (
          <span
            key={slot}
            className={`anim-slide-in rounded-[10px] border py-2 text-center text-sm font-medium ${
              slot === "09:30"
                ? "border-accent bg-violet-soft text-accent-text"
                : full.has(slot)
                  ? "border-line bg-subtle text-muted/60 line-through"
                  : "border-line"
            }`}
            style={{ animationDelay: `${index * 50}ms` }}
          >
            {slot}
          </span>
        ))}
      </div>
      <span className="mt-5 flex h-11 items-center justify-center rounded-xl bg-accent text-sm font-semibold text-white">
        Randevu oluştur
      </span>
    </>
  );
}

function TrackStatus() {
  const trail: { label: string; tone: Tone; icon: Icon; note: string }[] = [
    { label: "Onay bekliyor", tone: "amber", icon: Clock, note: "Talep işletmeye iletildi" },
    { label: "Onaylandı", tone: "violet", icon: Check, note: "Randevu onaylandı" },
    { label: "Tamamlandı", tone: "green", icon: Car, note: "Araç teslime hazır" },
  ];
  return (
    <>
      <PreviewTitle sub="Cuma · 09:30">Randevu durumu</PreviewTitle>
      <ol className="relative space-y-4">
        <span aria-hidden className="absolute bottom-5 left-5 top-5 w-px bg-line" />
        {trail.map((item, index) => (
          <li key={item.label} className="anim-slide-in relative flex items-center gap-3" style={{ animationDelay: `${index * 350}ms` }}>
            <Tile3D icon={item.icon} tone={item.tone} size={40} />
            <span className="flex-1 text-sm text-muted">{item.note}</span>
            <StatusChip tone={item.tone}>{item.label}</StatusChip>
          </li>
        ))}
      </ol>
    </>
  );
}
