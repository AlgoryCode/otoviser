# OtoViser — backend

Spring Boot 4, Java 21, PostgreSQL (yerelde H2), Flyway, JWT. Paket: `com.otoviser.backend`.
OtoViser mobil uygulamasına (`../app`), yönetim paneline (`../admin`) ve araç QR sayfasına hizmet verir.
İçinde servis içi yönetim için atölye modülü de vardır (iş emirleri, personel, izin, finans).

## Çalıştırma

```bash
# Kurulum gerektirmeyen H2 veritabanıyla (./data altında)
mvn spring-boot:run -Dspring-boot.run.profiles=local
mvn test
```

Fotoğraflar `images.algorycode.com` arkasındaki ortak SeaweedFS'e, OtoViser'ın kendi bucket'ına
(`otoviser-photos`) yazılır; bucket ilk yüklemede açılır. Anahtarlar git'e girmeyen `.env` dosyasında durur
(örnek: `.env.example`); canlıda aynı adlar (`STORAGE_S3_ENDPOINT`, `STORAGE_ACCESS_KEY`, `STORAGE_SECRET_KEY`,
`STORAGE_BUCKET`) ortam değişkeni olarak verilir. S3 bilgileri yoksa yerel bir SeaweedFS Filer'ı
(`STORAGE_FILER_URL`, varsayılan `http://localhost:8888`) kullanılır.

Üretimde `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` ve `JWT_SECRET` (base64, en az 256 bit) verilmelidir; mail için
`MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`; bildirim için `FIREBASE_CREDENTIALS_JSON`.
Canlı: `https://prod.api.otoviser.com` (Coolify, imaj `ghcr.io/algorycode/otoviser-backend`, `main`'e her push'ta
`.github/workflows/backend-image.yml` derler).

## Atölye modülü

### İlk kurulum ve roller

Veritabanı boşken uygulama giriş ekranında **İlk kurulum** formunu gösterir; burada açılan hesap **Yönetici** olur.
Sonrasında açık kayıt kapanır, personel hesaplarını yönetici *Hesabım → Personel* ekranından açar.

| | Yönetici | Personel |
|---|---|---|
| Araç ve iş emri kaydı, durum güncelleme | ✓ | ✓ |
| Ödeme alma (gelire yazılır), araç / iş emri silme | ✓ | |
| İzin talebi | ✓ (doğrudan onaylı) | ✓ (onaya düşer) |
| İzin onaylama / reddetme | ✓ | |
| Randevu talebi oluşturma | ✓ (doğrudan onaylı) | ✓ (onaya düşer) |
| Randevu onaylama, silme | ✓ | |
| Finans (gelir-gider, aylık grafik) | ✓ | |
| Personel hesapları | ✓ | |

Yetkiler backend'de `@PreAuthorize` ile uygulanır; mobil uygulama yalnızca yetkisi olmayan ekranları gizler.

### Modüller

- **Servis (iş emirleri):** Kabul edildi → İşlemde → Teslime hazır → Teslim edildi akışı, parça ve işçilik
  kalemleri, usta ataması, kilometre. Aracın servis geçmişi araç detayında listelenir.
- **Araç durumu:** aracın döndürülüp yakınlaştırılabilen 3D modeli (Android'de SceneView/Filament, iOS'ta SceneKit).
  Her kalem isteğe bağlı olarak bir parçaya (kaporta, cam, tekerlek ya da mekanik grup) ve bir işleme (değişen,
  boyalı, lokal boyalı, onarım, bakım) bağlanır; kaydı olan parçanın üstünde o işlemin renginde bir nokta durur,
  parçaya dokununca geçmişi açılır. Dokunulan parça, modelin üzerindeki noktadan ortak kodda hesaplanır.
  Model: Grab3D "Sedan" (CC0), `composeApp/src/commonMain/composeResources/files/` altında GLB ve USDZ olarak.
- **İşaretler ve fotoğraflar:** modelde bir noktaya basılı tutunca oraya hasar ya da not işareti konur (çizik,
  göçük, taş izi, kırık, pas, not), isteğe bağlı bir iş emrine bağlanır ve en fazla 6 fotoğraf eklenir. Fotoğraflar
  cihazda 1600 piksele küçültülür ve SeaweedFS'te `otoviser-photos` bucket'ında tutulur (qr-service'le aynı
  SeaweedFS, ayrı bucket). Dosyalar herkese açık adres yerine giriş gerektiren API üzerinden gösterilir. İşareti
  ekleyen personel ya da yönetici düzenleyip silebilir.
