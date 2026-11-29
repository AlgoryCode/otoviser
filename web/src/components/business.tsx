import type { Icon } from "@phosphor-icons/react";
import {
  ArrowRight,
  CalendarCheck,
  CalendarPlus,
  Car,
  Check,
  ClipboardText,
  Envelope,
  Eye,
  Gauge,
  HandCoins,
  Minus,
  ShieldCheck,
  Storefront,
  Wrench,
  Archive,
} from "@phosphor-icons/react/dist/ssr";
import { ModuleExplorer } from "./module-explorer";
import { Reveal } from "./reveal";
import { Tile3D } from "./scenes";
import { ButtonLink, Container, PlateLabel, SectionHeading, SectionLabel, StatusChip, type Tone } from "./ui";

/* ------------------------------------------------------------------ Hero */

export function BusinessHero() {
  return (
    <section className="border-b border-line">
      <Container className="grid items-center gap-14 py-16 lg:grid-cols-[1.1fr_1fr] lg:gap-16 lg:py-24">
        <div>
          <Reveal>
            <SectionLabel>OtoViser İşletme</SectionLabel>
          </Reveal>
          <Reveal delay={80}>
            <h1 className="mt-5 text-4xl font-semibold leading-[1.1] tracking-tight text-balance sm:text-[2.75rem] lg:text-[3rem]">
              Servisinizi tek ekrandan yönetin, yeni müşterilere ulaşın.
            </h1>
          </Reveal>
          <Reveal delay={160}>
            <p className="mt-6 max-w-xl text-lg leading-relaxed text-muted text-pretty">
              OtoViser İşletme; randevu, iş emri, araç kaydı, finans ve personel süreçlerini tek mobil uygulamada
              toplar. Platformda yer alan işletmeler, hizmet arayan araç sahiplerine doğrudan görünür.
            </p>
          </Reveal>
          <Reveal delay={240} className="mt-9 flex flex-wrap gap-3">
            <ButtonLink href="#basvuru">
              Başvuru yapın <ArrowRight size={18} />
            </ButtonLink>
            <ButtonLink href="#moduller" variant="outline">
              Modülleri inceleyin
            </ButtonLink>
          </Reveal>
        </div>

        <Reveal delay={200}>
          <DashboardPreview />
        </Reveal>
      </Container>
    </section>
  );
}

/** Sample of the app's home screen for a workshop: day summary and the next appointments. */
function DashboardPreview() {
  const stats: { icon: Icon; tone: Tone; value: string; label: string }[] = [
    { icon: CalendarCheck, tone: "violet", value: "8", label: "Randevu" },
    { icon: ClipboardText, tone: "blue", value: "5", label: "Açık iş emri" },
    { icon: Car, tone: "green", value: "2", label: "Teslime hazır" },
  ];
  return (
    <div className="relative rounded-[32px] border border-line bg-subtle p-4 sm:p-6">
      <div className="flex items-center justify-between px-1 pb-4">
        <p className="text-[11px] font-semibold uppercase tracking-[0.08em] text-muted">Örnek ekran · Bugün</p>
        <span className="flex items-center gap-1.5 text-xs text-muted">
          <span className="inline-flex h-2 w-2 rounded-full bg-green" />
          Açık
        </span>
      </div>
      <div className="grid grid-cols-3 gap-3">
        {stats.map((stat) => (
          <div key={stat.label} className="rounded-2xl border border-line bg-white p-3.5">
            <Tile3D icon={stat.icon} tone={stat.tone} size={36} />
            <p className="mt-3 text-2xl font-semibold tabular-nums">{stat.value}</p>
            <p className="text-xs text-muted">{stat.label}</p>
          </div>
        ))}
      </div>
      <div className="mt-3 rounded-2xl border border-line bg-white p-4">
        <p className="mb-3 text-sm font-semibold">Sıradaki randevular</p>
        {[
          { time: "09:30", plate: "34 ABC 123", type: "Araç muayenesi", icon: ShieldCheck, tone: "violet" as Tone, status: "Onaylandı", st: "violet" as Tone },
          { time: "10:00", plate: "06 KLM 45", type: "Periyodik bakım", icon: Gauge, tone: "blue" as Tone, status: "Onay bekliyor", st: "amber" as Tone },
        ].map((row) => (
          <div key={row.time} className="flex items-center gap-3 border-t border-line py-3 first:border-t-0 first:pt-0 last:pb-0">
            <span className="w-11 text-sm font-semibold">{row.time}</span>
            <Tile3D icon={row.icon} tone={row.tone} size={32} />
            <span className="min-w-0 flex-1">
              <PlateLabel plate={row.plate} />
              <span className="mt-1 block truncate text-xs text-muted">{row.type}</span>
            </span>
            <span className="hidden sm:block">
              <StatusChip tone={row.st}>{row.status}</StatusChip>
            </span>
          </div>
        ))}
      </div>
    </div>
  );
}

