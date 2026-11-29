import {
  ArrowRight,
  CalendarCheck,
  Check,
  Drop,
  Envelope,
  Gauge,
  Handshake,
  ShieldCheck,
  Storefront,
  Tire,
  Truck,
  Wrench,
  Eye,
} from "@phosphor-icons/react/dist/ssr";
import type { Icon } from "@phosphor-icons/react";
import { HowItWorks as HowItWorksSteps } from "./how-it-works";
import { Reveal } from "./reveal";
import { InspectionScene, MaintenanceScene, RepairScene, RoadsideScene, TyreScene, WashScene } from "./scenes";
import { StoreButtons } from "./site-chrome";
import { ButtonLink, Container, IconTile, ImageSlot, SectionHeading, SectionLabel, StatusChip, type Tone } from "./ui";

type Service = { icon: Icon; tone: Tone; title: string; text: string; phase: 1 | 2 | 3 };

const services: Service[] = [
  {
    icon: Wrench,
    tone: "violet",
    title: "Oto tamir",
    text: "Mekanik, elektrik ve kaporta onarımı için bölgenizdeki servisler.",
    phase: 1,
  },
  {
    icon: ShieldCheck,
    tone: "teal",
    title: "Muayene hazırlığı",
    text: "Araç muayenesi öncesi kontrol ve eksik giderme randevuları.",
    phase: 1,
  },
  {
    icon: Gauge,
    tone: "blue",
    title: "Periyodik bakım",
    text: "Yağ, filtre ve genel bakım işlemleri için planlı randevu.",
    phase: 1,
  },
  {
    icon: Drop,
    tone: "blue",
    title: "Seyyar oto yıkama",
    text: "Aracınızın bulunduğu adreste yıkama ve detaylı temizlik.",
    phase: 2,
  },
  {
    icon: Tire,
    tone: "amber",
    title: "Lastik ve akü",
    text: "Lastik değişimi, rot-balans ve akü hizmetleri.",
    phase: 2,
  },
  {
    icon: Truck,
    tone: "red",
    title: "Yol yardım ve çekici",
    text: "Yolda kaldığınızda konuma göre en yakın yardım ekibi.",
    phase: 3,
  },
];

/* ------------------------------------------------------------------ Hero */

export function Hero() {
  return (
    <section className="border-b border-line">
      <Container className="grid items-center gap-12 py-16 lg:grid-cols-[1.15fr_1fr] lg:gap-20 lg:py-24">
        <div>
          <Reveal>
            <SectionLabel>Araç servis platformu</SectionLabel>
          </Reveal>
          <Reveal delay={80}>
            <h1 className="mt-5 text-4xl font-semibold leading-[1.1] tracking-tight text-balance sm:text-[2.75rem] lg:text-[3rem]">
              Araç servis hizmetlerini tek platformda buluşturuyoruz.
            </h1>
          </Reveal>
          <Reveal delay={160}>
            <p className="mt-6 max-w-xl text-lg leading-relaxed text-muted text-pretty">
              OtoViser; oto tamir, bakım ve muayene hazırlığından seyyar yıkama ve yol yardıma kadar aracınızla ilgili
              hizmetleri bulmanızı, karşılaştırmanızı ve randevu almanızı sağlayan mobil uygulamadır.
            </p>
          </Reveal>
          <Reveal delay={240} className="mt-9 flex flex-wrap gap-3">
            <ButtonLink href="#indir">
              Uygulamayı indirin <ArrowRight size={18} />
            </ButtonLink>
            <ButtonLink href="/isletmeler" variant="outline">
              İşletmeler için
            </ButtonLink>
          </Reveal>
        </div>

        <Reveal delay={200}>
          <ImageSlot label="Ana görsel: uygulama ekranı ya da araç servis fotoğrafı (4:5)" ratio="4 / 5" />
        </Reveal>
      </Container>

      {/* Index of service areas, read like a company's line of business. */}
      <div className="border-t border-line bg-subtle">
        <Container>
          <ul className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6">
            {services.map((service, index) => (
              <Reveal
                as="li"
                key={service.title}
                delay={index * 70}
                className="flex items-center gap-3 border-line py-5 pr-4 lg:border-l lg:pl-5 lg:first:border-l-0 lg:first:pl-0"
              >
                <IconTile icon={service.icon} tone={service.tone} size={36} />
                <span className="text-sm font-semibold leading-tight">{service.title}</span>
              </Reveal>
            ))}
          </ul>
        </Container>
      </div>
    </section>
  );
}

/* ----------------------------------------------------------------- About */

