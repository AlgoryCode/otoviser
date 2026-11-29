export type Role = "ADMIN" | "STAFF" | "CUSTOMER" | "PROVIDER" | "PLATFORM_ADMIN";
export type Verification = "NONE" | "PENDING" | "VERIFIED" | "REJECTED";
export type ReportStatus = "OPEN" | "RESOLVED" | "DISMISSED";
export type ReportReason = "FAKE_BUSINESS" | "WRONG_INFO" | "FRAUD" | "INAPPROPRIATE" | "SPAM" | "OTHER";

export interface User {
  id: number;
  email: string;
  fullName: string;
  role: Role;
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  user: User;
}

export interface Stats {
  customers: number;
  providers: number;
  activeBusinesses: number;
  pendingVerifications: number;
  verifiedBusinesses: number;
  openReports: number;
  bookingsLast30Days: number;
  openSupportTickets: number;
}

export type SupportTopic = "APP_BUG" | "BOOKING" | "PRICE" | "ACCOUNT" | "BUSINESS_COMPLAINT" | "CUSTOMER_COMPLAINT"
  | "VERIFICATION" | "SUGGESTION" | "OTHER";
export type SupportStatus = "OPEN" | "RESOLVED";

/** A "Sorun bildir" message from the app. */
export interface SupportTicket {
  id: number;
  topic: SupportTopic;
  message: string;
  status: SupportStatus;
  adminNote: string | null;
  platform: string | null;
  appVersion: string | null;
  userId: number | null;
  userName: string | null;
  userEmail: string | null;
  userRole: "CUSTOMER" | "PROVIDER" | null;
  createdAt: string;
  resolvedAt: string | null;
}

export interface Person {
  id: number;
  fullName: string;
  email: string;
  phone: string | null;
  role: Role;
  active: boolean;
  deleted: boolean;
}

export interface Business {
  id: number;
  name: string;
  description: string | null;
  phone: string;
  city: string;
  district: string;
  address: string;
  categories: string[];
  active: boolean;
  photoVersion: string | null;
  ratingAverage: number | null;
  ratingCount: number;
  verified: boolean;
  verification: Verification;
  verificationNote: string | null;
  suspendedReason: string | null;
  /** VKN (10 digits) or TCKN (11) given with the badge application. */
  taxNumber: string | null;
  taxOffice: string | null;
  hasDocument: boolean | null;
}

export interface AdminBusiness {
  business: Business;
  owner: Person;
  documentContentType: string | null;
  documentUploadedAt: string | null;
  verifiedAt: string | null;
  openReports: number;
  createdAt: string;
}

export interface BusinessRef {
  id: number;
  name: string;
  city: string;
  active: boolean;
}

export interface AdminReview {
  id: number;
  rating: number;
  comment: string | null;
  customerName: string;
  customerId: number;
  hidden: boolean;
  createdAt: string;
}

export interface AdminReport {
  id: number;
  target: "BUSINESS" | "REVIEW";
  reason: ReportReason;
  description: string | null;
  status: ReportStatus;
  adminNote: string | null;
  createdAt: string;
  resolvedAt: string | null;
  reporter: Person;
  business: BusinessRef;
  review: AdminReview | null;
}

export interface AdminUser {
  person: Person;
  createdAt: string;
  business: BusinessRef | null;
}
