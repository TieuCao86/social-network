import type { ReportReason, ReportTargetType } from "./report";

export interface AdminCounts {
  usersTotal: number;
  usersNewToday: number;
  usersNew7d: number;
  usersBanned: number;
  dau: number;
  wau: number;
  mau: number;
  postsTotal: number;
  postsToday: number;
  commentsTotal: number;
  commentsToday: number;
  messagesTotal: number;
  messagesToday: number;
  storiesActive: number;
  reportsOpen: number;
}

export interface AdminDailyPoint {
  day: string;
  newUsers: number;
  posts: number;
  messages: number;
  activeUsers: number;
}

export interface AdminOverview {
  counts: AdminCounts;
  daily: AdminDailyPoint[];
}

export type PerfRange = "1h" | "6h" | "24h" | "7d" | "30d";

export interface MetricPoint {
  minute: string;
  requests: number;
  errors4xx: number;
  errors5xx: number;
  p50Ms: number;
  p95Ms: number;
  p99Ms: number;
  maxMs: number;
  heapUsedMb: number;
  heapMaxMb: number;
  nonHeapMb: number;
  threads: number;
  cpuPercent: number;
  dbActive: number;
  dbIdle: number;
  dbPending: number;
  wsSessions: number;
  activeUsers: number;
}

export interface SystemSnapshot {
  heapUsedMb: number;
  heapMaxMb: number;
  nonHeapMb: number;
  threads: number;
  cpuPercent: number;
  dbActive: number;
  dbIdle: number;
  dbPending: number;
  dbMax: number;
  wsSessions: number;
  uptimeSeconds: number;
}

export interface EndpointStat {
  method: string;
  route: string;
  requests: number;
  errors: number;
  avgMs: number;
  p95Ms: number;
  maxMs: number;
  totalMs: number;
}

export interface AdminPerformance {
  range: PerfRange;
  bucketMinutes: number;
  server: {
    now: SystemSnapshot;
    startedAt: string;
    version: string;
    javaVersion: string;
    requestsLastMinute: number;
    p95LastMinute: number;
  };
  totals: {
    requests: number;
    errors4xx: number;
    errors5xx: number;
    errorRatePercent: number;
    p95MaxMs: number;
    peakHeapMb: number;
    peakDbPending: number;
  };
  points: MetricPoint[];
  endpoints: EndpointStat[];
}

export type RequestSampleKind = "SLOW" | "ERROR";

export interface RequestSample {
  at: string;
  kind: RequestSampleKind;
  method: string;
  route: string;
  path: string;
  status: number;
  durationMs: number;
  userId: string | null;
  username: string | null;
}

export interface AuditLogEntry {
  id: string;
  actorId: string | null;
  actorName: string | null;
  action: string;
  targetType: string | null;
  targetId: string | null;
  detail: string | null;
  createdAt: string;
}

export type ReportStatus = "OPEN" | "RESOLVED" | "DISMISSED";

export interface AdminReport {
  reportId: string;
  reporterId: string;
  targetType: ReportTargetType;
  targetId: string;
  targetOwnerId: string | null;
  reason: ReportReason;
  details: string | null;
  status: ReportStatus;
  createdAt: string;
  handledAt: string | null;
}

export type AdminUserStatus = "ACTIVE" | "INACTIVE" | "BANNED";
export type AdminUserRole = "USER" | "MODERATOR" | "ADMIN";

export interface AdminUserRow {
  userId: string;
  username: string;
  fullName: string | null;
  email: string | null;
  phone: string | null;
  role: AdminUserRole;
  status: AdminUserStatus;
  emailVerified: boolean;
  bannedUntil: string | null;
  banReason: string | null;
  createdAt: string;
  avatarUrl: string | null;
}

export interface AdminUserDetail {
  user: AdminUserRow;
  posts: number;
  comments: number;
  messagesSent: number;
  friends: number;
  reportsAgainst: number;
  reportsOpenAgainst: number;
  lastActiveDay: string | null;
}
