import type { Metadata } from "next";
import { LegalList, LegalPage, LegalSection, LegalTable, SupportMail } from "@/components/legal";

export const metadata: Metadata = {
  title: "Gizlilik Politikası | OtoViser",
  description:
    "OtoViser uygulamasında hangi kişisel verilerin toplandığı, hangi amaçla işlendiği, kimlerle paylaşıldığı ve KVKK kapsamındaki haklarınız.",
  alternates: { canonical: "/gizlilik" },
};

export default function PrivacyPage() {
  return (
    <LegalPage
      label="Gizlilik"
      title="Gizlilik Politikası ve KVKK Aydınlatma Metni"
      current="/gizlilik"
      updated="29 Kasım 2026"
      intro={
        <p>
          Bu metin, OtoViser mobil uygulamasını ve www.otoviser.com sitesini kullanırken kişisel verilerinizin nasıl
          işlendiğini 6698 sayılı Kişisel Verilerin Korunması Kanunu (KVKK) kapsamında açıklar.
        </p>
      }
    >
      <LegalSection id="veri-sorumlusu" title="1. Veri sorumlusu">
        <p>
          Kişisel verileriniz, veri sorumlusu sıfatıyla <strong>AlgoryCode</strong> tarafından, OtoViser uygulaması
          (&quot;OtoViser&quot;) aracılığıyla işlenir. Sorularınız ve talepleriniz için: <SupportMail />.
        </p>
      </LegalSection>

      <LegalSection id="toplanan-veriler" title="2. Topladığımız veriler">
        <p>Yalnızca hizmeti sunmak için gereken verileri topluyoruz:</p>
        <LegalTable
          head={["Veri", "Açıklama"]}
          rows={[
            ["Kimlik ve iletişim", "Ad soyad, e-posta adresi, telefon numarası."],
            ["Hesap güvenliği", "Şifreniz; yalnızca geri döndürülemez biçimde şifrelenmiş (hash) olarak saklanır."],
            [
              "Araç bilgileri",
              "Araç plakası, marka/model gibi araç bilgileri, kilometre, muayene ve bakım tarihleri.",
            ],
            ["Randevu ve teklifler", "Oluşturduğunuz randevular, talep ettiğiniz ve aldığınız teklifler."],
            ["Mesajlar", "İşletmelerle uygulama içinden yaptığınız yazışmalar."],
            ["Yorumlar ve puanlar", "İşletmeler için bıraktığınız yorumlar ve puanlar."],
            [
              "Fotoğraflar",
              "Yüklediğiniz fotoğraflar: randevu, teklif ve yorum fotoğrafları; işletmeler için kapak, kampanya ve vergi levhası görselleri.",
            ],
            [
              "İşletme bilgileri",
              "İşletme hesapları için vergi numarası veya TC kimlik numarası ile vergi dairesi (onaylı işletme rozeti başvurusu için).",
            ],
            [
              "Konum",
              "Yaklaşık ve kesin konum; yalnızca uygulama açıkken ve izin verdiğinizde alınır. Arka planda konum alınmaz.",
            ],
            ["Cihaz bildirim kimliği", "Anlık bildirim gönderebilmek için cihazınıza ait bildirim token'ı (Firebase Cloud Messaging)."],
            ["Oturum bilgileri", "Giriş yaptığınız cihaz bilgisi ve IP adresi."],
          ]}
        />
      </LegalSection>

      <LegalSection id="amaclar" title="3. Verileri hangi amaçlarla kullanıyoruz">
        <LegalList
          items={[
            "Hesabınızı oluşturmak, girişinizi sağlamak ve hesabınızı yönetmek.",
            "Randevu, teklif ve mesajlaşma hizmetlerini sunmak; araçlarınızın bakım ve muayene takibini yapmak.",
            "Konumunuza göre yakındaki servisleri sıralamak; işletme hesaplarında işletmenin harita konumunu kaydetmek.",
            "Randevu, teklif ve mesajlarla ilgili bildirim göndermek.",
            "Hesap güvenliğini sağlamak, kötüye kullanımı önlemek; içerik bildirme, kullanıcı engelleme ve içerik denetimi süreçlerini yürütmek.",
            "Destek taleplerinizi yanıtlamak.",
            "Onaylı işletme rozeti başvurularını değerlendirmek.",
          ]}
        />
        <p>
          Verileriniz KVKK m.5 kapsamında; sözleşmenin kurulması ve ifası, hukuki yükümlülüklerin yerine getirilmesi,
          meşru menfaatlerimiz ve gerektiğinde açık rızanız (örneğin konum ve bildirim izinleri) hukuki sebeplerine
          dayanılarak işlenir.
        </p>
      </LegalSection>

      <LegalSection id="konum" title="4. Konum verisi">
        <p>
          Konum izni isteğe bağlıdır. İzin verirseniz konumunuz yalnızca uygulama açıkken, yakındaki servisleri
          sıralamak ve işletme hesabında işletmenin harita konumunu kaydetmek için kullanılır. Uygulama arka planda
          konum almaz. İzni istediğiniz zaman cihaz ayarlarından kapatabilirsiniz; bu durumda servisleri konuma göre
          sıralama özelliği çalışmaz.
        </p>
      </LegalSection>

      <LegalSection id="paylasim" title="5. Verilerin paylaşılması">
        <LegalList
          items={[
            <>
              <strong>Verilerinizi satmıyoruz</strong> ve uygulamada reklam bulunmuyor; verileriniz reklam amacıyla
              kullanılmaz.
            </>,
            "Randevu, teklif ve mesaj bilgileriniz yalnızca ilgili işletmeyle paylaşılır.",
            "Yorumlarınız ve puanlarınız, ilgili işletmenin sayfasında diğer kullanıcılara görünür.",
            <>
              Hizmeti sunabilmek için şu hizmet sağlayıcılarla çalışırız: barındırma (sunucular Türkiye veya Avrupa
              Birliği&apos;nde), anlık bildirimler için Google Firebase Cloud Messaging ve e-posta gönderim hizmeti. Bu
              sağlayıcılar verileri yalnızca bizim adımıza ve hizmetin gerektirdiği ölçüde işler.
            </>,
            "Yasal olarak zorunlu olduğunda yetkili kamu kurum ve kuruluşlarıyla paylaşılabilir.",
          ]}
        />
        <p>
          Firebase Cloud Messaging kullanımı nedeniyle bildirim token&apos;ı yurt dışındaki sunuculara aktarılabilir. Bu
          aktarım KVKK m.9 hükümlerine uygun olarak yapılır.
        </p>
      </LegalSection>

      <LegalSection id="guvenlik" title="6. Veri güvenliği">
        <p>
          Uygulama ile sunucularımız arasındaki tüm veri aktarımı HTTPS ile şifrelenir. Şifreler açık metin olarak
          saklanmaz. Verilere erişim, hizmetin gerektirdiği kişilerle sınırlıdır.
        </p>
      </LegalSection>

      <LegalSection id="saklama" title="7. Saklama süresi ve silme">
        <p>
          Verileriniz hesabınız açık kaldığı sürece saklanır. Hesabınızı sildiğinizde ad soyad, e-posta, telefon ve
          şifre bilgileriniz silinir; araçlarınız, favorileriniz, bildirimleriniz ve kayıtlı cihazlarınız kaldırılır.
          Yasal yükümlülükler nedeniyle saklanması gereken kayıtlar sizinle ilişkilendirilmeyecek şekilde anonim olarak tutulur.
        </p>
        <p>
          Hesabınızı nasıl sileceğiniz <a href="/hesap-silme">Hesap ve veri silme</a> sayfasında anlatılmıştır.
        </p>
      </LegalSection>

      <LegalSection id="haklar" title="8. KVKK kapsamındaki haklarınız">
        <p>KVKK m.11 uyarınca şu haklara sahipsiniz:</p>
        <LegalList
          items={[
            "Kişisel verilerinizin işlenip işlenmediğini öğrenmek,",
            "İşlenmişse buna ilişkin bilgi talep etmek,",
            "İşlenme amacını ve amacına uygun kullanılıp kullanılmadığını öğrenmek,",
            "Yurt içinde veya yurt dışında aktarıldığı üçüncü kişileri bilmek,",
            "Eksik veya yanlış işlenmişse düzeltilmesini istemek,",
            "KVKK m.7 çerçevesinde silinmesini veya yok edilmesini istemek,",
            "Düzeltme ve silme işlemlerinin, verilerin aktarıldığı üçüncü kişilere bildirilmesini istemek,",
            "Münhasıran otomatik sistemlerle analiz edilmesi sonucu aleyhinize bir sonuç çıkmasına itiraz etmek,",
            "Kanuna aykırı işleme nedeniyle zarara uğramanız hâlinde zararın giderilmesini talep etmek.",
          ]}
        />
        <p>
          Taleplerinizi kayıtlı e-posta adresinizden <SupportMail subject="KVKK başvurusu" /> adresine
          iletebilirsiniz. Başvurular en geç 30 gün içinde ücretsiz olarak sonuçlandırılır.
        </p>
      </LegalSection>

      <LegalSection id="cocuklar" title="9. Çocukların gizliliği">
        <p>
          OtoViser 18 yaşından küçüklere yönelik değildir ve bilerek 18 yaş altındaki kişilerden veri toplamayız.
          Böyle bir durumu fark ederseniz bize bildirin; ilgili hesabı sileriz.
        </p>
      </LegalSection>

      <LegalSection id="degisiklikler" title="10. Değişiklikler">
        <p>
          Bu metni zaman zaman güncelleyebiliriz. Güncel sürüm her zaman bu sayfada yayımlanır ve üstteki tarih
          değiştirilir. Önemli değişiklikleri uygulama içinden de duyururuz.
        </p>
      </LegalSection>

      <LegalSection id="iletisim" title="11. İletişim">
        <p>
          Gizlilikle ilgili tüm sorularınız için: <SupportMail />
        </p>
      </LegalSection>
    </LegalPage>
  );
}