- **QR etiketi:** araç detayından aracın QR kodu gösterilir (`otoviser://vehicle/<plaka>`). Araçlar
  ekranındaki tarama butonu etiketi kamerayla okur ya da plakayla aracı doğrudan açar.
- **Ödeme:** iş emrinde "ödeme alındı" denince toplam tutar *Servis geliri* olarak finansa yazılır; kalemler
  sonradan değişirse gelir tutarı da güncellenir. Bu kayıtlar finans ekranından değil iş emrinden yönetilir.
- **Randevular:** araç muayenesi, muayene öncesi kontrol, bakım ve onarım randevuları. Gün 09:00–18:00 arası
  30 dakikalık saatlere bölünür ve her saate en fazla 2 araç alınır (`APPOINTMENT_*` ortam değişkenleriyle
  değiştirilebilir). Pazar kapalıdır. Personelin açtığı randevu *Onay bekliyor* olarak düşer ve yöneticinin
  onayıyla kesinleşir; yöneticinin açtığı randevu doğrudan onaylıdır. Kayıtlı olmayan bir araç için de randevu
  alınabilir; plaka sonradan kaydedilen araçla otomatik eşleşir. Araç geldiğinde "İş emri aç" ile randevudan iş
  emri açılır ve randevu tamamlanır. Bugünkü randevular özet ekranında görünür.
- **İzinler:** aylık ekip takvimi (onay bekleyenler soluk gösterilir), yıllık izin bakiyesi, çakışma ve bakiye
  kontrolü. İzin günleri Pazar hariç sayılır (Pazartesi–Cumartesi çalışan servis).
- **Finans:** yıllık gelir/gider, aylık grafik, kategori dağılımı, ay bazında hareket listesi.

## API özeti

```
GET  /api/v1/auth/setup-status          POST /api/v1/auth/{register|login|refresh|logout}
GET  /api/v1/dashboard                  GET/PUT /api/v1/me, /api/v1/staff[/{id}]
CRUD /api/v1/vehicles[/{id}]            GET  /api/v1/vehicles/{id}/work-orders
GET  /api/v1/vehicles/by-plate/{plate}
GET/POST /api/v1/vehicles/{id}/marks    PUT/DELETE /api/v1/vehicle-marks/{id}
POST /api/v1/vehicle-marks/{id}/photos  GET/DELETE /api/v1/vehicle-mark-photos/{id}
CRUD /api/v1/work-orders[/{id}]         PUT  /api/v1/work-orders/{id}/status
POST/DELETE /api/v1/work-orders/{id}/payment
GET  /api/v1/appointments[?from&to&status]   GET /api/v1/appointments/slots?date=
CRUD /api/v1/appointments[/{id}]        PUT  /api/v1/appointments/{id}/status
POST /api/v1/appointments/{id}/work-order
GET  /api/v1/leaves/{mine|balance|calendar}   POST /api/v1/leaves, /{id}/approve, /{id}/reject
GET  /api/v1/finance/summary            CRUD /api/v1/finance/transactions[/{id}]
```

```
# OtoViser
POST /api/v1/auth/register/{customer|provider}
GET  /api/v1/market/businesses[?category*&city&q]     GET /api/v1/market/businesses/{id}[/slots?date=|/photo?v=]
POST/GET /api/v1/market/bookings                      PUT /api/v1/market/bookings/{id}/cancel
GET/PUT  /api/v1/provider/business                    PUT/DELETE /api/v1/provider/business/photo
GET  /api/v1/provider/bookings[?status]
PUT  /api/v1/provider/bookings/{id}/status
GET  /api/v1/market/businesses/{id}/reviews          POST /api/v1/market/bookings/{id}/review
PUT/DELETE /api/v1/market/favorites/{businessId}       (?favorites=true ile yalnızca favoriler)
CRUD /api/v1/market/vehicles[/{id}]
GET  /api/v1/inbox/notifications[/unread-count]       PUT /api/v1/inbox/notifications/read-all
GET/POST /api/v1/inbox/bookings/{id}/messages
GET  /api/v1/inbox/conversations[/unread-count]
PUT  /api/v1/provider/business/document               POST /api/v1/reports
GET  /api/v1/provider/reports?period=WEEK|MONTH|QUARTER|YEAR&offset=  GET /api/v1/provider/reviews, PUT /api/v1/provider/reviews/{id}/reply
CRUD /api/v1/provider/staff[/{id}] (+ /{id}/restore)  GET /api/v1/provider/calendar?date=
GET  /api/v1/provider/bookings[?status&q&from&to]     (q: müşteri adı ya da plaka)
CRUD /api/v1/provider/customers[/{id}][?q]            POST /api/v1/provider/bookings/{id}/save-customer
PUT  /api/v1/provider/bookings/{id}/staff             GET /api/v1/market/businesses/{id}/staff (slots?staffId=)
POST /api/v1/auth/account/delete

# OtoViser yönetim paneli (PLATFORM_ADMIN)
GET  /api/v1/admin/stats
GET  /api/v1/admin/businesses[?verification&q]        GET /api/v1/admin/businesses/{id}[/document|/photo|/reviews|/reports]
PUT  /api/v1/admin/businesses/{id}/verification       PUT /api/v1/admin/businesses/{id}/suspension
PUT  /api/v1/admin/reviews/{id}/hidden
GET  /api/v1/admin/reports[?status]                   PUT /api/v1/admin/reports/{id}
GET  /api/v1/admin/users[?role&q]                     PUT /api/v1/admin/users/{id}/active
```

