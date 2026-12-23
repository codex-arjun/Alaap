import { Platform } from 'react-native';
import messaging from '@react-native-firebase/messaging';
import { api } from '../api/client';

export async function registerPushNotifications(): Promise<void> {
  try {
    const status = await messaging().requestPermission();
    const enabled =
      status === messaging.AuthorizationStatus.AUTHORIZED ||
      status === messaging.AuthorizationStatus.PROVISIONAL;
    if (!enabled) return;

    const token = await messaging().getToken();
    if (token) {
      await api.registerFcmToken(token, Platform.OS === 'ios' ? 'IOS' : 'ANDROID');
    }

    messaging().onTokenRefresh(async (newToken) => {
      try {
        await api.registerFcmToken(newToken, Platform.OS === 'ios' ? 'IOS' : 'ANDROID');
      } catch {
        // Ignore transient network errors; retried on next launch
      }
    });
  } catch {
    // Gracefully skip when Firebase google-services.json / GoogleService-Info.plist is not yet configured
  }
}
