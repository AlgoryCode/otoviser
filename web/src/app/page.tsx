import { About, AppScreens, Contact, DownloadCta, ForBusinesses, Hero, HowItWorks, Roadmap, Services } from "@/components/sections";
import { SiteFooter, SiteHeader } from "@/components/site-chrome";

export default function Home() {
  return (
    <>
      <SiteHeader />
      <main className="flex-1">
        <Hero />
        <About />
        <Services />
        <HowItWorks />
        <AppScreens />
        <ForBusinesses />
        <Roadmap />
        <DownloadCta />
        <Contact />
      </main>
      <SiteFooter />
    </>
  );
}
