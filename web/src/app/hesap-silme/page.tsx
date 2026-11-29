import type { Metadata } from "next";
import { LegalList, LegalPage, LegalSection, LegalTable, SupportMail } from "@/components/legal";

export const metadata: Metadata = {
  title: "Hesap ve Veri Silme | OtoViser (AlgoryCode)",
  description:
    "OtoViser hesabınızı ve verilerinizi nasıl silebileceğiniz; hangi verilerin silindiği ve hangilerinin ne kadar süre saklandığı.",
  alternates: { canonical: "/hesap-silme" },
};

export default function AccountDeletionPage() {
  return (
    <LegalPage
      label="Hesap silme"
      title="OtoViser hesap ve veri silme"
      current="/hesap-silme"
      updated="29 Kasım 2026"
      intro={
        <p>
          Bu sayfa, <strong className="font-semibold text-ink">AlgoryCode</strong> tarafından geliştirilen{" "}
          <strong className="font-semibold text-ink">OtoViser</strong> uygulamasındaki hesabınızı ve buna bağlı
          verilerinizi nasıl sileceğinizi açıklar.
        </p>
      }
    >
      <LegalSection id="uygulamadan" title="1. Uygulamadan hesabınızı silin">
        <p>Hesabınızı uygulama içinden birkaç adımda silebilirsiniz:</p>
        <ol className="space-y-2.5">
          {[
            "OtoViser uygulamasını açın ve hesabınıza giriş yapın.",
            "Alt menüden Hesabım sekmesine gidin.",
            "Ayarlar → Hesap ve güvenlik bölümünü açın.",
            "Hesabımı sil seçeneğine dokunun.",
            "Onaylamak için şifrenizi girin.",
          ].map((step, index) => (
            <li key={step} className="flex gap-3">
              <span className="inline-flex h-6 w-6 shrink-0 items-center justify-center rounded-lg bg-violet-soft text-xs font-semibold text-accent-text">
                {index + 1}
              </span>
              <span>{step}</span>
            </li>
          ))}
        </ol>
        <p>
          İşletme hesabını silerseniz, işletmeniz de platformdan yayından kaldırılır ve kullanıcılar tarafından artık
          görüntülenemez.
        </p>
      </LegalSection>

      <LegalSection id="e-posta-ile" title="2. Uygulamaya erişemiyorsanız e-postayla talep edin">
        <p>
          Uygulamaya giriş yapamıyorsanız, hesabınıza kayıtlı e-posta adresinden{" "}
          <SupportMail subject="Hesap silme talebi" /> adresine <strong>&quot;Hesap silme talebi&quot;</strong>{" "}
          konulu bir e-posta gönderin.
        </p>
        <p>Talebiniz en geç 30 gün içinde işlenir ve sonuç size e-postayla bildirilir.</p>
      </LegalSection>

      <LegalSection id="silinen-veriler" title="3. Hangi veriler silinir, hangileri saklanır">
        <LegalTable
          head={["Veri", "Ne olur"]}
          rows={[
            ["Ad soyad, e-posta, telefon, şifre", "Kalıcı olarak silinir."],
            ["Araçlarınız ve araç bilgileri", "Kaldırılır."],
            ["Favorileriniz", "Kaldırılır."],
            ["Bildirimleriniz", "Kaldırılır."],
            ["Kayıtlı cihazlar ve bildirim token'ları", "Kaldırılır; artık bildirim gönderilmez."],
            ["İşletme hesabı", "İşletme yayından kaldırılır."],
            [
              "Yasal yükümlülük için saklanması gereken kayıtlar",
              "Sizinle ilişkilendirilmeyecek şekilde anonim olarak, ilgili mevzuatın öngördüğü süre boyunca saklanır.",
            ],
          ]}
        />
        <LegalList
          items={[
            "Silme işlemi geri alınamaz. Aynı e-posta adresiyle daha sonra yeni bir hesap açabilirsiniz, ancak eski verileriniz geri gelmez.",
            <>
              Ayrıntılı bilgi için <a href="/gizlilik">Gizlilik politikası</a> sayfasına bakabilirsiniz.
            </>,
          ]}
        />
      </LegalSection>

      <LegalSection id="iletisim" title="4. İletişim">
        <p>
          Hesap silme ile ilgili sorularınız için: <SupportMail />
        </p>
      </LegalSection>
    </LegalPage>
  );
}