Testler: `mvn test`.

## OtoViser (pazar yeri)

Aynı backend iki yeni rol taşır: **CUSTOMER** (araç sahibi) ve **PROVIDER** (işletme sahibi). İkisi de kendi
kendine kaydolur; servisin kendi hesapları (ADMIN, STAFF) ile karışmaz. Yetkiler yol bazında ayrılır:
`/api/v1/market/**` müşteriye (işletme listeleme sağlayıcıya da açık), `/api/v1/provider/**` işletmeye ait;
diğer bütün `/api/v1/**` yolları yalnızca ADMIN ve STAFF içindir. Müşteri ve sağlayıcılar personel listesinde
görünmez, personel ekranından da açılamaz.

- **İşletme:** sağlayıcı kaydında işletme de açılır (`businesses`, hizmet alanları `business_categories`).
  Aramada `category` tekrarlanabilir (`?category=REPAIR&category=MAINTENANCE`): seçilenlerden en az birini veren işletmeler gelir.
  Diğer parametreler: `openNow`, `verified`, `minPrice`/`maxPrice` (seçili hizmetlerin fiyat aralığıyla kesişen; fiyatı
  olmayan işletme elenir), `sort=NAME|RATING|PRICE|DISTANCE` ve `desc=true` (ters yön: Z→A, en yüksek puan, en pahalı, en uzak; puanı, fiyatı ya da konumu olmayanlar her iki yönde de sonda), `lat`/`lng` (müşterinin konumu; yanıtta `distanceKm`).
  İşletme konumu `PUT|DELETE /provider/business/location {latitude, longitude}` ile işaretlenir (V20).
- **Onay başvurusu vergi numarasıyla (V21):** `PUT /provider/business/tax-number {taxNumber, taxOffice}`; VKN (10 hane)
  ya da TCKN (11 hane) kontrol haneleri sunucuda doğrulanır (`TAX_NUMBER_INVALID`), başvuru `PENDING` olur. Levha
  yüklemek isteğe bağlıdır. Numara ve daire yalnızca sahibe ve admin paneline döner (`taxNumber`, `taxOffice`, `hasDocument`).
- **Mesaj araması:** `GET /inbox/conversations?q=` karşı tarafın adı, plaka (boşluksuz) ya da herhangi bir mesajın
  içeriğiyle (Türkçe büyük-küçük harf kurallarıyla) arar; mesajla eşleşen satırda `match` alanı o mesajın kelime çevresinden
  kısaltılmış hâlini taşır. Sohbet içi arama uygulamada, yüklü mesajlar üzerinde yapılır.
- **Sorun bildir (V22):** `POST /api/v1/support {topic, message, platform, appVersion}` (müşteri ve işletme; saatte en
  fazla 5), `GET /api/v1/support` kendi bildirimleri ve yanıtları. Admin: `GET /admin/support[?status]`,
  `PUT /admin/support/{id}/resolve {answer}` kapatır ve kullanıcıya bildirim gönderir; panelde "Destek" sayfası.
