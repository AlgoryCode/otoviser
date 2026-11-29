import type { Metadata } from "next";
import { LegalList, LegalPage, LegalSection, SupportMail } from "@/components/legal";

export const metadata: Metadata = {
  title: "Kullanım Koşulları | OtoViser",
  description:
    "OtoViser uygulamasının kullanım koşulları: platformun rolü, kullanıcı içerikleri, işletme hesapları, sorumluluk ve uygulanacak hukuk.",
  alternates: { canonical: "/kosullar" },
};

export default function TermsPage() {
  return (
    <LegalPage
      label="Koşullar"
      title="Kullanım Koşulları"
      current="/kosullar"
      updated="29 Kasım 2026"
      intro={
        <p>
          Bu koşullar, AlgoryCode tarafından sunulan OtoViser mobil uygulamasının ve www.otoviser.com sitesinin
          kullanımını düzenler. Uygulamayı kullanarak bu koşulları kabul etmiş olursunuz.
        </p>
      }
    >
      <LegalSection id="platform" title="1. OtoViser'in rolü">
        <p>
          OtoViser, araç sahiplerini oto servis, bakım, yıkama ve yol yardım gibi hizmetleri veren işletmelerle
          buluşturan bir <strong>aracı platformdur</strong>. Hizmetleri OtoViser değil, platformda yer alan işletmeler
          verir. Hizmetin kalitesi, süresi ve sonucu ile ilgili sorumluluk hizmeti veren işletmeye aittir.
        </p>
        <p>
          Uygulamada görünen fiyatlar, kampanyalar ve teklifler işletmelerin kendi beyanıdır. Kesin fiyat ve koşulları
          hizmet öncesinde işletmeyle netleştirmeniz gerekir.
        </p>
      </LegalSection>

      <LegalSection id="hesap" title="2. Hesap">
        <LegalList
          items={[
            "Uygulamayı kullanmak için 18 yaşını doldurmuş olmanız gerekir.",
            "Hesap oluştururken doğru ve güncel bilgi vermeniz gerekir.",
            "Şifrenizin gizliliğinden ve hesabınızla yapılan işlemlerden siz sorumlusunuz. Yetkisiz kullanım fark ederseniz bize hemen bildirin.",
            <>
              Hesabınızı istediğiniz zaman silebilirsiniz; adımlar <a href="/hesap-silme">Hesap ve veri silme</a>{" "}
              sayfasındadır.
            </>,
          ]}
        />
      </LegalSection>

      <LegalSection id="icerik" title="3. Kullanıcı içerikleri">
        <p>
          Yorum, puan, mesaj ve fotoğraf gibi paylaştığınız içeriklerden siz sorumlusunuz. Aşağıdaki içerikler
          yasaktır:
        </p>
        <LegalList
          items={[
            "Yanıltıcı, gerçeğe aykırı veya yaşanmamış bir deneyime dayanan yorum ve puanlar,",
            "Hakaret, tehdit, taciz, nefret söylemi veya müstehcen içerik,",
            "Başkalarına ait kişisel verilerin (telefon, adres, kimlik bilgisi, plaka vb.) izinsiz paylaşılması,",
            "Reklam, spam veya platform dışına yönlendirme amaçlı içerik,",
            "Yasalara veya üçüncü kişilerin haklarına aykırı her türlü içerik.",
          ]}
        />
        <p>
          Paylaştığınız içerikleri, hizmeti sunmak amacıyla (örneğin yorumunuzu işletme sayfasında göstermek için)
          kullanmamıza izin vermiş olursunuz.
        </p>
      </LegalSection>

      <LegalSection id="bildirme" title="4. Bildirme, engelleme ve denetim">
        <p>
          Kurallara aykırı bir içerik veya kullanıcıyla karşılaşırsanız uygulama içinden bildirebilir, bir kullanıcıyı
          ya da işletmeyi engelleyebilirsiniz. Bildirimleri inceleriz.
        </p>
        <p>
          Bu koşullara aykırı içerikleri önceden haber vermeden kaldırma, ilgili hesabı geçici olarak askıya alma veya
          kalıcı olarak kapatma hakkımız saklıdır.
        </p>
      </LegalSection>

      <LegalSection id="isletmeler" title="5. İşletme hesapları">
        <p>İşletme hesabı açan kullanıcılar ayrıca şunları kabul eder:</p>
        <LegalList
          items={[
            "İşletme adı, adres, konum, iletişim, hizmet ve fiyat bilgilerini doğru ve güncel tutmak,",
            "Onaylı işletme rozeti için verilen vergi numarası veya TC kimlik numarası, vergi dairesi ve vergi levhası bilgilerinin doğru ve işletmeye ait olduğunu,",
            "Randevu, teklif ve mesajlarla kendisiyle paylaşılan müşteri bilgilerini yalnızca ilgili hizmet için ve mevzuata uygun şekilde kullanmak,",
            "Verdiği hizmetle ilgili tüm yasal yükümlülükleri (fatura, garanti, tüketici hakları vb.) kendisinin yerine getirmek.",
          ]}
        />
        <p>
          Yanlış veya yanıltıcı bilgi verildiği tespit edilirse rozet geri alınabilir, işletme yayından kaldırılabilir
          veya hesap kapatılabilir.
        </p>
      </LegalSection>

      <LegalSection id="sorumluluk" title="6. Sorumluluğun sınırı">
        <p>
          OtoViser, işletmelerin verdiği hizmetlerin tarafı değildir. İşletmelerle aranızda doğabilecek
          anlaşmazlıklardan, hizmetin kalitesinden veya araçta oluşabilecek zararlardan OtoViser sorumlu tutulamaz.
        </p>
        <p>
          Uygulamayı kesintisiz ve hatasız sunmak için çalışırız, ancak bunu garanti etmeyiz. Bakım, güncelleme veya
          teknik nedenlerle hizmette kesinti olabilir. Yürürlükteki mevzuatın izin verdiği ölçüde, uygulamanın
          kullanımından doğan dolaylı zararlardan sorumlu değiliz.
        </p>
      </LegalSection>

      <LegalSection id="degisiklikler" title="7. Değişiklikler">
        <p>
          Bu koşulları zaman zaman güncelleyebiliriz. Güncel sürüm bu sayfada yayımlanır ve üstteki tarih değiştirilir.
          Önemli değişiklikleri uygulama içinden duyururuz. Değişiklikten sonra uygulamayı kullanmaya devam etmeniz,
          güncel koşulları kabul ettiğiniz anlamına gelir.
        </p>
      </LegalSection>

      <LegalSection id="hukuk" title="8. Uygulanacak hukuk">
        <p>
          Bu koşullar Türkiye Cumhuriyeti hukukuna tabidir. Doğabilecek uyuşmazlıklarda İstanbul mahkemeleri ve icra
          daireleri yetkilidir. Tüketici sıfatıyla hareket eden kullanıcıların tüketici hakem heyetlerine ve tüketici
          mahkemelerine başvurma hakları saklıdır.
        </p>
      </LegalSection>

      <LegalSection id="iletisim" title="9. İletişim">
        <p>
          Kullanım koşullarıyla ilgili sorularınız için: <SupportMail />
        </p>
      </LegalSection>
    </LegalPage>
  );
}
