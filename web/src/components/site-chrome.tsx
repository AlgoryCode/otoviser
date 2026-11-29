import Link from "next/link";
import { AppleLogo, Envelope, GooglePlayLogo, List, Wrench } from "@phosphor-icons/react/dist/ssr";
import { ButtonLink, Container } from "./ui";

const navLinks = [
  { href: "/#hakkimizda", label: "Hakkımızda" },
  { href: "/#hizmetler", label: "Hizmetler" },
  { href: "/isletmeler", label: "İşletmeler için" },
  { href: "/#yol-haritasi", label: "Yol haritası" },
  { href: "/#iletisim", label: "İletişim" },
];

export function Logo() {
  return (
    <Link href="/" className="flex items-center gap-2.5" aria-label="OtoViser ana sayfa">
      <span className="inline-flex h-9 w-9 items-center justify-center rounded-xl bg-accent text-white">
        <Wrench size={20} weight="bold" />
      </span>
      <span className="text-lg font-bold tracking-tight">
        Oto<span className="text-accent-text">Viser</span>
      </span>
    </Link>
  );
}

/** Top bar; [cta] swaps the main button, e.g. "Başvuru yapın" on the business page. */
export function SiteHeader({
  cta = { href: "/#indir", label: "Uygulamayı indirin" },
  current,
}: {
  cta?: { href: string; label: string };
  current?: string;
}) {
  return (
    <header className="sticky top-0 z-40 border-b border-line bg-white/95 backdrop-blur">
      <Container className="grid h-16 grid-cols-[1fr_auto] items-center gap-4 md:grid-cols-[1fr_auto_1fr]">
        <div>
          <Logo />
        </div>
        <nav aria-label="Ana menü" className="hidden items-center gap-8 md:flex">
          {navLinks.map((link) => (
            <a
              key={link.href}
              href={link.href}
              aria-current={current === link.href ? "page" : undefined}
              className={`text-sm font-medium transition-colors hover:text-ink ${current === link.href ? "text-accent-text" : "text-muted"}`}
            >
              {link.label}
            </a>
          ))}
        </nav>
        <div className="flex items-center justify-end gap-2">
          <div className="hidden sm:block">
            <ButtonLink href={cta.href}>{cta.label}</ButtonLink>
          </div>
          {/* A details element gives the phone menu without client-side JavaScript. */}
          <details className="group relative md:hidden">
            <summary className="flex h-10 w-10 cursor-pointer list-none items-center justify-center rounded-xl bg-violet-soft text-accent-text [&::-webkit-details-marker]:hidden">
              <List size={22} />
              <span className="sr-only">Menüyü aç</span>
            </summary>
            <div className="absolute right-0 mt-2 w-56 rounded-2xl border border-line bg-white p-2 shadow-lg">
              {navLinks.map((link) => (
                <a key={link.href} href={link.href} className="block rounded-xl px-3 py-2.5 text-sm font-medium hover:bg-subtle">
                  {link.label}
                </a>
              ))}
              <a href={cta.href} className="mt-1 block rounded-xl bg-accent px-3 py-2.5 text-center text-sm font-semibold text-white">
                {cta.label}
              </a>
            </div>
          </details>
        </div>
      </Container>
    </header>
  );
}

/** Store buttons; the links are placeholders until the app is published. */
export function StoreButtons({ inverted = false }: { inverted?: boolean }) {
  const base = inverted ? "bg-white text-ink hover:bg-violet-soft" : "bg-ink text-white hover:bg-accent-deep";
  const stores = [
    { href: "#", icon: AppleLogo, top: "Yakında", name: "App Store" },
    { href: "#", icon: GooglePlayLogo, top: "Yakında", name: "Google Play" },
  ];
  return (
    <div className="flex flex-wrap gap-3">
      {stores.map(({ href, icon: StoreIcon, top, name }) => (
        <a key={name} href={href} className={`inline-flex h-13 items-center gap-3 rounded-xl px-4 transition-colors ${base}`}>
          <StoreIcon size={26} weight="fill" />
          <span className="flex flex-col leading-tight">
            <span className="text-[11px] opacity-75">{top}</span>
            <span className="text-[15px] font-semibold">{name}</span>
          </span>
        </a>
      ))}
    </div>
  );
}

export function SiteFooter() {
  const columns = [
    {
      title: "Kurumsal",
      links: [
        { label: "Hakkımızda", href: "/#hakkimizda" },
        { label: "Yol haritası", href: "/#yol-haritasi" },
        { label: "İletişim", href: "/#iletisim" },
      ],
    },
    {
      title: "Hizmetler",
      links: [
        { label: "Hizmet alanları", href: "/#hizmetler" },
        { label: "Nasıl çalışır", href: "/#nasil-calisir" },
        { label: "İşletmeler için", href: "/isletmeler" },
      ],
    },
    {
      title: "Yasal",
      links: [
        { label: "Kullanım koşulları", href: "/kosullar" },
        { label: "Gizlilik politikası", href: "/gizlilik" },
        { label: "KVKK aydınlatma metni", href: "/gizlilik#haklar" },
        { label: "Hesap ve veri silme", href: "/hesap-silme" },
      ],
    },
  ];
  return (
    <footer className="border-t border-line bg-subtle">
      <Container className="grid gap-10 py-14 md:grid-cols-[1.4fr_repeat(3,1fr)]">
        <div className="space-y-4">
          <Logo />
          <p className="max-w-xs text-sm leading-relaxed text-muted">
            Araç servis hizmetlerini tek platformda buluşturan mobil uygulama.
          </p>
          <div className="flex gap-2">
            <a href="mailto:info@otoviser.com" className="inline-flex items-center gap-2 text-sm font-medium text-ink hover:text-accent-text">
              <Envelope size={18} /> info@otoviser.com
            </a>
          </div>
        </div>
        {columns.map((column) => (
          <div key={column.title}>
            <p className="text-sm font-semibold">{column.title}</p>
            <ul className="mt-4 space-y-2.5">
              {column.links.map((link) => (
                <li key={link.label}>
                  <a href={link.href} className="text-sm text-muted hover:text-ink">
                    {link.label}
                  </a>
                </li>
              ))}
            </ul>
          </div>
        ))}
      </Container>
      <Container className="flex flex-col gap-2 border-t border-line py-6 text-xs text-muted sm:flex-row sm:justify-between">
        <p>© <CopyrightYear /> OtoViser. Tüm hakları saklıdır.</p>
        <p>www.otoviser.com</p>
      </Container>
    </footer>
  );
}

/** Cached at build time so the static page can still show the current year. */
async function CopyrightYear() {
  "use cache";
  return new Date().getFullYear();
}
