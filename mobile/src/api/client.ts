import axios, { AxiosError, InternalAxiosRequestConfig } from 'axios';
import { getApiBaseUrl } from '../config/env';
import { secureStorage } from '../services/secureStorage';
import type {
  ApiEnvelope,
  AuthResponse,
  BlockedUserItem,
  CallRecord,
  ChatMessage,
  ConnectionItem,
  ConnectionRequestItem,
  Conversation,
  IceServer,
  MessageType,
  MyProfile,
  NotificationItem,
  PageResponse,
  PrivacySettings,
  PublicProfile,
} from '../types';

export const http = axios.create({
  baseURL: getApiBaseUrl(),
  timeout: 15000,
  headers: { 'Content-Type': 'application/json' },
});

let accessTokenCache: string | null = null;
let refreshPromise: Promise<string | null> | null = null;

export function setAccessToken(token: string | null) {
  accessTokenCache = token;
}

http.interceptors.request.use(async (config) => {
  config.baseURL = getApiBaseUrl();
  if (!accessTokenCache) {
    const stored = await secureStorage.getTokens();
    accessTokenCache = stored?.accessToken ?? null;
  }
  if (accessTokenCache) {
    config.headers.Authorization = `Bearer ${accessTokenCache}`;
  }
  return config;
});

http.interceptors.response.use(
  (res) => res,
  async (error: AxiosError) => {
    const original = error.config as InternalAxiosRequestConfig & { _retry?: boolean };
    if (error.response?.status === 401 && original && !original._retry && !original.url?.includes('/auth/')) {
      original._retry = true;
      if (!refreshPromise) {
        refreshPromise = (async () => {
          const stored = await secureStorage.getTokens();
          if (!stored?.refreshToken) return null;
          try {
            const { data } = await axios.post<ApiEnvelope<AuthResponse>>(
              `${getApiBaseUrl()}/auth/refresh`,
              { refreshToken: stored.refreshToken },
            );
            const next = data.data;
            await secureStorage.saveTokens({
              accessToken: next.accessToken,
              refreshToken: next.refreshToken,
            });
            accessTokenCache = next.accessToken;
            return next.accessToken;
          } catch {
            await secureStorage.clearTokens();
            accessTokenCache = null;
            return null;
          } finally {
            refreshPromise = null;
          }
        })();
      }
      const newToken = await refreshPromise;
      if (newToken) {
        original.headers.Authorization = `Bearer ${newToken}`;
        return http(original);
      }
    }
    return Promise.reject(error);
  },
);

