import { cryptoService } from '../src/services/cryptoService';

describe('cryptoService', () => {
  it('round-trips UTF-8 plaintext and emojis in E2EE envelope', () => {
    const sample = 'Hello Alaap 🔒 বাংলা العربية';
    const env = cryptoService.encryptMessage(sample);
    expect(env.ciphertext).toMatch(/^e2ee:v1:/);
    expect(env.nonce).toHaveLength(24);
    expect(env.algorithm).toBe('AES-256-GCM');
    expect(cryptoService.decryptMessage(env.ciphertext)).toBe(sample);
  });

  it('masks deleted-for-everyone messages', () => {
    expect(cryptoService.decryptMessage('e2ee:v1:abc', true)).toBe('This message was deleted');
  });

  it('generates valid UUID v4-shaped client message IDs', () => {
    const id = cryptoService.generateClientMessageId();
    expect(id).toMatch(/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-a[0-9a-f]{3}-[0-9a-f]{12}$/);
  });
});
