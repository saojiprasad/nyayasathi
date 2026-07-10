export type UserRole = 'citizen' | 'lawyer' | 'admin';
export type LanguageCode = 'en' | 'hi' | 'bn' | 'te' | 'mr' | 'ta' | 'gu' | 'kn' | 'ml' | 'pa';
export type StatusTone = 'neutral' | 'info' | 'success' | 'warning' | 'danger';

export interface User {
  id: string;
  name: string;
  phone: string;
  email?: string;
  role: UserRole;
  language: LanguageCode;
  state: string;
  avatar?: string;
}

export interface Citation {
  id: string;
  title: string;
  source: string;
  section?: string;
  url?: string;
  verifiedAt: string;
}

export interface ChatMessage {
  id: string;
  sender: 'user' | 'assistant';
  text: string;
  createdAt: string;
  confidence?: number;
  citations?: Citation[];
  safety?: 'standard' | 'urgent';
  followUps?: string[];
  disclaimer?: string;
}

export interface AuthSession {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;
  userId: string;
  roles?: Array<UserRole | 'CITIZEN' | 'LAWYER' | 'ADMIN'>;
}

export interface RegistrationAccepted {
  message: string;
}

export interface AppointmentCreateInput {
  lawyerId: string;
  startsAt: string;
  endsAt: string;
  mode: 'VIDEO' | 'PHONE' | 'IN_PERSON';
  agenda: string;
}

/** Exact response from POST /conversations. */
export interface ConversationCreatedDto {
  id: string;
  status: 'ACTIVE' | 'ARCHIVED';
}

/** Exact response envelope from POST /conversations/{id}/messages. */
export interface ConversationAnswerDto {
  userMessageId: string;
  assistantMessageId: string;
  aiRunId: string;
  answer: string;
  confidence?: number;
  citations?: Citation[];
}

/**
 * Platform list/detail endpoints currently expose JDBC-style rows. Keep these
 * wire records separate from the camelCase view models used by demo screens.
 */
export interface WireRowDto {
  id: string;
  status?: string;
  created_at?: string;
  updated_at?: string;
  [column: string]: unknown;
}

export interface LegalMatter {
  id: string;
  title: string;
  type: string;
  stage: string;
  status: 'Active' | 'Needs action' | 'Resolved' | 'Draft';
  nextAction: string;
  dueDate?: string;
  lawyer?: string;
  reference: string;
}

export interface LegalDocument {
  id: string;
  name: string;
  template: string;
  updatedAt: string;
  status: 'Draft' | 'Ready' | 'Sent';
  pages: number;
}

export interface Lawyer {
  id: string;
  name: string;
  specialisations: string[];
  languages: string[];
  city: string;
  state: string;
  experience: number;
  rating: number;
  reviews: number;
  consultationFee: number;
  availability: string;
  verified: boolean;
  bio: string;
}

export interface Appointment {
  id: string;
  client: string;
  lawyer: string;
  topic: string;
  date: string;
  time: string;
  mode: 'Video' | 'Phone' | 'In person';
  status: 'Upcoming' | 'Completed' | 'Cancelled' | 'Pending';
  fee: number;
}

export interface LearningResource {
  id: string;
  title: string;
  category: string;
  description: string;
  duration: string;
  level: 'Essential' | 'Beginner' | 'Detailed';
  language: string;
  progress?: number;
}

export interface ReviewItem {
  id: string;
  title: string;
  user: string;
  category: string;
  urgency: 'Low' | 'Medium' | 'High';
  submittedAt: string;
  aiSummary: string;
}

export interface AuditEvent {
  id: string;
  actor: string;
  action: string;
  resource: string;
  at: string;
  ip: string;
  result: 'Success' | 'Blocked' | 'Review';
}

export interface ApiEnvelope<T> {
  data: T;
  meta?: { demo?: boolean; requestId?: string; page?: number; total?: number };
}