export const api = {
  // Auth
  async register(payload: {
    fullName: string;
    age: number;
    gender: string;
    username: string;
    password: string;
    bio?: string;
    country?: string;
    preferredLanguage?: string;
    deviceName?: string;
    devicePlatform?: string;
  }): Promise<AuthResponse> {
    const { data } = await http.post<ApiEnvelope<AuthResponse>>('/auth/register', payload);
    return data.data;
  },
  async login(username: string, password: string, deviceName = 'Mobile App', devicePlatform = 'MOBILE'): Promise<AuthResponse> {
    const { data } = await http.post<ApiEnvelope<AuthResponse>>('/auth/login', {
      username,
      password,
      deviceName,
      devicePlatform,
    });
    return data.data;
  },
  async logout(refreshToken?: string): Promise<void> {
    await http.post('/auth/logout', refreshToken ? { refreshToken } : {});
  },
  async recoverPassword(username: string, recoveryCode: string, newPassword: string): Promise<void> {
    await http.post('/auth/recover', { username, recoveryCode, newPassword });
  },

  // Profile & Privacy
  async getMe(): Promise<MyProfile> {
    const { data } = await http.get<ApiEnvelope<MyProfile>>('/users/me');
    return data.data;
  },
  async updateMe(payload: Partial<Pick<MyProfile, 'fullName' | 'age' | 'gender' | 'bio' | 'country' | 'preferredLanguage' | 'avatarUrl'>>): Promise<MyProfile> {
    const { data } = await http.patch<ApiEnvelope<MyProfile>>('/users/me', payload);
    return data.data;
  },
  async updatePrivacy(privacy: PrivacySettings): Promise<PrivacySettings> {
    const { data } = await http.put<ApiEnvelope<PrivacySettings>>('/users/me/privacy', privacy);
    return data.data;
  },
  async rotateConnectionCode(): Promise<{ code: string; qrToken: string; qrPayload: string }> {
    const { data } = await http.post<ApiEnvelope<{ code: string; qrToken: string; qrPayload: string }>>(
      '/users/me/connection-code/rotate',
    );
    return data.data;
  },
  async registerDeviceKey(keyId: string, publicKey: string, deviceName = 'Mobile'): Promise<void> {
    await http.post('/users/me/keys', { keyId, publicKey, deviceName, algorithm: 'X25519' });
  },
  async registerFcmToken(token: string, platform: 'ANDROID' | 'IOS'): Promise<void> {
    await http.post('/users/me/fcm-token', { token, platform });
  },
  async deleteAccount(): Promise<void> {
    await http.delete('/users/me');
  },

  // Connections
  async lookupQr(token: string): Promise<PublicProfile> {
    const { data } = await http.get<ApiEnvelope<PublicProfile>>('/connections/lookup/qr', { params: { token } });
    return data.data;
  },
  async lookupCode(code: string): Promise<PublicProfile> {
    const { data } = await http.get<ApiEnvelope<PublicProfile>>(`/connections/lookup/code/${encodeURIComponent(code)}`);
    return data.data;
  },
  async lookupUsername(username: string): Promise<PublicProfile> {
    const { data } = await http.get<ApiEnvelope<PublicProfile>>(
      `/connections/lookup/username/${encodeURIComponent(username)}`,
    );
    return data.data;
  },
  async sendConnectionRequest(targetUserId: string, source: 'QR' | 'CODE' | 'USERNAME', note?: string): Promise<ConnectionRequestItem> {
    const { data } = await http.post<ApiEnvelope<ConnectionRequestItem>>('/connections/requests', {
      targetUserId,
      source,
      note,
    });
    return data.data;
  },
  async getIncomingRequests(): Promise<ConnectionRequestItem[]> {
    const { data } = await http.get<ApiEnvelope<ConnectionRequestItem[]>>('/connections/requests/incoming');
    return data.data;
  },
  async getOutgoingRequests(): Promise<ConnectionRequestItem[]> {
    const { data } = await http.get<ApiEnvelope<ConnectionRequestItem[]>>('/connections/requests/outgoing');
    return data.data;
  },
  async acceptRequest(requestId: string): Promise<ConnectionItem> {
    const { data } = await http.post<ApiEnvelope<ConnectionItem>>(`/connections/requests/${requestId}/accept`);
    return data.data;
  },
  async rejectRequest(requestId: string): Promise<void> {
    await http.post(`/connections/requests/${requestId}/reject`);
  },
  async cancelRequest(requestId: string): Promise<void> {
    await http.delete(`/connections/requests/${requestId}`);
  },
  async listConnections(): Promise<ConnectionItem[]> {
    const { data } = await http.get<ApiEnvelope<ConnectionItem[]>>('/connections');
    return data.data;
  },
  async removeConnection(userId: string): Promise<void> {
    await http.delete(`/connections/${userId}`);
  },
  async blockUser(userId: string, reason?: string): Promise<void> {
    await http.post(`/connections/block/${userId}`, { reason });
  },
  async unblockUser(userId: string): Promise<void> {
    await http.delete(`/connections/block/${userId}`);
  },
  async listBlocked(): Promise<BlockedUserItem[]> {
    const { data } = await http.get<ApiEnvelope<BlockedUserItem[]>>('/connections/blocked');
    return data.data;
  },
  async reportUser(reportedUserId: string, reason: string, details?: string): Promise<void> {
    await http.post('/connections/reports', { reportedUserId, reason, details });
  },

  // Messaging & Groups
  async listConversations(): Promise<Conversation[]> {
    const { data } = await http.get<ApiEnvelope<Conversation[]>>('/conversations');
    return data.data;
  },
  async createDirectConversation(targetUserId: string): Promise<Conversation> {
    const { data } = await http.post<ApiEnvelope<Conversation>>('/conversations/direct', { targetUserId });
    return data.data;
  },
  async createGroup(name: string, memberIds: string[], description?: string): Promise<Conversation> {
    const { data } = await http.post<ApiEnvelope<Conversation>>('/conversations/groups', {
      name,
      memberIds,
      description,
    });
    return data.data;
  },
  async getMessages(conversationId: string, page = 0, size = 40): Promise<PageResponse<ChatMessage>> {
    const { data } = await http.get<ApiEnvelope<PageResponse<ChatMessage>>>(
      `/conversations/${conversationId}/messages`,
      { params: { page, size } },
    );
    return data.data;
  },
  async sendMessage(payload: {
    clientMessageId: string;
    conversationId: string;
    type: MessageType;
    ciphertext: string;
    nonce: string;
    algorithm?: string;
    replyToMessageId?: string;
    forwarded?: boolean;
  }): Promise<ChatMessage> {
    const { data } = await http.post<ApiEnvelope<ChatMessage>>('/conversations/messages', payload);
    return data.data;
  },
  async editMessage(messageId: string, ciphertext: string, nonce: string): Promise<ChatMessage> {
    const { data } = await http.patch<ApiEnvelope<ChatMessage>>(`/conversations/messages/${messageId}`, {
      ciphertext,
      nonce,
    });
    return data.data;
  },
  async deleteMessage(messageId: string): Promise<ChatMessage> {
    const { data } = await http.delete<ApiEnvelope<ChatMessage>>(`/conversations/messages/${messageId}`);
    return data.data;
  },
  async toggleReaction(messageId: string, emoji: string): Promise<void> {
    await http.post(`/conversations/messages/${messageId}/reactions`, { emoji });
  },
  async sendReceipt(messageId: string, status: 'DELIVERED' | 'READ'): Promise<void> {
    await http.post('/conversations/messages/receipts', { messageId, status });
  },
  async muteConversation(conversationId: string, muted: boolean): Promise<void> {
    await http.patch(`/conversations/${conversationId}/mute`, { muted });
  },
  async pinConversation(conversationId: string, pinned: boolean): Promise<void> {
    await http.patch(`/conversations/${conversationId}/pin`, { pinned });
  },
  async deleteConversation(conversationId: string): Promise<void> {
    await http.delete(`/conversations/${conversationId}`);
  },

  // Calls & WebRTC
  async getIceServers(): Promise<IceServer[]> {
    const { data } = await http.get<ApiEnvelope<IceServer[]>>('/calls/ice-servers');
    return data.data;
  },
  async initiateCall(calleeId: string, callType: 'VOICE' | 'VIDEO', conversationId?: string): Promise<CallRecord> {
    const { data } = await http.post<ApiEnvelope<CallRecord>>('/calls', {
      calleeId,
      callType,
      conversationId,
    });
    return data.data;
  },
  async relaySignal(callId: string, targetUserId: string, signalType: string, payload?: unknown): Promise<void> {
    await http.post('/calls/signal', { callId, targetUserId, signalType, payload });
  },
  async getCallHistory(page = 0, size = 30): Promise<PageResponse<CallRecord>> {
    const { data } = await http.get<ApiEnvelope<PageResponse<CallRecord>>>('/calls/history', {
      params: { page, size },
    });
    return data.data;
  },

  // Notifications
  async listNotifications(page = 0, size = 30): Promise<PageResponse<NotificationItem>> {
    const { data } = await http.get<ApiEnvelope<PageResponse<NotificationItem>>>('/notifications', {
      params: { page, size },
    });
    return data.data;
  },
  async markAllNotificationsRead(): Promise<void> {
    await http.post('/notifications/read-all');
  },
};
