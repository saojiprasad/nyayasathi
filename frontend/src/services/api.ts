import { demoAppointments, demoDocuments, demoLawyers, demoMatters, demoResources } from '../data/demo';
import type { ApiEnvelope, AppointmentCreateInput, AuthSession, ConversationAnswerDto, ConversationCreatedDto, RegistrationAccepted, WireRowDto } from '../types';

const API_URL = import.meta.env.VITE_API_BASE_URL || import.meta.env.VITE_API_URL || '/api/v1';
let accessToken: string | null = null;
let activeRefreshToken: string | null = null;

export class ApiError extends Error {
  constructor(message: string, public status: number, public requestId?: string) { super(message); }
}

async function request<T>(path: string, init?: RequestInit): Promise<ApiEnvelope<T>> {
  try {
    const headers = new Headers(init?.headers);
    headers.set('Accept', 'application/json');
    if (init?.body && !(init.body instanceof FormData) && !headers.has('Content-Type')) headers.set('Content-Type', 'application/json');
    if (accessToken) headers.set('Authorization', `Bearer ${accessToken}`);
    const response = await fetch(`${API_URL}${path}`, {
      ...init,
      headers,
      credentials: 'same-origin'
    });
    const requestId = response.headers.get('x-request-id') || undefined;
    if (!response.ok) throw new ApiError('The request could not be completed.', response.status, requestId);
    const body = await response.text();
    return { data: (body ? JSON.parse(body) : undefined) as T, meta: { requestId } };
  } catch (error) {
    if (error instanceof ApiError) throw error;
    throw new ApiError('Unable to reach NyayaSathi. Check your connection and try again.', 0);
  }
}

export const api = {
  auth: {
    register: (payload: { email: string; password: string; displayName: string }) => request<RegistrationAccepted>('/auth/register', { method: 'POST', body: JSON.stringify(payload) }),
    verifyEmail: (token: string) => request<void>('/auth/verify-email', { method: 'POST', body: JSON.stringify({ token }) }),
    resendVerification: (payload: { email: string; password: string }) => request<RegistrationAccepted>('/auth/resend-verification', { method: 'POST', body: JSON.stringify(payload) }),
    login: async (payload: { email: string; password: string }) => {
      const session = await request<AuthSession>('/auth/login', { method: 'POST', body: JSON.stringify(payload) });
      accessToken = session.data.accessToken;
      activeRefreshToken = session.data.refreshToken;
      return session;
    },
    refresh: async (refreshToken: string) => {
      const session = await request<AuthSession>('/auth/refresh', { method: 'POST', body: JSON.stringify({ refreshToken }) });
      accessToken = session.data.accessToken;
      activeRefreshToken = session.data.refreshToken;
      return session;
    },
    logout: async (refreshToken = activeRefreshToken) => {
      try { return await request<void>('/auth/logout', { method: 'POST', body: JSON.stringify({ refreshToken }) }); }
      finally { accessToken = null; activeRefreshToken = null; }
    },
    clearLocalToken: () => { accessToken = null; activeRefreshToken = null; }
  },
  cases: () => request<WireRowDto[]>('/cases'),
  document: (id: string) => request<WireRowDto>(`/documents/${encodeURIComponent(id)}`),
  templates: () => request<WireRowDto[]>('/templates'),
  lawyers: () => request<WireRowDto[]>('/lawyers'),
  appointments: () => request<WireRowDto[]>('/appointments'),
  resources: () => request<WireRowDto[]>('/learning'),
  createConversation: (title = 'New legal question', locale = 'en-IN') => request<ConversationCreatedDto>('/conversations', { method: 'POST', body: JSON.stringify({ title, locale }) }),
  sendMessage: (conversationId: string, content: string) => request<ConversationAnswerDto>(`/conversations/${encodeURIComponent(conversationId)}/messages`, { method: 'POST', body: JSON.stringify({ content }) }),
  createAppointment: (payload: AppointmentCreateInput) => request<WireRowDto>('/appointments', { method: 'POST', body: JSON.stringify(payload) }),
  createDocument: (payload: Record<string, unknown>) => request<WireRowDto>('/documents', { method: 'POST', body: JSON.stringify(payload) }),
  explainDocumentDemo: async (file: File): Promise<ApiEnvelope<{ fileName: string; summary: string }>> => ({ data: { fileName: file.name, summary: 'Document explanation is a demo adapter until a dedicated backend extraction endpoint is enabled.' }, meta: { demo: true } })
};

/** Explicit local adapter used by the showcase UI; never confused with wire DTOs. */
export const demoApi = {
  cases: async () => ({ data: demoMatters, meta: { demo: true } }) as const,
  documents: async () => ({ data: demoDocuments, meta: { demo: true } }) as const,
  lawyers: async () => ({ data: demoLawyers, meta: { demo: true } }) as const,
  appointments: async () => ({ data: demoAppointments, meta: { demo: true } }) as const,
  resources: async () => ({ data: demoResources, meta: { demo: true } }) as const
};
