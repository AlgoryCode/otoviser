# OtoViser — mobil uygulama

Araç sahiplerinin hizmet aradığı ve randevu aldığı, işletmelerin talepleri yönettiği uygulama.
Kotlin Multiplatform + Compose Multiplatform (Android ve iOS). Backend: `../backend` (`/api/v1/market`,
`/api/v1/provider`).

## Roller

| Araç sahibi (CUSTOMER) | İşletme (PROVIDER) |
|---|---|
| Kartlarda puan, Açık/Kapalı, favori kalbi; işletme sayfasında fiyatlar, saatler, yorumlar | Çalışma saatleri, kapalı günler, hizmet fiyatları |
| **Mesajlar**: işletme, plaka ya da mesaj içeriğiyle arama (eşleşen mesaj vurgulu görünür); sohbet içinde arama (sonuçlar arasında ↑ ↓, vurgulu) | **Mesajlar**: müşteri, plaka ya da mesaj içeriğiyle arama; sohbet içinde arama |
| Tamamlanan randevuyu yıldızla değerlendirme; **Mesajlar** sekmesi (işletmelerle tüm yazışmalar) | **Mesajlar** sekmesi (müşterilerle tüm yazışmalar) |
| Bildirimler (zil), Araçlarım (muayene ve bakım hatırlatması, servis geçmişi), Favorilerim | Bildirimler (zil) |
| **Kampanya bildirimleri**: ilk favoride izin sorulur, Hesabım'da aç/kapat; bildirime dokununca kampanya ekranı (Randevu al / Hemen ara, "Bu işletmenin kampanya bildirimleri" anahtarı) | Kampanyalarım'da "N kişiye bildirim gönderildi" |
| İşletme sayfası sekmeli: **Bilgiler · Kampanyalar · Değerlendirmeler** | |
| **Teklif iste:** sorunu yaz, fotoğraf ekle; gelen teklifleri karşılaştır, birini seç, randevu formu dolu açılır | **Teklif istekleri** (Talepler başlığındaki ikon / İşletmem): şehirdeki açık istekler, fiyat ve not ile teklif |
| **Fırsatlar** sekmesi: tüm kampanyalar (Tümü · Favorilerimden · Yakınımda · Bitmek üzere), işletme sayfasında kampanyalar; kampanya kartında işletmenin seçtiği buton: **Randevu al** (form kampanya seçili açılır) ya da **Hemen ara**; randevu formunda kampanya da seçilebilir | **Kampanyalarım** (İşletmem → Yönetim): indirim / duyuru ekle, düzenle, sil; isteğe bağlı görsel (galeri / kamera); kampanya butonunu seç (Randevu al / İletişime geç / Buton yok); kampanyayla gelen randevuda mor **kampanya** etiketi, Raporlar'da **Kampanyalar** kartı (randevu, yeni müşteri, indirimli ciro) |
| Randevu talebine ve açık randevuya en fazla 4 fotoğraf | Randevu ve teklif fotoğraflarını görme |
| Müşteri alt menüsü: **Keşfet · Fırsatlar · [Teklif al] · Randevular · Mesajlar**; ortadaki yükseltilmiş **Teklif al** düğmesi Fotoğraf çek / Galeriden seç / Yazarak anlat seçeneklerini açar; Hesabım sağ üstteki baş harf avatarında | |
| **Keşfet** (müşterinin kendi sayfası): "Merhaba, Ad" başlığı; en üstte **Servisleri keşfet** kartı (Tamir · Muayene · Bakım · Harita kısayolları); **Hatırlatmalar** (yaklaşan randevular, 30 gün içinde ya da geçmiş muayene/bakım, değerlendirme bekleyen iş; yoksa "Her şey yolunda"); **Araçlarım** (plaka, muayene ve bakım durumu, son servis ve "Tekrar randevu", Araç ekle); **Duyurular** (süren kampanyalar ve OtoViser duyuru kartları) | |
| **Servisler** ekranı (Keşfet'teki karttan): arama; solda sabit **il** çipi (aranabilir il listesi), yanında yalnızca seçili filtreler kayan bir satırda; filtreler (hizmet, Şu an açık, onaylı, fiyat) filtre düğmesinden seçilir; arama kutusunun altında yan yana **Filtrele** ve **Sırala** düğmeleri; Sırala alttan bir ekran açar: A'dan Z'ye / Z'den A'ya, puan, fiyat ve yakınlık için artan / azalan (puanı, fiyatı ya da konumu olmayanlar her iki yönde de sonda). Seçili filtreler hem ekranda hem panelde tek renk (kırmızı) ve sağ üstte × ile görünür; ekranda × kaldırır, çipe dokunmak paneli açar; **Liste · Harita** anahtarı. Harita OpenStreetMap: konumu işaretli her işletme bir iğne, dokununca alttan işletme kartı, "Konumum" düğmesi | |
| **Yakınımdakiler**: konum izniyle en yakından sıralama, kartta "1,2 km"; işletme sayfasında adrese dokununca yol tarifi | **Haritadaki konum** (İşletmem): dükkândayken "Şu anki konumumu kullan", haritada gör, kaldır |
| Tamamlanan iş değerlendirilmediyse 3 saat sonra bir kez **"Nasıldı?"** bildirimi (09:00–21:00) | | **Talepler:** bekleyen / onaylı / geçmiş randevular |
| İşletme sayfası: kapak fotoğrafı, hizmetler, adres, telefon | Talebi onaylama, reddetme, tamamlama, iptal |
| Randevu talebi: hizmet, gün, boş saat, plaka | **İşletmem:** üstte kapak, ad ve durum etiketleri, "Müşteri gözüyle gör" önizlemesi; profil tamamlama çubuğu (eksiklere dokununca ilgili bölüm açılır); dört başlık — İşletme bilgileri (kapak fotoğrafı, ad, telefon, açıklama, adres, harita konumu), Hizmetler ve fiyatlar, Çalışma düzeni (saatler, kapalı günler, kapasite ve ustalar), Onaylı işletme rozeti — her biri kendi ekranında, kendi Kaydet'iyle; altta **Yönetim**: Müşterilerim, Teklif istekleri, Kampanyalarım, Değerlendirmeler (bekleyen iş sayılarıyla). İşletme hesabında Hesabım yalnızca şifre, çıkış ve hesap silme içerir |
| **Randevularım:** aktif / geçmiş, iptal | **Onaylı işletme rozeti** (İşletmem): önce yöntem seçilir — vergi numarasıyla başvur (VKN ya da TC kimlik no + vergi dairesi) ya da vergi levhası yükle (galeri / fotoğraf çek); durum, gönderilenler ve ret nedeni |
| Kartta ve işletme sayfasında mavi **onaylı** rozeti; işletmeyi ya da yorumu **bildir** (bayrak) | Yayından kaldırıldıysa İşletmem'de nedeni |
| **Hesabım**: Ayarlar (Hesap ve güvenlik, kampanya bildirimleri), Destek, en altta Çıkış yap. **Hesap ve güvenlik**: hesap bilgileri, Şifre değiştir, en altta ayrı ve kırmızı **Hesabımı sil** (şifreyle onay) | Aynısı; Hesabımı sil işletmeyi de yayından kaldırır |
| **Araç QR'ı** (Araçlarım'da ve Keşfet'teki araç kartında QR simgesi): ön cama yapıştırılan QR; okutan kişi uygulama olmadan bir web sayfası görür: başlık, plaka ve iki seçenek (Mesaj gönder · Hasar bildir). Mesaj doğrudan sohbet ekranında yazılır; sohbetin başındaki hazır mesaj rozetlerine dokunmak da mesajı gönderir. Hasar bildirimi fotoğraf + kısa notla gider ve sohbet olarak devam eder. Araç sahibi QR sayfasında neyin görüneceğini seçer (plaka, telefon), QR'ı duraklatır (1 saat / 8 saat / 1 gün / açana kadar), yazdırılabilir PDF etiketi paylaşır, okutma geçmişini görür, kod kaybolursa yeniler. Mesajlar sekmesinde **İşletmeler · Araç QR** anahtarı: QR konuşmaları canlı (WebSocket) sohbet; WhatsApp gibi tikler (gri çift tik iletildi, mavi görüldü), iki yönde "yazıyor…", araç QR ayarlarında kapatılabilen **Okundu bilgisi** (kapalıyken iki taraf da mavi tik görmez), arama, engelleme, arşiv ve silme; bildirim tıklanınca sohbet açılır. Sesli arama 2. aşamada | |
| **Yardım merkezi** ve **Sorun bildir** (Hesabım): sık sorulanlar; sorun türü (uygulama hatası, randevu, fiyat, hesap, işletme şikayeti, öneri, diğer) seçip yazma; önceki bildirimler ve ekibin yanıtı | Aynısı; türler arasında müşteri şikayeti ve onay rozeti |
| Randevu formunda isteğe bağlı **usta** seçimi | **Raporlar** sekmesi: her kartın sağ üstünde kendi dönemi (1H · 1A · 3A · 1Y); özet (önceki döneme göre), dağılım grafiği, hizmet, usta, müşteri, yoğun gün ve değerlendirme kartları |
| İşletme sayfasında yorumun altında **işletmenin cevabı** | **Değerlendirmeler**: yorumlara cevap yaz / düzenle |
| | **Talepler**: ad soyad ya da plaka ile arama; Bugün / Yarın / Bu hafta / tarih aralığı filtresi |
| | **Müşterilerim** (İşletmem → Yönetim): randevudan "Müşteri kartı" ile kaydet ya da elle ekle; telefon, plakalar, not ve randevu geçmişi |
| | **Ustalar** ve **Usta takvimi**: usta ekle/çıkar, günlük randevular usta sütunlarında, randevu detayında usta ata |

İlk açılışta "Hizmet almak istiyorum" ya da "Hizmet veriyorum" seçilir; işletme kaydı işletme bilgilerini de
alır. Backend'in atölye modülündeki yönetici ve personel hesapları ile yönetim paneli hesabı bu uygulamaya giremez.

## Çalıştırma

```bash
# Backend (yerel H2)
cd ../backend && mvn spring-boot:run -Dspring-boot.run.profiles=local

# Android (emülatör backend'e 10.0.2.2 üzerinden bağlanır)
./gradlew :composeApp:installDebug
```

iOS: `iosApp/iosApp.xcodeproj` Xcode ile açılır (paket kimliği `com.otoviser.app`). Simülatör `localhost:8080`'e
bağlanır; cihaz için `iosApp/iosApp/Info.plist` içine `ApiBaseUrl` eklenir.

## Yapı

```
composeApp/src/commonMain/kotlin/com/otoviser/app/
  core/            ağ, oturum, tema ve ortak bileşenler
  feature/auth     karşılama, giriş, müşteri ve işletme kaydı
  feature/home     Keşfet: hatırlatmalar, araçlar, duyurular
  feature/explore  Servisler (arama, filtre, liste/harita), işletme sayfası, randevu talebi formu
  feature/tag      Araç QR'ı: QR ekranı ve etiket, okutma geçmişi, QR gelen kutusu ve sohbet, canlı bağlantı (TagRealtime)
  core/map         OpenStreetMap haritası (mapcompose-mp 0.12.0, saf Compose; karolar tile.openstreetmap.org, bellekte önbellek)
  feature/bookings randevu kartı, randevularım, randevu detayı (iki rol ortak)
  feature/provider talepler, işletme profili, işletme formu
  feature/quotes   teklif iste formu, teklif listesi ve detayı (müşteri), teklif verme (işletme)
  feature/campaigns kampanya kartı, işletmenin kampanya listesi ve formu
  feature/vehicles araçlarım, araç formu (bakım aralığı), servis geçmişi
  feature/inbox    bildirimler, mesajlar
  feature/customers işletmenin müşteri listesi, müşteri kartı ve formu
  feature/report   işletme / değerlendirme bildirme diyaloğu
  feature/account  hesabım, şifre değiştir, hesabı sil
  feature/market   modeller, API istemcileri, fotoğraf bileşenleri
```

Uygulama ikonu henüz yok (iOS'ta boş görünür).

## Harita (OpenStreetMap)

- Kütüphane `ovh.plrapps:mapcompose-mp:0.12.0`: Kotlin 2.2.20 / Compose 1.9 ile uyumlu son sürüm (sonrakiler Kotlin 2.3+ ister).
  iOS'ta ek native kurulum gerekmez.
- Android için iki ayar `composeApp/build.gradle.kts` sonunda: kütüphanenin yalnızca iOS'ta kullandığı `skiko` Android'den çıkarılır;
  istediği `androidx.activity` 1.11 (AGP 8.9 gerektirir) AGP 8.7 ile derlenen 1.10.1'e sabitlenir. AGP yükseltilince ikincisi kaldırılabilir.
- Karolar `core/map/OsmMap.kt` içinde `tile.openstreetmap.org`'dan, `OtoViser/<sürüm>` User-Agent'ıyla alınır ve son 300 karo bellekte tutulur.
  OSM'in ücretsiz sunucusu yoğun ticari trafiğe uygun değildir; yayına çıkarken URL ücretli bir OSM karo sağlayıcısına
  (ör. MapTiler, Stadia) ya da kendi sunucumuza çevrilir. "© OpenStreetMap katkıcıları" yazısı lisans gereği haritada kalmalıdır.

## Araç QR'ı

Ön cama yapıştırılan araç QR'ı (sesli arama 2. aşamada gelecek).

- **Backend** `backend/.../tag`: `publictag` (herkese açık QR uçları ve `/t/{token}` sayfası), `message` (mesajlar,
  iki yönlü sohbet, engelleme, içerik denetimi, eski mesajları silen iş), `live` (WebSocket: sahip `/api/v1/ws/tag`,
  ziyaretçi `/api/v1/public/ws/conversations/{token}`), `qr` (QR görseli ve PDF etiket), `scan` (okutma geçmişi),
  `vehicle` (sahibin QR ayarları). Tablolar `tag_*` önekli (V23); araç alanları `customer_vehicles` tablosunda.
- **Ziyaretçi sayfası** `src/main/resources/static/tag.html`. Ayarlar `app.tag.*` (`APP_PUBLIC_BASE_URL` QR bağlantılarının
  adresi; telefonla denemek için Mac'in ağ adresi verilmeli, ör. `http://192.168.1.30:8080`).
- **Uygulama** HTTP 101 (WebSocket el sıkışması) hata sayılmaz; canlı bağlantı yalnızca müşteri girişinde açılır.

## Logo, ikon ve açılış ekranı

- Logo kaynağı: mor araç/onay işareti. Uygulama ikonu Android'de uyarlanabilir ikon (`res/drawable-nodpi/ic_launcher_logo.png`, beyaz zemin),
  iOS'ta `iosApp/iosApp/Assets.xcassets/AppIcon.appiconset` (1024 px). Play Store için 512 px ikon: `store/play-icon-512.png`.
- Açılış: sistem ekranı (Android 12+ `values-v31/themes.xml`, iOS `UILaunchScreen` → `LaunchLogo`) beyaz zeminde logoyu gösterir;
  ardından uygulamanın kendi ekranı (`core/ui/Splash.kt`) aynı yerde logoyu ve altında "OtoViser" yazısını ~1,2 sn gösterip kaybolur.
- iOS projesi `project.yml`'den üretilir; yeni varlık eklenince `cd iosApp && xcodegen generate`.
