import Link from "next/link";
import type { Icon } from "@phosphor-icons/react";
import { ImageSquare } from "@phosphor-icons/react/dist/ssr";
import type { ReactNode } from "react";

/** Same tones as the mobile app: a line icon colour on a pale square of the same hue. */
export type Tone = "violet" | "teal" | "green" | "red" | "amber" | "blue" | "grey";

const toneClasses: Record<Tone, string> = {
  violet: "text-violet bg-violet-soft",
  teal: "text-teal bg-teal-soft",
  green: "text-green bg-green-soft",
  red: "text-red bg-red-soft",
  amber: "text-amber bg-amber-soft",
  blue: "text-blue bg-blue-soft",
  grey: "text-grey bg-grey-soft",
};

export function Container({ children, className = "" }: { children: ReactNode; className?: string }) {
  return <div className={`mx-auto w-full max-w-6xl px-4 sm:px-6 ${className}`}>{children}</div>;
}

/** Soft square with a thin icon; the corner radius is a third of the size, like IconTile in the app. */
export function IconTile({ icon: IconComponent, tone = "violet", size = 40 }: { icon: Icon; tone?: Tone; size?: number }) {
  return (
    <span
      className={`inline-flex shrink-0 items-center justify-center ${toneClasses[tone]}`}
      style={{ width: size, height: size, borderRadius: size / 3 }}
    >
      <IconComponent size={size * 0.55} weight="regular" />
    </span>
  );
}

/** Small soft-filled label such as "Onaylandı"; neutral when no tone is given. */
export function StatusChip({ children, tone }: { children: ReactNode; tone?: Tone }) {
  return (
    <span
      className={`inline-flex items-center whitespace-nowrap rounded-lg px-2.5 py-1 text-xs font-semibold ${
        tone ? toneClasses[tone] : "bg-subtle text-muted"
      }`}
    >
      {children}
    </span>
  );
}

export function PlateLabel({ plate }: { plate: string }) {
  return <span className="inline-block rounded-md border border-ink px-2.5 py-0.5 text-[15px] font-semibold">{plate}</span>;
}

/** White card with a thin grey border and 16px corners, as AppCard. */
export function Card({ children, className = "" }: { children: ReactNode; className?: string }) {
  return <div className={`rounded-2xl border border-line bg-white ${className}`}>{children}</div>;
}

export function SectionLabel({ children }: { children: ReactNode }) {
  return <p className="text-xs font-semibold uppercase tracking-[0.08em] text-accent-text">{children}</p>;
}

export function SectionHeading({ label, title, text, center = false }: { label: string; title: string; text?: string; center?: boolean }) {
  return (
    <div className={`max-w-2xl ${center ? "mx-auto text-center" : ""}`}>
      <SectionLabel>{label}</SectionLabel>
      <h2 className="mt-3 text-3xl font-semibold tracking-tight text-balance sm:text-4xl">{title}</h2>
      {text && <p className="mt-4 text-lg leading-relaxed text-muted text-pretty">{text}</p>}
    </div>
  );
}

/**
 * Empty frame for an image the owner will supply later. The label says what belongs there and at which ratio,
 * so swapping in the real picture is a one-line change.
 */
export function ImageSlot({
  label,
  ratio = "4 / 3",
  className = "",
  tone = "light",
}: {
  label: string;
  ratio?: string;
  className?: string;
  tone?: "light" | "dark";
}) {
  const colors =
    tone === "dark" ? "border-white/25 bg-white/5 text-white/70" : "border-[#d9d5e2] bg-subtle text-muted";
  return (
    <div
      role="img"
      aria-label={`Görsel alanı: ${label}`}
      style={{ aspectRatio: ratio }}
      className={`flex w-full flex-col items-center justify-center gap-3 rounded-2xl border border-dashed p-6 text-center ${colors} ${className}`}
    >
      <ImageSquare size={28} />
      <p className="max-w-[15rem] text-xs leading-relaxed">{label}</p>
    </div>
  );
}

export function ButtonLink({
  href,
  children,
  variant = "primary",
}: {
  href: string;
  children: ReactNode;
  variant?: "primary" | "outline";
}) {
  const styles = {
    primary: "bg-accent text-white hover:bg-accent-text",
    outline: "border border-line bg-white text-ink hover:border-accent",
  }[variant];
  return (
    <Link
      href={href}
      className={`inline-flex h-12 items-center justify-center gap-2 rounded-xl px-5 text-[15px] font-semibold transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-accent ${styles}`}
    >
      {children}
    </Link>
  );
}
