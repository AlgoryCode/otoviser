import type { ReportReason, ReportStatus, Verification } from "./types";

export const verificationLabel: Record<Verification, string> = {
  NONE: "Belge yok",
  PENDING: "Onay bekliyor",
  VERIFIED: "Onaylı",
  REJECTED: "Reddedildi",
};

export const verificationTone: Record<Verification, string> = {
  NONE: "gray",
  PENDING: "amber",
  VERIFIED: "green",
  REJECTED: "red",
};

export const reasonLabel: Record<ReportReason, string> = {
  FAKE_BUSINESS: "Sahte işletme",
  WRONG_INFO: "Yanlış bilgi",
  FRAUD: "Dolandırıcılık",
  INAPPROPRIATE: "Uygunsuz içerik",
  SPAM: "Spam",
  OTHER: "Diğer",
};

export const reportStatusLabel: Record<ReportStatus, string> = {
  OPEN: "Açık",
  RESOLVED: "Çözüldü",
  DISMISSED: "Geçersiz",
};

export const categoryLabel: Record<string, string> = {
  REPAIR: "Onarım",
  INSPECTION: "Muayene",
  MAINTENANCE: "Bakım",
  MOBILE_WASH: "Mobil yıkama",
  TYRE_BATTERY: "Lastik / akü",
  ROADSIDE: "Yol yardım",
};

export function formatDate(value: string | null | undefined): string {
  if (!value) return "—";
  return new Date(value).toLocaleString("tr-TR", { dateStyle: "medium", timeStyle: "short" });
}

export const supportTopicLabel: Record<import("./types").SupportTopic, string> = {
  APP_BUG: "Uygulama hatası",
  BOOKING: "Randevu sorunu",
  PRICE: "Fiyat ya da ödeme",
  ACCOUNT: "Hesap ve giriş",
  BUSINESS_COMPLAINT: "İşletme şikayeti",
  CUSTOMER_COMPLAINT: "Müşteri şikayeti",
  VERIFICATION: "Onay rozeti",
  SUGGESTION: "Öneri",
  OTHER: "Diğer",
};
