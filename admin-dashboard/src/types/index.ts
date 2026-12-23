export interface ApiEnvelope<T> {
  success: boolean;
  message?: string;
  data: T;
  errorCode?: string;
  timestamp: string;
}

export interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  hasNext: boolean;
}

export interface AdminProfile {
  id: string;
  username: string;
  fullName: string;
  role: 'SUPER_ADMIN' | 'MODERATOR' | 'ANALYST';
  lastLoginAt?: string;
}

export interface AdminLoginResponse {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
  admin: AdminProfile;
}

export interface DashboardOverview {
  totalUsers: number;
  onlineUsers: number;
  totalConnections: number;
  totalMessagesCount: number;
  activeCalls: number;
  totalGroups: number;
  newRegistrationsToday: number;
  newRegistrationsWeek: number;
  newRegistrationsMonth: number;
  suspendedAccounts: number;
  openReports: number;
  voiceCallsCount: number;
  videoCallsCount: number;
}

export interface AdminUserRow {
  id: string;
  username: string;
  fullName: string;
  status: 'ACTIVE' | 'SUSPENDED' | 'DELETED';
  connectionCount: number;
  online: boolean;
  lastActiveAt?: string;
  createdAt: string;
}

export interface ConnectionEdge {
  id: string;
  userAId: string;
  userAUsername: string;
  userBId: string;
  userBUsername: string;
  status: string;
  createdAt: string;
}

export interface ReportRow {
  id: string;
  reporterId: string;
  reporterUsername: string;
  reportedUserId: string;
  reportedUsername: string;
  reason: string;
  details?: string;
  status: 'OPEN' | 'REVIEWING' | 'RESOLVED' | 'DISMISSED';
  resolutionNote?: string;
  createdAt: string;
  resolvedAt?: string;
}

export interface DailyPoint {
  date: string;
  registrations: number;
  activeUsers: number;
  messagesCount: number;
}

export interface AnalyticsData {
  dau: number;
  mau: number;
  voiceCalls: number;
  videoCalls: number;
  acceptedConnections: number;
  pendingRequests: number;
  blockedRelationships: number;
  series: DailyPoint[];
}

export interface AuditLogRow {
  id: string;
  adminId: string;
  adminUsername: string;
  action: string;
  targetType?: string;
  targetId?: string;
  metadata: Record<string, unknown>;
  createdAt: string;
}
