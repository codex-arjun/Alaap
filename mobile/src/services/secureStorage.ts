import * as Keychain from 'react-native-keychain';

const SERVICE_TOKENS = 'app.alaap.tokens';
const SERVICE_E2EE_KEY = 'app.alaap.e2ee_identity';

export interface StoredTokens {
  accessToken: string;
  refreshToken: string;
}

export const secureStorage = {
  async saveTokens(tokens: StoredTokens): Promise<void> {
    await Keychain.setGenericPassword('tokens', JSON.stringify(tokens), {
      service: SERVICE_TOKENS,
      accessible: Keychain.ACCESSIBLE.AFTER_FIRST_UNLOCK_THIS_DEVICE_ONLY,
    });
  },

  async getTokens(): Promise<StoredTokens | null> {
    try {
      const creds = await Keychain.getGenericPassword({ service: SERVICE_TOKENS });
      if (!creds) return null;
      return JSON.parse(creds.password) as StoredTokens;
    } catch {
      return null;
    }
  },

  async clearTokens(): Promise<void> {
    await Keychain.resetGenericPassword({ service: SERVICE_TOKENS });
  },

  async saveIdentityKeyPair(keyId: string, privateKey: string, publicKey: string): Promise<void> {
    await Keychain.setGenericPassword(
      'identity',
      JSON.stringify({ keyId, privateKey, publicKey }),
      {
        service: SERVICE_E2EE_KEY,
        accessible: Keychain.ACCESSIBLE.WHEN_UNLOCKED_THIS_DEVICE_ONLY,
      },
    );
  },

  async getIdentityKeyPair(): Promise<{ keyId: string; privateKey: string; publicKey: string } | null> {
    try {
      const creds = await Keychain.getGenericPassword({ service: SERVICE_E2EE_KEY });
      if (!creds) return null;
      return JSON.parse(creds.password);
    } catch {
      return null;
    }
  },
};