const principles: { icon: Icon; title: string; text: string }[] = [
  {
    icon: Eye,
    title: "Şeffaflık",
    text: "Hizmet kapsamı, süre ve işlem durumu her aşamada açıkça görünür.",
  },
  {
    icon: Handshake,
    title: "Güvenilir işletmeler",
    text: "Platformdaki servisler, işlerini dijital olarak yöneten işletmelerden oluşur.",
  },
  {
    icon: CalendarCheck,
    title: "Planlı hizmet",
    text: "Randevular işletmenin gerçek kapasitesine göre verilir; bekleme süresi kısalır.",
  },
];

export function About() {
  return (
    <section id="hakkimizda" className="scroll-mt-20 py-20 sm:py-28">
      <Container>
        <div className="grid gap-10 lg:grid-cols-[1fr_1.2fr] lg:gap-20">
          <Reveal>
            <SectionHeading
              label="Hakkımızda"
              title="Araç sahipleri ile servis işletmelerini aynı noktada buluşturuyoruz"
            />
          </Reveal>
          <Reveal delay={100} className="space-y-5 text-lg leading-relaxed text-muted">
            <p>
              OtoViser, oto tamir işletmelerinin randevu, iş emri ve müşteri süreçlerini yönettiği bir uygulama olarak
              geliştirildi. Bugün aynı altyapıyı araç sahiplerinin kullanımına açıyoruz.
            </p>
            <p>
              Hedefimiz, aracın bakımından yolda kalma anına kadar ihtiyaç duyulan tüm hizmetlere tek bir uygulamadan,
              güvenilir ve planlı biçimde ulaşılmasını sağlamak.
            </p>
          </Reveal>
        </div>

        <div className="mt-16 grid gap-px overflow-hidden rounded-2xl border border-line bg-line md:grid-cols-3">
          {principles.map((item, index) => (
            <Reveal key={item.title} delay={index * 100} className="bg-white p-8">
              <IconTile icon={item.icon} tone="violet" size={44} />
              <h3 className="mt-6 text-lg font-semibold">{item.title}</h3>
              <p className="mt-2 text-[15px] leading-relaxed text-muted">{item.text}</p>
            </Reveal>
          ))}
        </div>
      </Container>
    </section>
  );
}

/* -------------------------------------------------------------- Services */

const phaseChip: Record<Service["phase"], { label: string; tone: Tone }> = {
  1: { label: "1. aşama", tone: "green" },
  2: { label: "2. aşama", tone: "amber" },
  3: { label: "3. aşama", tone: "grey" },
};

const serviceScenes: Record<string, () => React.JSX.Element> = {
  "Oto tamir": RepairScene,
  "Muayene hazırlığı": InspectionScene,
  "Periyodik bakım": MaintenanceScene,
  "Seyyar oto yıkama": WashScene,
  "Lastik ve akü": TyreScene,
  "Yol yardım ve çekici": RoadsideScene,
};

export function Services() {
  return (
    <section id="hizmetler" className="scroll-mt-20 border-t border-line py-20 sm:py-28">
      <Container>
        <Reveal>
          <SectionHeading
            label="Hizmetler"
            title="Hizmet alanlarımız"
            text="Platform oto tamir işletmeleriyle başlıyor; diğer hizmet alanları aşamalı olarak devreye alınacak."
          />
        </Reveal>

        <div className="mt-12 grid gap-4 md:grid-cols-2">
          {services.map((service, index) => {
            const Scene = serviceScenes[service.title];
            return (
              <Reveal key={service.title} delay={(index % 2) * 120}>
                <article className="group flex h-full flex-col overflow-hidden rounded-2xl border border-line bg-white transition-[border-color,box-shadow] duration-500 hover:border-violet/40 hover:shadow-violet/10">
                  <div className="flex items-start justify-between gap-4 p-6 pb-0 sm:p-8 sm:pb-0">
                    <div className="max-w-sm">
                      <h3 className="text-2xl font-semibold tracking-tight">{service.title}</h3>
                      <p className="mt-2 text-[15px] leading-relaxed text-muted">{service.text}</p>
                    </div>
                    <StatusChip tone={phaseChip[service.phase].tone}>{phaseChip[service.phase].label}</StatusChip>
                  </div>
                  <div className="flex flex-1 items-end justify-center px-4 pb-6 pt-8">
                    <Scene />
                  </div>
                </article>
              </Reveal>
            );
          })}
        </div>
      </Container>
    </section>
  );
}

/* ---------------------------------------------------------- How it works */

