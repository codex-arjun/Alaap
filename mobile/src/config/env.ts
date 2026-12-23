import { secureStorage } from '../services/secureStorage';

export const ENV = {
  API_BASE_URL: 'http://192.168.1.13:8090/api/v1',
  WS_URL: 'ws://192.168.1.13:8090/ws',
};

let currentApiBaseUrl = ENV.API_BASE_URL;
let currentWsUrl = ENV.WS_URL;

export function getApiBaseUrl(): string {
  return currentApiBaseUrl;
}

export function getWsUrl(): string {
  return currentWsUrl;
}

export async function hydrateServerUrls(): Promise<{ apiBaseUrl: string; wsUrl: string }> {
  const saved = await secureStorage.getServerConfig();
  if (saved?.apiBaseUrl && saved?.wsUrl) {
    currentApiBaseUrl = saved.apiBaseUrl;
    currentWsUrl = saved.wsUrl;
  }
  return { apiBaseUrl: currentApiBaseUrl, wsUrl: currentWsUrl };
}

export async function updateServerUrls(apiBaseUrl: string, wsUrl?: string): Promise<void> {
  const cleanApi = apiBaseUrl.trim().replace(/\/+$/, '');
  const derivedWs =
    wsUrl && wsUrl.trim()
      ? wsUrl.trim()
      : cleanApi
          .replace(/^https:/, 'wss:')
          .replace(/^http:/, 'ws:')
          .replace(/\/api\/v1$/, '') + '/ws';
  currentApiBaseUrl = cleanApi;
  currentWsUrl = derivedWs;
  await secureStorage.saveServerConfig({ apiBaseUrl: cleanApi, wsUrl: derivedWs });
}