/* -------------------------------------------------------------- Benefits */

const benefits: { icon: Icon; tone: Tone; title: string; text: string }[] = [
  {
    icon: Eye,
    tone: "violet",
    title: "Görünürlük",
    text: "İşletmeniz, bölgesinde hizmet arayan araç sahiplerinin karşısına hizmet alanlarınızla birlikte çıkar.",
  },
  {
    icon: CalendarCheck,
    tone: "teal",
    title: "Planlı çalışma",
    text: "Randevular saatlik kapasitenize göre alınır; yoğunluk önceden görülür, bekleme süresi azalır.",
  },
  {
    icon: Archive,
    tone: "blue",
    title: "Her şey kayıt altında",
    text: "İş emirleri, araç geçmişi, hasar fotoğrafları ve tahsilatlar tek yerde, her an erişilebilir.",
  },
];

export function Benefits() {
  return (
    <section className="py-20 sm:py-28">
      <Container>
        <Reveal>
          <SectionHeading label="Neden OtoViser" title="İşletmenize kazandırdıklarımız" />
        </Reveal>
        <div className="mt-12 grid gap-4 md:grid-cols-3">
          {benefits.map((benefit, index) => (
            <Reveal key={benefit.title} delay={index * 110}>
              <article className="flex h-full flex-col rounded-2xl border border-line bg-white p-8 transition-[border-color,box-shadow] duration-500 hover:border-violet/40 hover:shadow-violet/10">
                <div className="flex items-center">
                  <Tile3D icon={benefit.icon} tone={benefit.tone} size={52} />
                </div>
                <h3 className="mt-6 text-xl font-semibold">{benefit.title}</h3>
                <p className="mt-2 text-[15px] leading-relaxed text-muted">{benefit.text}</p>
              </article>
            </Reveal>
          ))}
        </div>
      </Container>
    </section>
  );
}

/* --------------------------------------------------------------- Modules */

export function Modules() {
  return (
    <section id="moduller" className="scroll-mt-20 border-y border-line bg-subtle py-20 sm:py-28">
      <Container>
        <Reveal>
          <SectionHeading
            label="Modüller"
            title="Servisinizin günlük işleri için gereken her şey"
            text="Bir modül seçerek kapsamını ve uygulamadaki örnek ekranını inceleyebilirsiniz."
          />
        </Reveal>
        <Reveal delay={120}>
          <ModuleExplorer />
        </Reveal>
      </Container>
    </section>
  );
}

/* -------------------------------------------------------------- Workflow */

const journey: { icon: Icon; tone: Tone; title: string; text: string; chip: string }[] = [
  { icon: CalendarPlus, tone: "violet", title: "Randevu", text: "Talep gelir; yönetici onaylar.", chip: "Onaylandı" },
  { icon: Car, tone: "teal", title: "Araç kabul", text: "Araç geldiğinde randevudan iş emri açılır.", chip: "Kabul edildi" },
  { icon: Wrench, tone: "amber", title: "İşlem", text: "Parça ve işçilik kalemleri işlenir.", chip: "İşlemde" },
  { icon: Check, tone: "green", title: "Teslim", text: "Araç hazır olduğunda durum güncellenir.", chip: "Teslime hazır" },
  { icon: HandCoins, tone: "blue", title: "Tahsilat", text: "Ödeme alınır, tutar gelire yazılır.", chip: "Gelire yazıldı" },
];

const chipTone: Record<string, Tone> = {
  Onaylandı: "violet",
  "Kabul edildi": "blue",
  İşlemde: "amber",
  "Teslime hazır": "green",
  "Gelire yazıldı": "green",
};

export function Workflow() {
  return (
    <section className="py-20 sm:py-28">
      <Container>
        <Reveal>
          <SectionHeading
            label="İş akışı"
            title="Bir aracın servisteki yolculuğu"
            text="Randevudan tahsilata kadar her adım uygulamada birbirine bağlıdır; aynı bilgiyi iki kez girmezsiniz."
          />
        </Reveal>
        <Reveal className="relative mt-14">
          <div aria-hidden className="absolute left-[30px] right-[30px] top-[30px] hidden h-px bg-line lg:block">
            <div className="draw-line h-full w-full bg-accent" />
          </div>
          <ol className="grid gap-8 sm:grid-cols-2 lg:grid-cols-5 lg:gap-6">
            {journey.map((step, index) => (
              <li key={step.title} className="relative">
                <span className="relative inline-flex rounded-[18px] bg-white p-1">
                  <Tile3D icon={step.icon} tone={step.tone} size={56} />
                </span>
                <p className="mt-5 text-xs font-semibold tabular-nums text-muted">0{index + 1}</p>
                <h3 className="mt-1 text-lg font-semibold">{step.title}</h3>
                <p className="mt-1.5 text-[15px] leading-relaxed text-muted">{step.text}</p>
                <div className="mt-3">
                  <StatusChip tone={chipTone[step.chip]}>{step.chip}</StatusChip>
                </div>
              </li>
            ))}
          </ol>
        </Reveal>
      </Container>
    </section>
  );
}