export function HowItWorks() {
  return (
    <section id="nasil-calisir" className="scroll-mt-20 border-t border-line bg-white py-20 sm:py-28">
      <Container>
        <Reveal>
          <SectionHeading
            label="Nasıl çalışır"
            title="Servis randevusu dört adımda tamamlanır"
            text="Adımların üzerine tıklayarak uygulamadaki akışı inceleyebilirsiniz."
          />
        </Reveal>
        <Reveal delay={120}>
          <HowItWorksSteps />
        </Reveal>
      </Container>
    </section>
  );
}

/* ----------------------------------------------------------- App screens */

const screens = [
  { title: "Hizmet arama", label: "Hizmet arama ekranı (9:19)" },
  { title: "Randevu", label: "Randevu oluşturma ekranı (9:19)" },
  { title: "İşlem takibi", label: "Randevu / işlem takip ekranı (9:19)" },
];

export function AppScreens() {
  return (
    <section id="uygulama" className="scroll-mt-20 py-20 sm:py-28">
      <Container>
        <Reveal>
          <SectionHeading
            label="Uygulama"
            title="Sade ve anlaşılır bir deneyim"
            text="Uygulama, servis işletmelerinin günlük olarak kullandığı arayüzle aynı tasarım dilini paylaşır."
            center
          />
        </Reveal>
        <div className="mx-auto mt-14 grid max-w-4xl gap-6 sm:grid-cols-3">
          {screens.map((screen, index) => (
            <Reveal key={screen.title} delay={index * 120}>
              <div className={`rounded-[2rem] border border-line bg-white p-2.5 ${index === 1 ? "sm:-translate-y-6" : ""}`}>
                <ImageSlot label={screen.label} ratio="9 / 19" className="rounded-[1.6rem]" />
              </div>
              <p className="mt-4 text-center text-sm font-semibold">{screen.title}</p>
            </Reveal>
          ))}
        </div>
      </Container>
    </section>
  );
}

/* ------------------------------------------------------------ Businesses */

const businessPoints = ["Yeni müşterilere ulaşın", "Randevu ve kapasite yönetimi", "İş emri, araç ve finans takibi"];

/** Short teaser on the home page; the full business story lives on /isletmeler. */
export function ForBusinesses() {
  return (
    <section id="isletmeler" className="scroll-mt-20 border-t border-line bg-subtle py-20 sm:py-28">
      <Container>
        <Reveal className="grid items-center gap-10 rounded-3xl border border-line bg-white p-8 sm:p-12 lg:grid-cols-[1.3fr_1fr] lg:gap-16">
          <div>
            <SectionLabel>İşletmeler için</SectionLabel>
            <h2 className="mt-3 text-3xl font-semibold tracking-tight text-balance sm:text-4xl">
              Servis işletmenizi OtoViser&apos;a taşıyın
            </h2>
            <p className="mt-4 max-w-xl text-lg leading-relaxed text-muted">
              Platforma katılan işletmeler yeni müşterilere ulaşır, günlük operasyonlarını da aynı uygulamadan yönetir.
            </p>
            <ul className="mt-8 space-y-3">
              {businessPoints.map((point) => (
                <li key={point} className="flex items-center gap-3 text-[15px] font-medium">
                  <span className="inline-flex h-6 w-6 items-center justify-center rounded-lg bg-violet-soft text-accent-text">
                    <Check size={14} weight="bold" />
                  </span>
                  {point}
                </li>
              ))}
            </ul>
            <div className="mt-9">
              <ButtonLink href="/isletmeler">
                İşletmeler sayfasını inceleyin <ArrowRight size={18} />
              </ButtonLink>
            </div>
          </div>
          <div className="flex justify-center">
            <RepairScene />
          </div>
        </Reveal>
      </Container>
    </section>
  );
}

/* --------------------------------------------------------------- Roadmap */

const roadmap: { phase: string; title: string; text: string; status: string; tone: Tone; icon: Icon }[] = [
  {
    phase: "1. aşama",
    title: "Oto tamir işletmeleri",
    text: "Tamir, bakım ve muayene hazırlığı randevuları; işletmeler için servis yönetimi.",
    status: "Devrede",
    tone: "green",
    icon: Wrench,
  },
  {
    phase: "2. aşama",
    title: "Seyyar yıkama, lastik ve akü",
    text: "Adreste hizmet veren ekipler ve saat bazlı planlama.",
    status: "Hazırlanıyor",
    tone: "amber",
    icon: Drop,
  },
  {
    phase: "3. aşama",
    title: "Yol yardım ve çekici",
    text: "Konum paylaşımı ile en yakın yardım ekibine ulaşım ve canlı takip.",
    status: "Planlandı",
    tone: "grey",
    icon: Truck,
  },
];