- **"Nasıldı?" hatırlatması (V20):** `ReminderJob` 15 dakikada bir çalışır; tamamlanmasının üzerinden 3 saat geçmiş ve
  değerlendirilmemiş randevular için 09:00–21:00 arasında bir kez `REVIEW_REMINDER` bildirimi gönderir. V20'den önce
  tamamlanmış randevulara gönderilmez.
  İşletmenin UUID'si sahibinin `business_uuid`'si ile aynıdır. Saat başına alınacak araç sayısı işletmeye özeldir.
  Kapak fotoğrafı fotoğraf bucket'ında `businesses/<uuid>/` altında durur; yanıttaki `photoVersion` her yüklemede değişir.
- **Hizmet alanları:** Oto tamir, Muayene hazırlığı, Periyodik bakım (1. aşama); Seyyar oto yıkama, Lastik ve
  akü (2. aşama); Yol yardım ve çekici (3. aşama).
- **Randevu talebi (`bookings`):** müşteri işletme, hizmet, gün, saat ve plaka seçer → *Onay bekliyor*.
  İşletme *Onaylandı* ya da *Reddedildi* yapar; onaylı randevu *Tamamlandı* ya da *İptal edildi* olur. Müşteri
  açık randevusunu başlamadan iptal edebilir. Saatler servisin randevularıyla aynı takvimi kullanır
  (`SlotCalendar`: Pazartesi–Cumartesi, 09:00–18:00, 30 dk); aynı plaka aynı işletmeye aynı gün iki kez
  yazılamaz.
- **Arama:** il ve ad/ilçe filtresi Türkçe büyük-küçük harf kurallarıyla bellekte yapılır; işletme sayısı
  büyüdüğünde veritabanına taşınmalıdır.

- **Çalışma saatleri ve fiyatlar:** her işletmenin açılış/kapanış saati, haftalık kapalı günleri ve hizmet
  başına fiyatı (tek fiyat ya da aralık) vardır; boş saatler bu saatlere göre çıkar, listede "Açık/Kapalı" yazar.
- **Puan ve yorum:** tamamlanan randevu bir kez 1–5 yıldızla değerlendirilir; işletmede ortalama ve sayı görünür,
  yorumlarda müşterinin adı kısaltılır ("Zeynep K.").
- **Favoriler, Araçlarım:** müşteri işletmeleri kaydeder; araçlarını (plaka, model, km, muayene tarihi) bir kez
  girer, randevu formunda seçer.
- **Mesajlar:** randevunun iki tarafı arasında yazışma (`booking_messages`). Her iki rolün de "Mesajlar" sekmesinde
  konuşmalar son mesaja göre sıralanır; okunmamışlar `conversation_reads` ile sayılır ve sekmede rozet olarak görünür.
- **Bildirimler (uygulama içi):** yeni talep, onay/ret/iptal/tamamlanma, yeni mesaj ve yeni değerlendirme
  anında yazılır; `ReminderJob` saatte bir randevudan bir gün önce ve muayeneden 30 gün önce hatırlatma bırakır.
  Aynı bildirim Firebase Cloud Messaging ile telefona da gönderilir (`common/push`): uygulama girişte cihaz
  token'ını `PUT /api/v1/inbox/devices` ile kaydeder, çıkışta siler. Backend'in gönderebilmesi için Firebase
  konsolu → Proje ayarları → Hizmet hesapları'ndan indirilen anahtar dosyasının yolu `FIREBASE_CREDENTIALS_FILE` ya da
  içeriği `FIREBASE_CREDENTIALS_JSON` ortam değişkeniyle verilir; verilmezse bildirimler yalnızca uygulama içinde kalır. Android yapılandırması
  `app/composeApp/google-services.json` (Firebase projesi `carviser-80e04`); iOS için henüz APNs anahtarı yok.
- **Teklif iste (`quote_requests`, `quote_offers`):** müşteri hizmet, il, plaka ve sorunu yazar (en fazla 4
  fotoğraf); o ilde bu hizmeti veren işletmelere bildirim gider. İşletme istek açıkken teklifini (tek fiyat ya da
  aralık + not) verir ya da günceller. Müşteri birini seçince istek kapanır, diğer teklifler *Seçilmedi* olur ve
  randevu formu teklif bilgileriyle açılır.
- **Fotoğraflar (`market_photos`):** randevuya ve teklif isteğine en fazla 4'er fotoğraf; yalnızca iki taraf
  (teklifte yanıt verebilecek işletmeler) görebilir, `GET /api/v1/inbox/.../photos/{id}` ile okunur.
