import type { ReactNode } from "react";
import { SiteFooter, SiteHeader } from "./site-chrome";
import { Container, SectionLabel } from "./ui";

export const SUPPORT_EMAIL = "destek@otoviser.com";

const legalLinks = [
  { href: "/gizlilik", label: "Gizlilik politikası" },
  { href: "/kosullar", label: "Kullanım koşulları" },
  { href: "/hesap-silme", label: "Hesap ve veri silme" },
];

/** Shared frame for the legal pages: site header, a plain title block, readable text column and the footer. */
export function LegalPage({
  label,
  title,
  intro,
  updated,
  current,
  children,
}: {
  label: string;
  title: string;
  intro?: ReactNode;
  updated: string;
  current: string;
  children: ReactNode;
}) {
  return (
    <>
      <SiteHeader />
      <main className="flex-1">
        <section className="border-b border-line bg-subtle">
          <Container className="py-14 lg:py-20">
            <div className="max-w-3xl">
              <SectionLabel>{label}</SectionLabel>
              <h1 className="mt-4 text-3xl font-semibold leading-[1.15] tracking-tight text-balance sm:text-4xl">{title}</h1>
              {intro && <div className="mt-5 text-lg leading-relaxed text-muted text-pretty">{intro}</div>}
              <p className="mt-6 text-sm text-muted">Son güncelleme: {updated}</p>
            </div>
          </Container>
        </section>
        <Container className="grid gap-12 py-14 lg:grid-cols-[1fr_14rem] lg:py-20">
          <article className="max-w-3xl space-y-12">{children}</article>
          <aside className="order-first lg:order-none">
            <nav aria-label="Yasal sayfalar" className="lg:sticky lg:top-24">
              <p className="text-sm font-semibold">Yasal</p>
              <ul className="mt-4 space-y-2.5">
                {legalLinks.map((link) => (
                  <li key={link.href}>
                    <a
                      href={link.href}
                      aria-current={current === link.href ? "page" : undefined}
                      className={`text-sm hover:text-ink ${current === link.href ? "font-semibold text-accent-text" : "text-muted"}`}
                    >
                      {link.label}
                    </a>
                  </li>
                ))}
              </ul>
            </nav>
          </aside>
        </Container>
      </main>
      <SiteFooter />
    </>
  );
}

export function LegalSection({ id, title, children }: { id?: string; title: string; children: ReactNode }) {
  return (
    <section id={id} className="scroll-mt-24">
      <h2 className="text-xl font-semibold tracking-tight sm:text-2xl">{title}</h2>
      <div className="mt-4 space-y-4 text-[15px] leading-relaxed text-ink/85 [&_a]:font-medium [&_a]:text-accent-text [&_a:hover]:underline [&_strong]:font-semibold [&_strong]:text-ink">
        {children}
      </div>
    </section>
  );
}

export function LegalList({ items }: { items: ReactNode[] }) {
  return (
    <ul className="space-y-2.5">
      {items.map((item, index) => (
        <li key={index} className="flex gap-3">
          <span aria-hidden className="mt-[0.6em] h-1.5 w-1.5 shrink-0 rounded-full bg-accent" />
          <span>{item}</span>
        </li>
      ))}
    </ul>
  );
}

/** Two-column table of "what" and "details", used for data categories and retention. */
export function LegalTable({ head, rows }: { head: [string, string]; rows: [ReactNode, ReactNode][] }) {
  return (
    <div className="overflow-hidden rounded-2xl border border-line">
      <table className="w-full text-left text-sm">
        <thead className="bg-subtle">
          <tr>
            <th className="w-2/5 px-4 py-3 font-semibold">{head[0]}</th>
            <th className="px-4 py-3 font-semibold">{head[1]}</th>
          </tr>
        </thead>
        <tbody>
          {rows.map(([a, b], index) => (
            <tr key={index} className="border-t border-line align-top">
              <td className="px-4 py-3 font-medium text-ink">{a}</td>
              <td className="px-4 py-3 text-muted">{b}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

export function SupportMail({ subject }: { subject?: string }) {
  const href = subject ? `mailto:${SUPPORT_EMAIL}?subject=${encodeURIComponent(subject)}` : `mailto:${SUPPORT_EMAIL}`;
  return <a href={href}>{SUPPORT_EMAIL}</a>;
}
