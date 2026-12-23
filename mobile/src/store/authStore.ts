import { create } from 'zustand';
import { Platform } from 'react-native';
import { api, setAccessToken } from '../api/client';
import { hydrateServerUrls } from '../config/env';
import { cryptoService } from '../services/cryptoService';
import { registerPushNotifications } from '../services/notificationService';
import { secureStorage } from '../services/secureStorage';
import { wsService } from '../services/websocketService';
import type { MyProfile, PrivacySettings } from '../types';

interface AuthState {
  isHydrated: boolean;
  isAuthenticated: boolean;
  profile: MyProfile | null;
  pendingRecoveryCodes: string[] | null;
  hydrate: () => Promise<void>;
  register: (payload: {
    fullName: string;
    age: number;
    gender: string;
    username: string;
    password: string;
    bio?: string;
    country?: string;
    preferredLanguage?: string;
  }) => Promise<string[]>;
  login: (username: string, password: string) => Promise<void>;
  logout: () => Promise<void>;
  refreshProfile: () => Promise<void>;
  updateProfile: (payload: Partial<Pick<MyProfile, 'fullName' | 'age' | 'gender' | 'bio' | 'country' | 'preferredLanguage' | 'avatarUrl'>>) => Promise<void>;
  updatePrivacy: (privacy: PrivacySettings) => Promise<void>;
  clearRecoveryCodes: () => void;
}

export const useAuthStore = create<AuthState>((set, get) => ({
  isHydrated: false,
  isAuthenticated: false,
  profile: null,
  pendingRecoveryCodes: null,

  hydrate: async () => {
    await hydrateServerUrls();
    const tokens = await secureStorage.getTokens();
    if (!tokens?.accessToken) {
      set({ isHydrated: true, isAuthenticated: false, profile: null });
      return;
    }
    setAccessToken(tokens.accessToken);
    try {
      const profile = await api.getMe();
      set({ isHydrated: true, isAuthenticated: true, profile });
      registerPushNotifications();
    } catch {
      await secureStorage.clearTokens();
      setAccessToken(null);
      set({ isHydrated: true, isAuthenticated: false, profile: null });
    }
  },

  register: async (payload) => {
    const res = await api.register({
      ...payload,
      deviceName: Platform.OS === 'ios' ? 'iPhone' : 'Android Device',
      devicePlatform: Platform.OS.toUpperCase(),
    });
    await secureStorage.saveTokens({ accessToken: res.accessToken, refreshToken: res.refreshToken });
    setAccessToken(res.accessToken);

    const keyPair = await cryptoService.ensureIdentityKeys();
    await api.registerDeviceKey(keyPair.keyId, keyPair.publicKey, Platform.OS);

    const profile = await api.getMe();
    set({
      isAuthenticated: true,
      profile,
      pendingRecoveryCodes: res.recoveryCodes ?? null,
    });
    registerPushNotifications();
    return res.recoveryCodes ?? [];
  },

  login: async (username, password) => {
    const res = await api.login(
      username,
      password,
      Platform.OS === 'ios' ? 'iPhone' : 'Android Device',
      Platform.OS.toUpperCase(),
    );
    await secureStorage.saveTokens({ accessToken: res.accessToken, refreshToken: res.refreshToken });
    setAccessToken(res.accessToken);

    const keyPair = await cryptoService.ensureIdentityKeys();
    await api.registerDeviceKey(keyPair.keyId, keyPair.publicKey, Platform.OS);

    const profile = await api.getMe();
    set({ isAuthenticated: true, profile });
    registerPushNotifications();
  },

  logout: async () => {
    const tokens = await secureStorage.getTokens();
    try {
      await api.logout(tokens?.refreshToken);
    } catch {
      // Proceed clearing local state regardless
    }
    wsService.disconnect();
    await secureStorage.clearTokens();
    setAccessToken(null);
    set({ isAuthenticated: false, profile: null, pendingRecoveryCodes: null });
  },

  refreshProfile: async () => {
    const profile = await api.getMe();
    set({ profile });
  },

  updateProfile: async (payload) => {
    const updated = await api.updateMe(payload);
    set({ profile: updated });
  },

  updatePrivacy: async (privacy) => {
    const updated = await api.updatePrivacy(privacy);
    const current = get().profile;
    if (current) {
      set({ profile: { ...current, privacy: updated } });
    }
  },

  clearRecoveryCodes: () => set({ pendingRecoveryCodes: null }),
}));
