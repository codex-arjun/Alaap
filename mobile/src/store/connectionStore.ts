import { create } from 'zustand';
import { api } from '../api/client';
import type { BlockedUserItem, ConnectionItem, ConnectionRequestItem } from '../types';

interface ConnectionState {
  connections: ConnectionItem[];
  incoming: ConnectionRequestItem[];
  outgoing: ConnectionRequestItem[];
  blocked: BlockedUserItem[];
  loadAll: () => Promise<void>;
  accept: (requestId: string) => Promise<void>;
  reject: (requestId: string) => Promise<void>;
  cancel: (requestId: string) => Promise<void>;
  block: (userId: string, reason?: string) => Promise<void>;
  unblock: (userId: string) => Promise<void>;
}

export const useConnectionStore = create<ConnectionState>((set, get) => ({
  connections: [],
  incoming: [],
  outgoing: [],
  blocked: [],

  loadAll: async () => {
    const [connections, incoming, outgoing, blocked] = await Promise.all([
      api.listConnections(),
      api.getIncomingRequests(),
      api.getOutgoingRequests(),
      api.listBlocked(),
    ]);
    set({ connections, incoming, outgoing, blocked });
  },

  accept: async (requestId) => {
    await api.acceptRequest(requestId);
    await get().loadAll();
  },
  reject: async (requestId) => {
    await api.rejectRequest(requestId);
    await get().loadAll();
  },
  cancel: async (requestId) => {
    await api.cancelRequest(requestId);
    await get().loadAll();
  },
  block: async (userId, reason) => {
    await api.blockUser(userId, reason);
    await get().loadAll();
  },
  unblock: async (userId) => {
    await api.unblockUser(userId);
    await get().loadAll();
  },
}));
