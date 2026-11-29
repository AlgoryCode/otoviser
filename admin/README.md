# OtoViser — yönetim paneli

OtoViser ekibinin kullandığı web paneli: vergi levhası onayı (onaylı işletme rozeti), şikayetler, işletmeyi
yayından kaldırma, değerlendirme gizleme ve kullanıcı engelleme. Vite + React + TypeScript; yalnızca
`PLATFORM_ADMIN` hesabıyla girilir.

## Çalıştırma

```bash
npm install
npm run dev          # yerel backend: http://localhost:8080  → http://localhost:5174
npm run dev:stage    # .env.stage içindeki API_TARGET
npm run dev:prod     # .env.prod içindeki API_TARGET
```

Panel her isteği kendi adresindeki `/api/...` yoluna atar; Vite geliştirme sunucusu bunu seçilen ortamın backend'ine
iletir. Bu yüzden backend'de CORS ayarı gerekmez. Ortam adresleri:

| Dosya | Ortam |
|---|---|
| `.env.development` | yerel (`http://localhost:8080`) |
| `.env.stage` | stage — `API_TARGET` boş, adres yazılmalı |
| `.env.prod` | canlı — `API_TARGET` boş, adres yazılmalı |

Sol alttaki etiket hangi ortama bağlı olunduğunu gösterir (yerel yeşil, stage turuncu, prod kırmızı). Oturum her
ortam için ayrı saklanır.

## Yönetici hesabı

Kayıt ekranı yoktur. Backend açılırken şu ortam değişkenleri verilirse ve e-posta henüz kullanılmıyorsa hesap
oluşturulur; sonradan şifre panelden ("Şifre") değiştirilir:

```bash
PLATFORM_ADMIN_EMAIL=yonetim@ornek.com PLATFORM_ADMIN_PASSWORD='...' mvn spring-boot:run -Dspring-boot.run.profiles=local
```

## Ekranlar

- **Genel bakış:** onay bekleyen belge, açık şikayet, yayındaki/onaylı işletme, müşteri ve işletme sayıları.
- **İşletmeler:** durum sekmeleri (onay bekleyen, onaylı, reddedilen, belgesiz) ve arama. Detayda belge önizlemesi
  (resim ya da PDF), Onayla / Reddet (neden zorunlu), Yayından kaldır / Yeniden yayına al, şikayetler ve
  değerlendirmeler (gizle / göster).
- **Şikayetler:** açık, çözülen, geçersiz. Değerlendirmeyi gizle, işletmeyi kaldır, Çözüldü ya da Geçersiz
  (iç not ile).
- **Kullanıcılar:** müşteri ve işletme hesapları, engelle / engeli kaldır. Silinmiş hesaplar soluk görünür.
