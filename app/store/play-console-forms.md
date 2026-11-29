# Play Console form cevapları (OtoViser 1.0.0)

## Uygulama ayarları
- Uygulama adı: OtoViser: Oto Servis Randevu · Varsayılan dil: Türkçe (tr-TR)
- Uygulama mı oyun mu: Uygulama · Ücretsiz
- Kategori: Otomobil ve Araçlar
- İletişim: destek@otoviser.com · https://www.otoviser.com

## Gizlilik politikası
https://www.otoviser.com/gizlilik

## Uygulama erişimi
"Tüm işlevler veya bazı işlevler kısıtlı" → giriş bilgileri verilir:
- Müşteri: `review.musteri@otoviser.com` (şifre: `~/Desktop/OtoViser/demo-accounts.local.md`)
- İşletme: `algorycode@gmail.com` (şifre aynı dosyada) — e-postası doğrulandı
- Not: "İlk ekranda 'Giriş yap'a dokunun. İki hesap da hazırdır, e-posta kodu istenmez."

## Reklamlar
Uygulama reklam içermiyor → Hayır

## İçerik derecelendirmesi (IARC)
- Kategori: "Yardımcı Program, Verimlilik, İletişim veya Diğer"
- Şiddet, cinsellik, küfür, uyuşturucu, kumar: Hayır
- Kullanıcılar birbirleriyle etkileşebilir / içerik paylaşabilir: **Evet** (mesajlaşma, yorum, fotoğraf)
- Kullanıcının konumu diğer kullanıcılarla paylaşılır: **Hayır** (yalnızca işletmenin dükkân konumu herkese açık)
- Dijital ürün satın alma: Hayır
- Beklenen sonuç: 3+ / PEGI 3 (etkileşim uyarısıyla)

## Hedef kitle ve içerik
- Hedef yaş: 18 ve üzeri
- Çocuklara hitap ediyor mu: Hayır

## Haber uygulaması / COVID / Devlet / Finans / Sağlık
Hepsi: Hayır

## Veri güvenliği (Data safety)
Genel:
- Veri topluyor ya da paylaşıyor mu: Evet
- Tüm veriler aktarımda şifreleniyor mu: Evet (HTTPS)
- Kullanıcı veri silme isteyebilir mi: Evet (uygulama içi + https://www.otoviser.com/hesap-silme)
- Üçüncü taraflarla paylaşım: Hayır (randevu bilgisinin ilgili işletmeye gitmesi kullanıcının isteğiyle yapılan aktarım sayılır; hizmet sağlayıcılar "paylaşım" değildir)

| Veri türü | Toplanıyor | Zorunlu mu | Amaç |
|---|---|---|---|
| Ad | Evet | Zorunlu | Uygulama işlevi, hesap yönetimi |
| E-posta adresi | Evet | Zorunlu | Hesap yönetimi, iletişim |
| Telefon numarası | Evet | Zorunlu | Uygulama işlevi (işletme sizi arayabilir) |
| Diğer kimlik bilgileri (vergi no / TC kimlik no — yalnızca işletme rozeti) | Evet | İsteğe bağlı | Dolandırıcılık önleme, güvenlik |
| Yaklaşık konum | Evet | İsteğe bağlı | Uygulama işlevi (yakındaki servisler) |
| Kesin konum | Evet | İsteğe bağlı | Uygulama işlevi (işletme harita konumu, yakınlık) |
| Fotoğraflar | Evet | İsteğe bağlı | Uygulama işlevi |
| Diğer kullanıcı içeriği (yorum, puan, randevu notu, teklif açıklaması) | Evet | İsteğe bağlı | Uygulama işlevi |
| E-postalar veya mesajlar → Uygulama içi mesajlar | Evet | İsteğe bağlı | Uygulama işlevi |
| Uygulama etkinliği → Uygulama içi işlemler (randevu, favori) | Evet | Zorunlu | Uygulama işlevi |
| Cihaz veya diğer kimlikler (FCM token) | Evet | Zorunlu | Uygulama işlevi (bildirim) |

Toplanmayan: finansal bilgi, sağlık, kişiler, takvim, ses, dosyalar, web geçmişi, kilitlenme/analitik (SDK yoksa).
Hiçbir veri "geçici işleniyor" işaretlenmez; hepsi sunucuda saklanır.

## İzinler (Play'in sorabileceği açıklamalar)
- `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION`: yalnızca uygulama açıkken; yakındaki servisleri sıralamak ve işletmenin dükkân konumunu kaydetmek için. Arka plan konumu yok.
- `CAMERA`: işletme kapak, kampanya, randevu/teklif/yorum fotoğrafı çekmek için.
- `POST_NOTIFICATIONS`: randevu, mesaj ve kampanya bildirimleri.

## Uygulama imzalama
Play App Signing açık; yüklenen paket upload anahtarıyla imzalı (`~/.otoviser/upload-keystore.jks`).
**Anahtarı ve `otoviser/keystore.properties` dosyasını yedekleyin** (ör. parola yöneticisi). Kaybolursa Play Console'dan upload anahtarı sıfırlama talebi gerekir.
