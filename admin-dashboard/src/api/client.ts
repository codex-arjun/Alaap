import axios from 'axios';
import type {
  AdminLoginResponse,
  AdminUserRow,
  AnalyticsData,
  ApiEnvelope,
  AuditLogRow,
  ConnectionEdge,
  DashboardOverview,
  PageResponse,
  ReportRow,
} from '../types';

const BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api/v1';

export const ADMIN_TOKEN_KEY = 'alaap_admin_access_token';
export const ADMIN_PROFILE_KEY = 'alaap_admin_profile';

export const http = axios.create({
  baseURL: BASE_URL,
  headers: { 'Content-Type': 'application/json' },
});

http.interceptors.request.use((config) => {
  const token = sessionStorage.getItem(ADMIN_TOKEN_KEY);
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

http.interceptors.response.use(
  (res) => res,
  (err) => {
    if (err.response?.status === 401 && !window.location.pathname.includes('/login')) {
      sessionStorage.removeItem(ADMIN_TOKEN_KEY);
      sessionStorage.removeItem(ADMIN_PROFILE_KEY);
      window.location.href = '/login';
    }
    return Promise.reject(err);
  },
);

export const adminApi = {
  async login(username: string, password: string): Promise<AdminLoginResponse> {
    const { data } = await http.post<ApiEnvelope<AdminLoginResponse>>('/admin/auth/login', {
      username,
      password,
    });
    return data.data;
  },
  async overview(): Promise<DashboardOverview> {
    const { data } = await http.get<ApiEnvelope<DashboardOverview>>('/admin/overview');
    return data.data;
  },
  async users(q = '', page = 0, size = 20): Promise<PageResponse<AdminUserRow>> {
    const { data } = await http.get<ApiEnvelope<PageResponse<AdminUserRow>>>('/admin/users', {
      params: { q, page, size },
    });
    return data.data;
  },
  async updateUserStatus(userId: string, status: 'ACTIVE' | 'SUSPENDED', reason?: string): Promise<AdminUserRow> {
    const { data } = await http.patch<ApiEnvelope<AdminUserRow>>(`/admin/users/${userId}/status`, {
      status,
      reason,
    });
    return data.data;
  },
  async connections(page = 0, size = 50): Promise<PageResponse<ConnectionEdge>> {
    const { data } = await http.get<ApiEnvelope<PageResponse<ConnectionEdge>>>('/admin/connections', {
      params: { page, size },
    });
    return data.data;
  },
  async pendingConnections(page = 0, size = 50): Promise<PageResponse<ConnectionEdge>> {
    const { data } = await http.get<ApiEnvelope<PageResponse<ConnectionEdge>>>('/admin/connections/pending', {
      params: { page, size },
    });
    return data.data;
  },
  async blockedConnections(page = 0, size = 50): Promise<PageResponse<ConnectionEdge>> {
    const { data } = await http.get<ApiEnvelope<PageResponse<ConnectionEdge>>>('/admin/connections/blocked', {
      params: { page, size },
    });
    return data.data;
  },
  async reports(status?: string, page = 0, size = 20): Promise<PageResponse<ReportRow>> {
    const { data } = await http.get<ApiEnvelope<PageResponse<ReportRow>>>('/admin/reports', {
      params: { status: status || undefined, page, size },
    });
    return data.data;
  },
  async resolveReport(
    reportId: string,
    status: ReportRow['status'],
    resolutionNote?: string,
  ): Promise<ReportRow> {
    const { data } = await http.patch<ApiEnvelope<ReportRow>>(`/admin/reports/${reportId}`, {
      status,
      resolutionNote,
    });
    return data.data;
  },
  async analytics(days = 14): Promise<AnalyticsData> {
    const { data } = await http.get<ApiEnvelope<AnalyticsData>>('/admin/analytics', {
      params: { days },
    });
    return data.data;
  },
  async auditLogs(page = 0, size = 30): Promise<PageResponse<AuditLogRow>> {
    const { data } = await http.get<ApiEnvelope<PageResponse<AuditLogRow>>>('/admin/audit-logs', {
      params: { page, size },
    });
    return data.data;
  },
};