export function Roadmap() {
  return (
    <section id="yol-haritasi" className="scroll-mt-20 py-20 sm:py-28">
      <Container>
        <Reveal>
          <SectionHeading label="Yol haritası" title="Aşamalı büyüme planımız" />
        </Reveal>

        <Reveal className="relative mt-14">
          {/* Timeline rail behind the three phases; it draws in from the left on desktop. */}
          <div aria-hidden className="absolute left-0 right-0 top-[22px] hidden h-px bg-line md:block">
            <div className="draw-line h-full w-full bg-accent" />
          </div>
          <ol className="grid gap-10 md:grid-cols-3 md:gap-8">
            {roadmap.map((item) => (
              <li key={item.title} className="relative">
                <span className="relative inline-flex rounded-[15px] bg-white p-0.5 pr-3">
                  <IconTile icon={item.icon} tone="violet" size={44} />
                </span>
                <div className="mt-6 flex items-center gap-3">
                  <p className="text-xs font-semibold uppercase tracking-[0.08em] text-muted">{item.phase}</p>
                  <StatusChip tone={item.tone}>{item.status}</StatusChip>
                </div>
                <h3 className="mt-2 text-lg font-semibold">{item.title}</h3>
                <p className="mt-2 text-[15px] leading-relaxed text-muted">{item.text}</p>
              </li>
            ))}
          </ol>
        </Reveal>
      </Container>
    </section>
  );
}

/* ---------------------------------------------------------- Download CTA */

export function DownloadCta() {
  return (
    <section id="indir" className="scroll-mt-20 pb-20 sm:pb-28">
      <Container>
        <Reveal className="grid items-center gap-10 overflow-hidden rounded-3xl bg-accent-deep p-8 sm:p-12 lg:grid-cols-[1.3fr_1fr]">
          <div>
            <h2 className="text-3xl font-semibold tracking-tight text-white text-balance sm:text-4xl">
              OtoViser yakında App Store ve Google Play&apos;de
            </h2>
            <p className="mt-4 max-w-lg text-lg leading-relaxed text-white/75">
              Uygulama yayına alındığında mağaza bağlantıları bu sayfada paylaşılacaktır.
            </p>
            <div className="mt-8">
              <StoreButtons inverted />
            </div>
          </div>
          <ImageSlot label="Uygulama ekranlarından oluşan görsel (1:1)" ratio="1 / 1" tone="dark" />
        </Reveal>
      </Container>
    </section>
  );
}

/* --------------------------------------------------------------- Contact */

const contacts: { icon: Icon; title: string; text: string; email: string }[] = [
  {
    icon: Envelope,
    title: "Genel bilgi",
    text: "OtoViser hakkındaki sorularınız ve iş birliği talepleriniz için.",
    email: "info@otoviser.com",
  },
  {
    icon: Storefront,
    title: "İşletme başvuruları",
    text: "Servis işletmenizi platforma eklemek için başvurunuzu iletin.",
    email: "isletme@otoviser.com",
  },
];

export function Contact() {
  return (
    <section id="iletisim" className="scroll-mt-20 border-t border-line py-20 sm:py-28">
      <Container className="grid gap-12 lg:grid-cols-[1fr_1.4fr] lg:gap-20">
        <Reveal>
          <SectionHeading label="İletişim" title="Bizimle iletişime geçin" text="Talebinize en kısa sürede dönüş yapılır." />
        </Reveal>
        <div className="grid gap-4 sm:grid-cols-2">
          {contacts.map((contact, index) => (
            <Reveal key={contact.title} delay={index * 100}>
              <a
                href={`mailto:${contact.email}`}
                className="group flex h-full flex-col rounded-2xl border border-line bg-white p-7 transition-colors hover:border-accent"
              >
                <IconTile icon={contact.icon} tone="violet" size={44} />
                <h3 className="mt-6 text-lg font-semibold">{contact.title}</h3>
                <p className="mt-2 flex-1 text-[15px] leading-relaxed text-muted">{contact.text}</p>
                <span className="mt-6 inline-flex items-center gap-2 text-[15px] font-semibold text-accent-text">
                  {contact.email}
                  <ArrowRight size={16} className="transition-transform group-hover:translate-x-1" />
                </span>
              </a>
            </Reveal>
          ))}
        </div>
      </Container>
    </section>
  );
}
