import type {
  AppNotification, CreateNotificationInput, CurrentUser, SentNotification
} from '../components/notifications/types';

const USE_MOCK = import.meta.env.VITE_USE_MOCK !== 'false';
const BASE = '/api/notifications';

function headers(): HeadersInit{
    return{
        'Content-Type': 'application/json'
    };
}

async function request<T>(_user: CurrentUser, path: string, init: RequestInit = {}): Promise<T>{
    const res = await fetch(BASE + path, {...init, headers: headers()});
    if(!res.ok){
        const body = await res.json().catch(() => null);
        const fieldMsg = body?.fieldErrors ? Object.values(body.fieldErrors)[0] : null;
        throw new Error(body?.message ?? fieldMsg ?? `Request failed (${res.status})`);
    }
    return res.status === 204 ? (undefined as T) : res.json();
}

const toInbox = (n: AppNotification): AppNotification => ({...n, createdAt: new Date(n.createdAt)});
const toSent = (n: SentNotification): SentNotification => ({...n, createdAt: new Date(n.createdAt)});

//Mock data
const minutesAgo = (m: number) => new Date(Date.now() - m * 60_000);

let mockInbox: AppNotification[] = [
  { id: 1, type: 'ASSESSMENT_SCORE', title: 'Grade posted: Quiz 3 – SQL Joins', message: 'You scored 18 / 20 (90%) on Quiz 3 – SQL Joins.', createdAt: minutesAgo(12), read: false },
  { id: 2, type: 'ANNOUNCEMENT', title: 'Guest speaker on Friday', message: 'A senior engineer from our partner company will talk about breaking into full-stack roles. Attendance is optional but recommended.', createdAt: minutesAgo(95), read: false },
  { id: 3, type: 'REMINDER', title: 'Project 2 due Monday', message: 'Submit your repository link by 11:59 PM Monday.', createdAt: minutesAgo(60 * 5), read: false },
  { id: 4, type: 'ENROLLMENT', title: 'Enrolled in Spring Boot REST APIs', message: "You're now enrolled in Spring Boot REST APIs. You'll find it on your dashboard.", createdAt: minutesAgo(60 * 26), read: true },
  { id: 5, type: 'ASSESSMENT_SCORE', title: 'Grade posted: React Hooks Exam', message: 'You scored 41 / 50 (82%) on React Hooks Exam.', createdAt: minutesAgo(60 * 72), read: true },
];

let mockSent: SentNotification[] = [
  { id: 101, type: 'ANNOUNCEMENT', title: 'Office hours moved', message: 'Office hours are now Thursdays 3–4 PM.', audienceType: 'CLASS', targetUserId: null, targetClassId: 8, targetRole: null, createdAt: minutesAgo(60 * 3), recipientCount: 24, readCount: 17 },
  { id: 102, type: 'REMINDER', title: 'Quiz 4 opens tomorrow', message: 'Quiz 4 covers JPA relationships.', audienceType: 'CLASS', targetUserId: null, targetClassId: 8, targetRole: null, createdAt: minutesAgo(60 * 30), recipientCount: 24, readCount: 22 },
];

const delay = <T,>(value: T) => new Promise<T>((resolve) => setTimeout(() => resolve(value), 150));

//API

export async function getInbox(user: CurrentUser): Promise<AppNotification[]>{
    if(USE_MOCK) return delay(mockInbox.map((n) => ({...n})));
    const data = await request<AppNotification[]>(user, '');
    return data.map(toInbox);
}

export async function getUnreadCount(user: CurrentUser): Promise<number> {
  if (USE_MOCK) return delay(mockInbox.filter((n) => !n.read).length);
  const data = await request<{ count: number }>(user, '/unread-count');
  return data.count;
}

export async function markRead(user: CurrentUser, id: number): Promise<void> {
  if (USE_MOCK) {
    mockInbox = mockInbox.map((n) => (n.id === id ? { ...n, read: true } : n));
    return delay(undefined);
  }
  return request(user, `/${id}/read`, { method: 'PATCH' });
}

export async function markAllRead(user: CurrentUser): Promise<void> {
  if (USE_MOCK) {
    mockInbox = mockInbox.map((n) => ({ ...n, read: true }));
    return delay(undefined);
  }
  return request(user, '/read-all', { method: 'PATCH' });
}

export async function getSent(user: CurrentUser): Promise<SentNotification[]> {
  if (USE_MOCK) return delay(mockSent.map((n) => ({ ...n })));
  const data = await request<SentNotification[]>(user, '/sent');
  return data.map(toSent);
}

export async function createNotification(
  user: CurrentUser,
  input: CreateNotificationInput,
): Promise<SentNotification> {
  if (USE_MOCK) {
    const created: SentNotification = {
      id: Date.now(),
      ...input,
      targetUserId: input.targetUserId ?? null,
      targetClassId: input.targetClassId ?? null,
      targetRole: input.targetRole ?? null,
      createdAt: new Date(),
      recipientCount: input.audienceType === 'USER' ? 1 : 20,
      readCount: 0,
    };
    mockSent = [created, ...mockSent];
    return delay(created);
  }
  const data = await request<SentNotification>(user, '', { method: 'POST', body: JSON.stringify(input) });
  return toSent(data);
}

export async function deleteNotification(user: CurrentUser, id: number): Promise<void> {
  if (USE_MOCK) {
    mockSent = mockSent.filter((n) => n.id !== id);
    return delay(undefined);
  }
  return request(user, `/${id}`, { method: 'DELETE' });
}
