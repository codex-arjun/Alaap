/**
 * Pluggable E2EE Cipher Engine contract for Alaap mobile clients.
 *
 * Swap the default envelope codec with a native X25519 + AES-256-GCM provider
 * (e.g., `react-native-quick-crypto`, `libsodium`, or Signal Double Ratchet)
 * by calling `setCipherEngine(nativeEngine)` at app startup.
 */
export interface CipherEnvelope {
  ciphertext: string;
  nonce: string;
  algorithm: string;
  senderKeyId?: string;
}

export interface AlaapCipherEngine {
  readonly algorithm: string;
  generateIdentityKeyPair(): Promise<{ keyId: string; publicKey: string; privateKey: string }>;
  encrypt(plaintext: string, recipientPublicKey?: string, senderKeyId?: string): Promise<CipherEnvelope>;
  decrypt(envelope: CipherEnvelope, senderPublicKey?: string): Promise<string>;
}
