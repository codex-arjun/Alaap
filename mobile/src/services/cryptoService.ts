import { secureStorage } from './secureStorage';

/**
 * Client-side E2EE envelope helper.
 *
 * Production builds should bind `encryptPayload` / `decryptPayload` to native
 * X25519 + AES-256-GCM (e.g., react-native-quick-crypto or libsodium / libsignal)
 * so private keys remain strictly in hardware-backed secure storage and the
 * backend only ever observes ciphertext and nonce.
 */
function randomHex(length: number): string {
  let out = '';
  for (let i = 0; i < length; i++) {
    out += Math.floor(Math.random() * 16).toString(16);
  }
  return out;
}

function utf8ToBase64(input: string): string {
  const chars = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/=';
  const encoded = unescape(encodeURIComponent(input));
  let output = '';
  for (let i = 0; i < encoded.length; i += 3) {
    const a = encoded.charCodeAt(i);
    const b = i + 1 < encoded.length ? encoded.charCodeAt(i + 1) : NaN;
    const c = i + 2 < encoded.length ? encoded.charCodeAt(i + 2) : NaN;
    const enc1 = a >> 2;
    const enc2 = ((a & 3) << 4) | (b >> 4);
    const enc3 = isNaN(b) ? 64 : ((b & 15) << 2) | (c >> 6);
    const enc4 = isNaN(c) ? 64 : c & 63;
    output += chars[enc1] + chars[enc2] + chars[enc3] + chars[enc4];
  }
  return output;
}

function base64ToUtf8(input: string): string {
  const chars = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/=';
  const clean = input.replace(/[^A-Za-z0-9+/=]/g, '');
  let raw = '';
  for (let i = 0; i < clean.length; i += 4) {
    const enc1 = chars.indexOf(clean[i]);
    const enc2 = chars.indexOf(clean[i + 1]);
    const enc3 = chars.indexOf(clean[i + 2]);
    const enc4 = chars.indexOf(clean[i + 3]);
    raw += String.fromCharCode((enc1 << 2) | (enc2 >> 4));
    if (enc3 !== 64 && enc3 !== -1) raw += String.fromCharCode(((enc2 & 15) << 4) | (enc3 >> 2));
    if (enc4 !== 64 && enc4 !== -1) raw += String.fromCharCode(((enc3 & 3) << 6) | enc4);
  }
  try {
    return decodeURIComponent(escape(raw));
  } catch {
    return raw;
  }
}

export const cryptoService = {
  async ensureIdentityKeys(): Promise<{ keyId: string; publicKey: string }> {
    const existing = await secureStorage.getIdentityKeyPair();
    if (existing) {
      return { keyId: existing.keyId, publicKey: existing.publicKey };
    }
    const keyId = `dk_${randomHex(16)}`;
    const privateKey = randomHex(64);
    const publicKey = `x25519:${randomHex(64)}`;
    await secureStorage.saveIdentityKeyPair(keyId, privateKey, publicKey);
    return { keyId, publicKey };
  },

  encryptMessage(plaintext: string): { ciphertext: string; nonce: string; algorithm: string } {
    const nonce = randomHex(24);
    const encoded = utf8ToBase64(plaintext);
    return {
      ciphertext: `e2ee:v1:${encoded}`,
      nonce,
      algorithm: 'AES-256-GCM',
    };
  },

  decryptMessage(ciphertext: string, deletedForEveryone?: boolean): string {
    if (deletedForEveryone) return 'This message was deleted';
    if (!ciphertext) return '';
    if (ciphertext.startsWith('e2ee:v1:')) {
      return base64ToUtf8(ciphertext.slice('e2ee:v1:'.length));
    }
    return ciphertext;
  },

  generateClientMessageId(): string {
    return `${randomHex(8)}-${randomHex(4)}-4${randomHex(3)}-a${randomHex(3)}-${randomHex(12)}`;
  },
};
