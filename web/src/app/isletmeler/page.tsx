import type { Metadata } from "next";
import { Application, Benefits, BusinessHero, Modules, Onboarding, Roles, Workflow } from "@/components/business";
import { SiteFooter, SiteHeader } from "@/components/site-chrome";

export const metadata: Metadata = {
  title: "OtoViser İşletme | Servis yönetimi ve yeni müşteriler",
  description:
    "OtoViser İşletme ile randevu, iş emri, araç kaydı, finans ve personel süreçlerinizi tek uygulamadan yönetin; hizmet arayan araç sahiplerine ulaşın.",
  alternates: { canonical: "/isletmeler" },
};

export default function BusinessPage() {
  return (
    <>
      <SiteHeader cta={{ href: "#basvuru", label: "Başvuru yapın" }} current="/isletmeler" />
      <main className="flex-1">
        <BusinessHero />
        <Benefits />
        <Modules />
        <Workflow />
        <Roles />
        <Onboarding />
        <Application />
      </main>
      <SiteFooter />
    </>
  );
}
