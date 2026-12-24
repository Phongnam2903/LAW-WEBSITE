import type { AppointmentStatus, AppointmentType, CaseStatus, Invoice, LeadStatus, TaskKind } from "@/types/admin";

export interface PortalCaseSummary {
  id: string;
  title: string;
  status: CaseStatus;
  referenceCode: string;
  openedAt: string;
}

export interface PortalOverview {
  email: string;
  requests: { referenceCode: string; status: LeadStatus; practiceArea: string | null; createdAt: string }[];
  cases: PortalCaseSummary[];
}

export interface PortalCase {
  summary: PortalCaseSummary;
  lawyers: string[];
  closedAt: string | null;
  appointments: {
    appointmentType: AppointmentType;
    status: AppointmentStatus;
    scheduledAt: string;
    durationMinutes: number;
    locationOrLink: string | null;
  }[];
  milestones: { kind: TaskKind; title: string; dueAt: string; completed: boolean }[];
  documents: { id: string; originalName: string; sizeBytes: number; fromClient: boolean; uploadedAt: string }[];
  /** `authorName` is null for the client's own messages. */
  messages: { id: string; authorName: string | null; content: string; createdAt: string }[];
  invoices: Invoice[];
}