/* ----------------------------------------------------------------- Roles */

const permissions: { label: string; admin: boolean | string; staff: boolean | string }[] = [
  { label: "Araç ve iş emri kaydı, durum güncelleme", admin: true, staff: true },
  { label: "Randevu talebi oluşturma", admin: "Doğrudan onaylı", staff: "Onaya düşer" },
  { label: "Randevu onaylama", admin: true, staff: false },
  { label: "Ödeme alma", admin: true, staff: false },
  { label: "İzin talebi", admin: "Doğrudan onaylı", staff: "Onaya düşer" },
  { label: "İzin onaylama", admin: true, staff: false },
  { label: "Gelir ve gider", admin: true, staff: false },
  { label: "Personel hesapları", admin: true, staff: false },
];

function PermissionCell({ value }: { value: boolean | string }) {
  if (typeof value === "string") return <StatusChip tone={value === "Onaya düşer" ? "amber" : "violet"}>{value}</StatusChip>;
  return value ? (
    <span className="inline-flex h-7 w-7 items-center justify-center rounded-lg bg-green-soft text-green">
      <Check size={16} weight="bold" />
      <span className="sr-only">Var</span>
    </span>
  ) : (
    <span className="inline-flex h-7 w-7 items-center justify-center rounded-lg bg-subtle text-muted/60">
      <Minus size={16} />
      <span className="sr-only">Yok</span>
    </span>
  );
}

export function Roles() {
  return (
    <section className="border-t border-line bg-subtle py-20 sm:py-28">
      <Container className="grid gap-12 lg:grid-cols-[1fr_1.5fr] lg:gap-16">
        <Reveal>
          <SectionHeading
            label="Ekip ve yetkiler"
            title="Herkes yalnızca kendi işini görür"
            text="İşletme hesabını açan kişi yönetici olur ve personel hesaplarını kendisi oluşturur. Onay gerektiren işlemler yöneticiye düşer."
          />
        </Reveal>
        <Reveal delay={120} className="overflow-hidden rounded-2xl border border-line bg-white">
          <table className="w-full text-left text-[15px]">
            <thead>
              <tr className="border-b border-line bg-subtle/60 text-xs font-semibold uppercase tracking-[0.08em] text-muted">
                <th scope="col" className="px-5 py-4 font-semibold">İşlem</th>
                <th scope="col" className="px-3 py-4 text-center font-semibold">Yönetici</th>
                <th scope="col" className="px-3 py-4 text-center font-semibold">Personel</th>
              </tr>
            </thead>
            <tbody>
              {permissions.map((row) => (
                <tr key={row.label} className="border-t border-line first:border-t-0">
                  <th scope="row" className="px-5 py-3.5 font-medium">{row.label}</th>
                  <td className="px-3 py-3.5 text-center"><PermissionCell value={row.admin} /></td>
                  <td className="px-3 py-3.5 text-center"><PermissionCell value={row.staff} /></td>
                </tr>
              ))}
            </tbody>
          </table>
        </Reveal>
      </Container>
    </section>
  );
}

/* ------------------------------------------------------------ Onboarding */

const onboarding: { title: string; text: string }[] = [
  { title: "Başvuru", text: "İşletme bilgilerinizi ve hizmet alanlarınızı bize iletin." },
  { title: "Tanışma görüşmesi", text: "İhtiyaçlarınızı ve çalışma düzeninizi birlikte değerlendiriyoruz." },
  { title: "Hesap kurulumu", text: "Yönetici hesabınız açılır; çalışma saatleri ve kapasiteniz tanımlanır." },
  { title: "Yayına alma", text: "Ekibinizi ekler, işletmenizi araç sahiplerine görünür hale getirirsiniz." },
];

