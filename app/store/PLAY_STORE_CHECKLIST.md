# OtoViser — Google Play yayın listesi

## Durum (29 Kasım 2026)
- ✅ Release adresi `https://prod.api.otoviser.com` (`gradle.properties`)
- ✅ Upload anahtarı `~/.otoviser/upload-keystore.jks`, parolası `otoviser/keystore.properties` (git dışı) — **ikisini de yedekleyin**
- ✅ İmzalı paket: `store/otoviser-1.0.0-1.aab` (versionCode 1, 1.0.0). Yeni sürüm: `./gradlew :composeApp:bundleRelease -PversionCode=2`
- ✅ Web: `/gizlilik`, `/hesap-silme`, `/kosullar` (web/ — yayınlanması gerekiyor)
- ✅ Mağaza metni `store/listing-tr.md`, form cevapları `store/play-console-forms.md`
- ✅ Görseller `store/graphics/` (8 ekran görüntüsü 1080×1920, öne çıkan görsel 1024×500)
- ✅ Prod backend yayında: https://prod.api.otoviser.com (Coolify `otoviser-backend`, ayrı Postgres `otoviser-postgres-prod`, V27, push ve SMTP açık). Kod GitHub'da güncel (main).
- ✅ İnceleme müşteri hesabı prod'da (bilgiler `demo-accounts.local.md`)
- ⛔ İnceleme işletme hesabı e-posta doğrulaması bekliyor (review.isletme@otoviser.com'a kod gitti, kutu yok)
- R8 küçültme kapalı bırakıldı (Ktor/serialization ile çalışma zamanı riski; prod ayaktayken test edilip açılabilir)

Durum: ✅ hazır · 🛠 ben hazırlarım · 👤 senin yapman gereken · ❓ karar gerekiyor

## 1. Hesap ve yasal
| | Madde | Not |
|---|---|---|
| 👤 | Google Play Console geliştirici hesabı (25 $) | **Kişisel** hesapsa üretime çıkmadan önce **12 test kullanıcısıyla 14 gün kapalı test** zorunlu. **Kuruluş** hesabı (D-U-N-S numarası) bu şartı taşımaz. |
| 🛠 | Gizlilik politikası sayfası (URL) | Kamera, konum, ad/telefon/e-posta, plaka, fotoğraf ve mesaj işlendiği için zorunlu. otoviser.com'a `/gizlilik` sayfası olarak eklenebilir. |
| 🛠 | Hesap silme web sayfası (URL) | Uygulama içi "Hesabımı sil" var; Play ayrıca uygulamayı kurmadan silme isteği yapılabilecek bir web adresi istiyor. `/hesap-silme`. |
| 🛠 | Kullanım koşulları sayfası | Zorunlu değil ama işletme–müşteri pazaryeri olduğu için önerilir. |
| 👤 | İletişim e-postası (mağazada görünür) | Örn. destek@otoviser.com |

## 2. Uygulama (build)
| | Madde | Not |
|---|---|---|
| ✅ | Paket adı `com.otoviser.app`, targetSdk 36, minSdk 26 | Play'in güncel targetSdk şartını karşılıyor. |
| ✅ | Uygulama ikonu (adaptive) ve 512×512 Play ikonu | `store/play-icon-512.png` |
| ✅ | Uygulama içi hesap silme, içerik bildirme/engelleme | Kullanıcı içeriği (yorum, mesaj, fotoğraf) politikası için gerekli. |
| ❓ | Release backend adresi | `https://prod.api.otoviser.com` |
| 🛠 | Upload anahtarı (keystore) + imzalı release | `keystore.properties` (git dışında). Play App Signing açılır. |
| 🛠 | `bundleRelease` ile .aab üretimi | versionCode/versionName ayarı. |
| 🛠 | R8 küçültme (minify) + ProGuard kuralları | Boyutu düşürür; önerilir. |
| ❓ | Firebase (push) üretim projesi | `google-services.json` var; canlı backend'in de aynı Firebase projesine bildirim gönderdiğinden emin olunmalı. |

## 3. Mağaza sayfası (Türkçe)
| | Madde | Sınır |
|---|---|---|
| 🛠 | Uygulama adı | 30 karakter — öneri: "OtoViser: Oto Servis Randevu" |
| 🛠 | Kısa açıklama | 80 karakter |
| 🛠 | Tam açıklama | 4000 karakter; müşteri ve işletme tarafı ayrı bölümler |
| 🛠 | Öne çıkan görsel (feature graphic) | 1024×500 PNG/JPG, zorunlu |
| 🛠 | Telefon ekran görüntüleri | En az 2, önerilen 6–8; 9:16, en az 1080 px. Demo verisiyle müşteri + işletme ekranları, başlıklı çerçeveler |
| — | Tablet ekran görüntüleri | Tablet için özel tasarım iddia edilmiyorsa gerekmez |
| 🛠 | Kategori / etiketler | Otomobil ve Araçlar |
| ❓ | İngilizce mağaza sayfası | Uygulama yalnızca Türkçe; sadece TR yayın önerilir |

## 4. Play Console formları
| | Form | Cevap taslağı |
|---|---|---|
| 🛠 | Veri güvenliği (Data safety) | Toplanan: ad, e-posta, telefon, yaklaşık+kesin konum, fotoğraflar, mesajlar, uygulama etkinliği (randevu), cihaz kimliği (push token). Paylaşım yok; aktarımda şifreli; silme isteği var. |
| 🛠 | İçerik derecelendirme (IARC) | Şiddet/kumar yok; kullanıcılar arası iletişim **var** (mesajlaşma) |
| 🛠 | Hedef kitle | 18+ (çocuklara yönelik değil) |
| ✅ | Reklam | Reklam içermiyor |
| 🛠 | Uygulama erişimi (inceleme için hesap) | İnceleyici için canlı sunucuda bir müşteri ve bir işletme demo hesabı + girişte e-posta doğrulama nasıl geçilir notu |
| 🛠 | İzin beyanları | Konum: yakındaki servisler ve işletme konumu (yalnızca ön planda). Kamera: kapak/yorum fotoğrafı. Bildirim: randevu ve mesaj. |
| — | Finans / sağlık / haber / devlet beyanları | Hayır |

## 5. Yayın akışı
1. 👤 Play Console'da uygulamayı oluştur (ad, TR varsayılan dil, ücretsiz, uygulama).
2. 🛠 İmzalı .aab → **Dahili test** kanalına yükle, kendi cihazında dene.
3. 👤 (Kişisel hesapsa) **Kapalı test**: 12+ test kullanıcısı, 14 gün aktif.
4. 🛠/👤 Formlar + mağaza sayfası doldurulur, **Üretim** için incelemeye gönderilir (genelde 1–7 gün).
