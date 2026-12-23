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

export interface AuthUserSummary {
  id: string;
  username: string;
  fullName: string;
  connectionCode: string;
  qrToken: string;
  avatarUrl?: string;
  status: string;
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresInSeconds: number;
  user: AuthUserSummary;
  recoveryCodes?: string[];
}

export interface PrivacySettings {
  profileVisibility: 'EVERYONE' | 'CONNECTIONS' | 'NOBODY';
  ageVisibility: 'EVERYONE' | 'CONNECTIONS' | 'PRIVATE';
  genderVisibility: 'EVERYONE' | 'CONNECTIONS' | 'PRIVATE';
  onlineStatusVisibility: 'EVERYONE' | 'CONNECTIONS' | 'NOBODY';
  lastSeenVisibility: 'EVERYONE' | 'CONNECTIONS' | 'NOBODY';
  connectionRequestPolicy: 'EVERYONE' | 'CODE_ONLY' | 'NOBODY';
  callPolicy: 'CONNECTIONS' | 'NOBODY';
}

export interface MyProfile {
  id: string;
  username: string;
  fullName: string;
  age: number;
  gender: string;
  bio?: string;
  country?: string;
  preferredLanguage?: string;
  avatarUrl?: string;
  connectionCode: string;
  qrToken: string;
  status: string;
  lastActiveAt?: string;
  createdAt: string;
  privacy: PrivacySettings;
}

export interface PublicProfile {
  id: string;
  username: string;
  fullName: string;
  age?: number;
  gender?: string;
  bio?: string;
  country?: string;
  avatarUrl?: string;
  online?: boolean;
  lastActiveAt?: string;
  connectionStatus: string;
}

export interface ConnectionRequestItem {
  id: string;
  sender: PublicProfile;
  receiver: PublicProfile;
  source: 'QR' | 'CODE' | 'USERNAME';
  status: 'PENDING' | 'ACCEPTED' | 'REJECTED' | 'CANCELLED';
  note?: string;
  createdAt: string;
}

export interface ConnectionItem {
  connectionId: string;
  user: PublicProfile;
  connectedAt: string;
}

export interface BlockedUserItem {
  userId: string;
  username: string;
  fullName: string;
  avatarUrl?: string;
  reason?: string;
  blockedAt: string;
}

export type MessageType = 'TEXT' | 'IMAGE' | 'VIDEO' | 'DOCUMENT' | 'VOICE' | 'SYSTEM';

export interface MessageAttachment {
  id: string;
  objectKey: string;
  mimeType: string;
  fileSize: number;
  fileNameEncrypted?: string;
  sha256Checksum: string;
  durationMs?: number;
  width?: number;
  height?: number;
}

export interface MessageReaction {
  userId: string;
  emoji: string;
  createdAt: string;
}

export interface MessageReceipt {
  userId: string;
  status: 'SENT' | 'DELIVERED' | 'READ';
  deliveredAt?: string;
  readAt?: string;
}

export interface ChatMessage {
  id: string;
  clientMessageId?: string;
  conversationId: string;
  senderId: string;
  senderUsername: string;
  type: MessageType;
  ciphertext: string;
  nonce: string;
  algorithm: string;
  senderKeyId?: string;
  replyToMessageId?: string;
  forwarded: boolean;
  edited: boolean;
  deletedForEveryone: boolean;
  createdAt: string;
  editedAt?: string;
  attachments: MessageAttachment[];
  reactions: MessageReaction[];
  receipts: MessageReceipt[];
}

export interface GroupInfo {
  groupId: string;
  name: string;
  description?: string;
  avatarUrl?: string;
  memberCount: number;
  myRole: 'OWNER' | 'ADMIN' | 'MEMBER';
}

export interface Conversation {
  id: string;
  type: 'DIRECT' | 'GROUP';
  peer?: PublicProfile;
  group?: GroupInfo;
  lastMessage?: ChatMessage;
  unreadCount: number;
  muted: boolean;
  pinned: boolean;
  lastMessageAt?: string;
  createdAt: string;
}

export interface IceServer {
  urls: string[];
  username?: string;
  credential?: string;
}

export interface CallRecord {
  id: string;
  conversationId?: string;
  initiatorId: string;
  peer: PublicProfile;
  callType: 'VOICE' | 'VIDEO';
  topology: 'P2P' | 'SFU';
  status: 'RINGING' | 'ACTIVE' | 'ENDED' | 'REJECTED' | 'MISSED' | 'FAILED';
  startedAt: string;
  answeredAt?: string;
  endedAt?: string;
  durationSeconds: number;
}

export interface NotificationItem {
  id: string;
  type: string;
  title: string;
  body: string;
  metadata: Record<string, unknown>;
  read: boolean;
  createdAt: string;
}