const audiences: { label: string; phase?: string }[] = [
  { label: "Mekanik servisler" },
  { label: "Oto elektrik" },
  { label: "Kaporta ve boya" },
  { label: "Periyodik bakım servisleri" },
  { label: "Muayene öncesi kontrol" },
  { label: "Lastik ve akü", phase: "2. aşama" },
  { label: "Seyyar yıkama ekipleri", phase: "2. aşama" },
  { label: "Yol yardım ve çekici", phase: "3. aşama" },
];

export function Onboarding() {
  return (
    <section className="py-20 sm:py-28">
      <Container>
        <div className="grid gap-14 lg:grid-cols-2 lg:gap-20">
          <div>
            <Reveal>
              <SectionHeading label="Katılım süreci" title="Dört adımda platformdasınız" />
            </Reveal>
            <ol className="mt-10">
              {onboarding.map((step, index) => (
                <Reveal as="li" key={step.title} delay={index * 100} className="relative flex gap-5 pb-8 last:pb-0">
                  {index < onboarding.length - 1 && <span aria-hidden className="absolute bottom-0 left-[19px] top-11 w-px bg-line" />}
                  <span className="relative inline-flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-line bg-white text-sm font-semibold tabular-nums text-accent-text">
                    {index + 1}
                  </span>
                  <div className="pt-1.5">
                    <h3 className="text-base font-semibold">{step.title}</h3>
                    <p className="mt-1 text-[15px] leading-relaxed text-muted">{step.text}</p>
                  </div>
                </Reveal>
              ))}
            </ol>
          </div>

          <div>
            <Reveal>
              <SectionHeading label="Kimler katılabilir" title="Platforma katılabilecek işletmeler" />
            </Reveal>
            <Reveal delay={120} className="mt-10 flex flex-wrap gap-2.5">
              {audiences.map((item) => (
                <span
                  key={item.label}
                  className={`inline-flex items-center gap-2 rounded-xl border px-4 py-2.5 text-[15px] font-medium ${
                    item.phase ? "border-dashed border-line text-muted" : "border-line bg-white"
                  }`}
                >
                  {item.label}
                  {item.phase && <StatusChip tone="amber">{item.phase}</StatusChip>}
                </span>
              ))}
            </Reveal>
            <Reveal delay={200}>
              <p className="mt-6 text-sm leading-relaxed text-muted">
                İlk aşamada oto tamir ve bakım işletmeleri kabul edilmektedir. Diğer hizmet alanları için ön başvuru
                yapabilirsiniz.
              </p>
            </Reveal>
          </div>
        </div>
      </Container>
    </section>
  );
}

/* ----------------------------------------------------------- Application */

const applicationFields = ["İşletme adı ve şehir", "Hizmet alanlarınız", "Çalışan sayısı", "Yetkili kişi ve telefon"];

export function Application() {
  return (
    <section id="basvuru" className="scroll-mt-20 pb-20 sm:pb-28">
      <Container>
        <Reveal className="relative grid gap-10 overflow-hidden rounded-3xl bg-accent-deep p-8 sm:p-12 lg:grid-cols-[1.2fr_1fr] lg:gap-16">
          <div className="relative">
            <p className="text-xs font-semibold uppercase tracking-[0.08em] text-white/60">Başvuru</p>
            <h2 className="mt-3 text-3xl font-semibold tracking-tight text-white text-balance sm:text-4xl">
              İşletmenizi OtoViser&apos;a ekleyin
            </h2>
            <p className="mt-4 max-w-lg text-lg leading-relaxed text-white/75">
              Başvurunuzu e-posta ile iletin; ekibimiz sizinle iletişime geçerek süreci başlatsın.
            </p>
            <a
              href="mailto:isletme@otoviser.com?subject=OtoViser%20i%C5%9Fletme%20ba%C5%9Fvurusu"
              className="mt-8 inline-flex h-12 items-center gap-2 rounded-xl bg-white px-5 text-[15px] font-semibold text-accent-deep transition-colors hover:bg-violet-soft"
            >
              <Envelope size={18} /> isletme@otoviser.com
            </a>
          </div>
          <div className="relative rounded-2xl border border-white/15 bg-white/5 p-6">
            <div className="flex items-center gap-3">
              <Tile3D icon={Storefront} tone="violet" size={44} />
              <p className="text-base font-semibold text-white">Başvuruda belirtmeniz gerekenler</p>
            </div>
            <ul className="mt-5 space-y-3">
              {applicationFields.map((field) => (
                <li key={field} className="flex items-center gap-3 text-[15px] text-white/85">
                  <span className="inline-flex h-6 w-6 items-center justify-center rounded-lg bg-white/10 text-white">
                    <Check size={13} weight="bold" />
                  </span>
                  {field}
                </li>
              ))}
            </ul>
          </div>
        </Reveal>
      </Container>
    </section>
  );
}