- **Bakım ve servis geçmişi:** araçta son bakım tarihi/km ve aralık (varsayılan 15.000 km ya da 12 ay) tutulur;
  tamamlanan *Periyodik bakım* randevusu bunları kendiliğinden günceller. `ReminderJob` bakım tarihine 30 gün ya da
  1.000 km kala bir kez hatırlatır. `GET /api/v1/market/vehicles/{id}/history` aracın tamamlanan servislerini verir.
- **Kampanyalar (`campaigns`):** işletme başlık, açıklama, hizmet, indirim yüzdesi ve tarih aralığı (en fazla 92 gün)
  girer; süresi süren kampanyalar uygulamanın Fırsatlar sekmesinde (seçili ile göre) ve işletme sayfasında görünür.
  İsteğe bağlı görsel (V19): `PUT|DELETE /provider/campaigns/{id}/photo` (JPEG/PNG/WebP), gösterim
  `GET /market/businesses/{b}/campaigns/{id}/photo?v=photoVersion` (müşteri ve işletme). Kampanya ya da işletme
  silinince dosya da silinir.
  Kartın butonunu işletme seçer (`action`: `BOOK` "Randevu al", `CALL` "Hemen ara", `NONE`; V17, varsayılan `BOOK`);
  yanıtta arama için `businessPhone` gelir. Randevu `campaignId` ile alınabilir (kampanya kartındaki "Randevu al"): kampanya o işletmenin olmalı, randevu günü
  kampanya tarihleri içinde ve hizmet kampanyanınkiyle aynı olmalı (`CAMPAIGN_NOT_APPLICABLE`). Kampanya adı ve indirimi
  randevuya kopyalanır (V16); kampanya silinse de randevuda kalır. `GET /provider/reports` içindeki `campaigns`
  kampanya başına randevu, tamamlanan, ilk kez kampanyayla gelen müşteri ve indirim düşülmüş tahmini ciroyu verir.
- **Kampanya bildirimleri (V18):** `CampaignNotificationJob` 09:00–21:00 arası 15 dakikada bir, başlamış ve henüz
  duyurulmamış kampanyaları gönderir. Alıcılar: işletmeyi favorilere ekleyenler, orada işi tamamlananlar ve işletmenin
  Müşterilerim listesindeki hesaplar. Yalnızca `campaign_consent = true` olan müşterilere, sessize almadıkları
  işletmeden, işletme başına haftada en fazla 1 ve günde toplam en fazla 2 bildirim gider (sınıra takılan o kampanyayı
  almaz). Bildirim ve push `campaignId` taşır. Uçlar: `GET /market/campaigns/{id}` (detay + işletme anahtarı + izin),
  `PUT /market/businesses/{id}/campaign-notifications {enabled}`, `GET|PUT /market/campaign-consent`. İşletme
  `GET /provider/campaigns` içinde `notifiedCount` görür. Hesap silinince izin ve sessize almalar silinir.

- **Onaylı işletme rozeti:** işletme vergi levhasını (JPEG/PNG/WebP ya da PDF) `PUT /api/v1/provider/business/document`
  ile yükler → *İnceleniyor*. Yönetim panelinde onaylanınca `verified` olur ve kartta mavi rozet çıkar; reddedilirse
  neden işletmeye bildirim olarak gider. Yeni belge yüklemek incelemeyi baştan başlatır.
- **Şikayet / bildir (`reports`):** müşteri ve işletme, bir işletmeyi ya da bir değerlendirmeyi nedeniyle bildirir;
  aynı kişi aynı şeyi açıkken ikinci kez bildiremez. Panelde değerlendirme gizlenir (`reviews.hidden`, puana
  sayılmaz) ya da işletme yayından kaldırılır (`suspended_reason`); ilgili açık şikayetler kendiliğinden kapanır
  ve bildirene "Bildiriminiz incelendi" bildirimi gider.
- **Hesap silme (KVKK, mağaza kuralı):** `POST /api/v1/auth/account/delete` şifreyle onaylanır. Ad, e-posta,
  telefon ve şifre silinir (`users.deleted_at`), araçlar, favoriler, bildirimler ve cihazlar kaldırılır, açık
  randevu ve teklif istekleri iptal edilir. İşletme sahibinde işletme yayından kalkar, kampanyalar, kapak ve belge
  silinir. Geçmiş randevular karşı tarafta isimsiz kalır; e-posta yeniden kayda açılır.
