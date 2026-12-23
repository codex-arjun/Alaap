import { create } from 'zustand';
import { api } from '../api/client';
import type { CallRecord, PublicProfile } from '../types';

interface ActiveCallState {
  callId: string;
  peer: PublicProfile;
  callType: 'VOICE' | 'VIDEO';
  direction: 'INCOMING' | 'OUTGOING';
  remoteOffer?: any;
}

interface CallState {
  history: CallRecord[];
  activeCall: ActiveCallState | null;
  loadHistory: () => Promise<void>;
  setActiveCall: (call: ActiveCallState | null) => void;
}

export const useCallStore = create<CallState>((set) => ({
  history: [],
  activeCall: null,
  loadHistory: async () => {
    const page = await api.getCallHistory(0, 40);
    set({ history: page.items });
  },
  setActiveCall: (activeCall) => set({ activeCall }),
}));
