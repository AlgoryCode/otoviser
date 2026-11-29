import type { Metadata } from "next";
import { Plus_Jakarta_Sans } from "next/font/google";
import "./globals.css";

const jakarta = Plus_Jakarta_Sans({
  variable: "--font-jakarta",
  subsets: ["latin", "latin-ext"],
});

export const metadata: Metadata = {
  metadataBase: new URL("https://www.otoviser.com"),
  title: "OtoViser | Araç servis hizmetleri tek platformda",
  description:
    "OtoViser; oto tamir, bakım ve muayene randevusu, seyyar oto yıkama ve yol yardım hizmetlerini tek mobil uygulamada bir araya getirir.",
  openGraph: {
    title: "OtoViser",
    description: "Oto tamir, randevu, seyyar yıkama ve yol yardım tek uygulamada.",
    url: "https://www.otoviser.com",
    siteName: "OtoViser",
    locale: "tr_TR",
    type: "website",
  },
};

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="tr" className={`${jakarta.variable} h-full antialiased`} suppressHydrationWarning>
      <head>
        {/* Marks that JavaScript runs, so scroll animations may start from a hidden state. */}
        <script dangerouslySetInnerHTML={{ __html: "document.documentElement.classList.add('js')" }} />
      </head>
      <body className="min-h-full flex flex-col font-sans">{children}</body>
    </html>
  );
}