- **Yönetim paneli (`admin/`):** **PLATFORM_ADMIN** rolü yalnızca `/api/v1/admin/**` yollarına girer; servisin
  ADMIN hesabından ayrıdır. Hesap kayıtla açılmaz, backend açılışta `PLATFORM_ADMIN_EMAIL` ve
  `PLATFORM_ADMIN_PASSWORD` verilmişse ve o e-posta boşsa oluşturulur. Panel kullanıcıyı engelleyebilir (girişi
  ve oturumları kapanır); çalıştırma için [`admin/README.md`](admin/README.md).

- **İşletme raporları:** `GET /api/v1/provider/reports` seçilen dönemin (hafta, ay, son 3 ay, yıl; `offset` ile
  geçmiş dönemler) raporunu verir: randevu, tamamlanan, iptal/ret ve tahmini ciro (önceki dönemle birlikte),
  grafik dilimleri (hafta → gün, ay → 7 günlük dilim, 3 ay ve yıl → ay), hizmet raporu (randevu, oran, ciro), usta
  raporu (atanmamış işler dahil), yeni ve tekrar gelen müşteriler, yoğun günler, puan dağılımı ve o dönemin
  işlerine gelen yorumlar. Ciro, tamamlanan işin hizmet fiyatından tahmin edilir (aralıksa ortası); fiyatı
  olmayan işler katılmaz ve sayısı ayrıca döner.
- **Talep arama:** `GET /api/v1/provider/bookings` müşteri adına (Türkçe büyük-küçük harf kurallarıyla) ya da plakaya
  (boşluklar yok sayılır) göre arar, `from`/`to` ile randevu gününü sınırlar.
- **Müşterilerim (`business_customers`):** işletme müşterisini randevudan kaydeder (OtoViser hesabına bağlı, plaka
  randevudan gelir; aynı hesap ikinci kez kaydedilmez) ya da hesabı olmayan müşteriyi elle ekler (ad, telefon,
  plakalar, araç, not). Müşterinin geçmişi, işletmedeki hesabına ya da plakalarından birine ait bütün randevulardır.
  Kayıt işletmenin kendi kopyasıdır; müşteri hesabını silse de işletmenin listesinde kalır.
- **Yorumlara cevap:** işletme her değerlendirmeye herkese açık bir cevap yazar, düzenler ya da boş göndererek
  kaldırır (`reviews.reply`); ilk cevapta müşteriye bildirim gider. Cevap işletme sayfasında yorumun altında görünür.
- **Usta takvimi (`business_staff`, `bookings.staff_id`):** işletme ustalarını ekler. En az bir aktif usta varsa saat
  kapasitesi aktif usta sayısıdır (yoksa işletmenin kendi `slotCapacity` değeri). Müşteri randevu alırken isterse
  usta seçer; boş saatler o ustaya göre gelir. İşletme açık randevuyu bir ustaya atar ya da kaldırır; aynı usta aynı
  saatte iki işe atanamaz (`STAFF_BUSY`). Çıkarılan ustanın ileri tarihli randevuları atanmamışa döner.
  `GET /api/v1/provider/calendar?date=` günün saatlerini, ustalarını ve randevularını verir.

OtoViser randevu talepleri atölye modülünün `appointments` tablosundan ayrıdır; iki takvim birleşmez.
- **Araç QR'ı (V23):** müşterinin her aracı için rastgele bir QR kodu (`customer_vehicles.qr_token`, ilk kullanımda üretilir).
  Herkese açık, hesap gerektirmeyen ve dakikada 30 istekle sınırlı uçlar: `GET /api/v1/public/tags/{qr}` (okutmayı sayar,
  sahibin seçtiği bilgileri döner), `POST .../messages`, `.../call-requests`, `.../damage-reports` (fotoğraflı),
  ziyaretçi sohbeti `/api/v1/public/conversations/{token}` ve sayfa `/t/{qr}`. Sahip (müşteri) uçları `/api/v1/tag/**`:
  araç QR ayarları, duraklatma, kod yenileme, PNG ve PDF etiket, okutma geçmişi, mesajlar (okundu, arşiv, cevap, fotoğraf,
  silme) ve numara engelleme. Engelli numaraların mesajları gönderen fark etmeden düşürülür; kaba kelimeler reddedilir;
  mesajlar 90 gün sonra silinir. Yeni mesaj ve ziyaretçi cevabı WebSocket'le anında, uygulama kapalıysa push
  (`tagMessageId`) ile gelir.
