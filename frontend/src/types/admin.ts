export type Role = "SUPER_ADMIN" | "LAWYER" | "LEGAL_ASSISTANT" | "CONTENT_CREATOR";

export interface AuthUser {
  id: string;
  email: string;
  fullName: string;
  roleId: Role;
  isActive: boolean;
  createdAt: string;
  twoFactorEnabled: boolean;
}

export interface TokenResponse {
  accessToken: string;
  expiresIn: number;
  user: AuthUser;
}

export interface UserSummary {
  id: string;
  fullName: string;
  roleId: Role;
}

export type LeadStatus = "NEW" | "CONTACTED" | "QUALIFIED" | "CONVERTED" | "LOST";
export type LeadSource = "WEBSITE" | "ZALO" | "FACEBOOK" | "HOTLINE" | "REFERRAL";
export type AppointmentType = "ONLINE" | "OFFLINE" | "PHONE_CALL";
export type AppointmentStatus = "PENDING" | "CONFIRMED" | "COMPLETED" | "CANCELED";
export type CaseStatus = "OPEN" | "IN_PROGRESS" | "ON_HOLD" | "CLOSED";

export interface Lead {
  id: string;
  referenceCode: string;
  fullName: string;
  email: string | null;
  phone: string | null;
  issueDescription: string;
  practiceArea: string | null;
  preferredType: AppointmentType | null;
  urgency: "NORMAL" | "HIGH" | "EMERGENCY";
  preferredTime: string | null;
  source: LeadSource;
  status: LeadStatus;
  lostReason: string | null;
  consentAt: string | null;
  assignedTo: UserSummary | null;
  createdAt: string;
  updatedAt: string;
}

export interface LeadDetail {
  lead: Lead;
  caseId: string | null;
  notes: { id: string; author: UserSummary; content: string; createdAt: string }[];
  possibleDuplicates: { id: string; referenceCode: string; status: LeadStatus; createdAt: string }[];
}

export interface LegalCase {
  id: string;
  title: string;
  description: string | null;
  status: CaseStatus;
  clientName: string;
  referenceCode: string;
  lawyers: UserSummary[];
  openedAt: string;
  closedAt: string | null;
  updatedAt: string;
  /** The client may follow this case in the portal. */
  portalEnabled: boolean;
}

export interface CaseDetail {
  legalCase: LegalCase;
  lead: Lead;
  activities: { id: string; type: string; details: string; author: UserSummary; createdAt: string }[];
}

export interface Appointment {
  id: string;
  leadId: string | null;
  caseId: string | null;
  clientName: string;
  clientPhone: string | null;
  subject: string;
  appointmentType: AppointmentType;
  status: AppointmentStatus;
  scheduledAt: string;
  durationMinutes: number;
  attendees: UserSummary[];
  locationOrLink: string | null;
  notes: string | null;
}

export interface LegalDocument {
  id: string;
  originalName: string;
  mimeType: string;
  sizeBytes: number;
  uploadedBy: UserSummary | null;
  uploadedAt: string;
  clientVisible: boolean;
}

export type TaskKind = "TASK" | "DEADLINE" | "HEARING";

export interface CaseTask {
  id: string;
  caseId: string;
  caseTitle: string;
  kind: TaskKind;
  title: string;
  dueAt: string;
  assignedTo: UserSummary;
  clientVisible: boolean;
  completedAt: string | null;
}

export interface CaseMessage {
  id: string;
  /** Null for the client's own messages. */
  author: UserSummary | null;
  content: string;
  createdAt: string;
}

export type InvoiceStatus = "DRAFT" | "SENT" | "PAID" | "VOID";

export interface Invoice {
  id: string;
  caseId: string;
  caseTitle: string;
  clientName: string;
  code: string;
  description: string;
  /** In dong. */
  amount: number;
  /** A calendar day, e.g. 2026-12-31. */
  dueDate: string | null;
  status: InvoiceStatus;
  sentAt: string | null;
  paidAt: string | null;
  createdAt: string;
  /** Present while the invoice waits for a transfer and the firm's account is configured. */
  payment: { bankName: string; accountNumber: string; accountName: string; note: string; qr: string } | null;
}

export interface Report {
  leads: number;
  convertedLeads: number;
  leadsByStatus: Partial<Record<LeadStatus, number>>;
  leadsBySource: Partial<Record<LeadSource, number>>;
  leadsByPracticeArea: Record<string, number>;
  leadsOverTime: Record<string, number>;
  casesOpened: number;
  casesClosed: number;
  paidAmount: number;
  outstandingAmount: number;
  lawyers: { name: string; openCases: number; closedCases: number; assignedLeads: number }[];
}

export interface ChatFeedback {
  id: string;
  helpful: boolean;
  question: string;
  answer: string;
  comment: string | null;
  reviewed: boolean;
  createdAt: string;
}

export interface Dashboard {
  leadsByStatus: Partial<Record<LeadStatus, number>>;
  leadsBySource: Partial<Record<LeadSource, number>>;
  casesByStatus: Partial<Record<CaseStatus, number>>;
  appointmentsByStatus: Partial<Record<AppointmentStatus, number>>;
  leadsPerDay: Record<string, number>;
  upcomingAppointments: Appointment[];
}

export interface AppNotification {
  id: string;
  type: string;
  message: string;
  link: string | null;
  isRead: boolean;
  createdAt: string;
}

export interface AuditLog {
  id: string;
  userEmail: string | null;
  action: string;
  entityType: string;
  entityId: string | null;
  previousValue: string | null;
  newValue: string | null;
  ipAddress: string | null;
  createdAt: string;
}

export interface LawyerProfile {
  id: string;
  userId: string;
  name: string;
  slug: string;
  professionalTitle: string | null;
  practiceAreas: string[];
  biography: string | null;
  experience: string | null;
  qualifications: string | null;
  portraitUrl: string | null;
  isPublished: boolean;
}
