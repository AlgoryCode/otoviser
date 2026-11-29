# OtoViser

Araç sahiplerinin oto servis bulup teklif aldığı ve randevu oluşturduğu, işletmelerin talepleri, ustalarını,
kampanyalarını ve raporlarını yönettiği uygulama. Tek uygulama: açılışta "Hizmet almak istiyorum" ya da
"Hizmet vermek istiyorum" seçilir.

| Klasör | Ne | Teknoloji |
|---|---|---|
| [`app/`](app) | Mobil uygulama (Android, iOS) | Kotlin Multiplatform, Compose Multiplatform, Ktor |
| [`backend/`](backend) | API | Spring Boot 4, Java 21, PostgreSQL / H2, Flyway, JWT |
| [`web/`](web) | otoviser.com tanıtım sitesi, gizlilik / hesap silme / koşullar | Next.js |
| [`admin/`](admin) | Yönetim paneli (işletme onayı, şikayetler, kullanıcılar) | Vite, React |

## Yerelde çalıştırma

```bash
cd backend && mvn spring-boot:run -Dspring-boot.run.profiles=local   # H2, localhost:8080
cd app && ./gradlew :composeApp:installDebug                          # emülatör 10.0.2.2:8080'e bağlanır
cd web && npm install && npm run dev
cd admin && npm install && npm run dev
```

## Canlı

- API: `https://prod.api.otoviser.com` — Coolify, imaj `ghcr.io/algorycode/otoviser-backend`.
  `backend/` değişip `main`'e push edilince `.github/workflows/backend-image.yml` imajı derler; deploy Coolify'dan.
- Web: Vercel, Root Directory `web`.
- Mobil: Google Play, paket `com.otoviser.app`. Mağaza metinleri, form cevapları ve görseller `app/store/`.

Git'e girmeyenler: `backend/.env`, `app/keystore.properties` (Play upload anahtarı `~/.otoviser/`),
`demo-accounts.local.md`.
