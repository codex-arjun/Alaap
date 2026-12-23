import React, { useEffect } from 'react';
import { createBottomTabNavigator } from '@react-navigation/bottom-tabs';
import { DarkTheme, NavigationContainer } from '@react-navigation/native';
import { createNativeStackNavigator } from '@react-navigation/native-stack';
import { secureStorage } from '../services/secureStorage';
import { webrtcService } from '../services/webrtcService';
import { wsService } from '../services/websocketService';
import { useAuthStore } from '../store/authStore';
import { useCallStore } from '../store/callStore';
import { useChatStore } from '../store/chatStore';
import { colors } from '../theme/tokens';

import { LoginScreen } from '../screens/auth/LoginScreen';
import { RecoveryScreen } from '../screens/auth/RecoveryScreen';
import { RegisterScreen } from '../screens/auth/RegisterScreen';
import { ServerSettingsScreen } from '../screens/auth/ServerSettingsScreen';
import { SplashScreen } from '../screens/auth/SplashScreen';
import { WelcomeScreen } from '../screens/auth/WelcomeScreen';
import { CallHistoryScreen } from '../screens/calls/CallHistoryScreen';
import { VideoCallScreen } from '../screens/calls/VideoCallScreen';
import { VoiceCallScreen } from '../screens/calls/VoiceCallScreen';
import { ChatListScreen } from '../screens/chats/ChatListScreen';
import { DirectChatScreen } from '../screens/chats/DirectChatScreen';
import { GroupChatScreen } from '../screens/chats/GroupChatScreen';
import { NewGroupScreen } from '../screens/chats/NewGroupScreen';
import { ConnectionRequestsScreen } from '../screens/connections/ConnectionRequestsScreen';
import { ContactsScreen } from '../screens/connections/ContactsScreen';
import { EnterCodeScreen } from '../screens/connections/EnterCodeScreen';
import { MyQrCodeScreen } from '../screens/connections/MyQrCodeScreen';
import { QrScannerScreen } from '../screens/connections/QrScannerScreen';
import { SearchUsersScreen } from '../screens/connections/SearchUsersScreen';
import { AppSettingsScreen } from '../screens/profile/AppSettingsScreen';
import { BlockedUsersScreen } from '../screens/profile/BlockedUsersScreen';
import { EditProfileScreen } from '../screens/profile/EditProfileScreen';
import { NotificationsScreen } from '../screens/profile/NotificationsScreen';
import { PrivacySettingsScreen } from '../screens/profile/PrivacySettingsScreen';
import { ProfileScreen } from '../screens/profile/ProfileScreen';

const Stack = createNativeStackNavigator();
const Tab = createBottomTabNavigator();

const NavTheme = {
  ...DarkTheme,
  colors: {
    ...DarkTheme.colors,
    background: colors.bg,
    card: colors.surface,
    text: colors.text,
    border: colors.border,
    primary: colors.primary,
  },
};

function MainTabs() {
  return (
    <Tab.Navigator
      screenOptions={{
        headerShown: false,
        tabBarStyle: { backgroundColor: colors.surface, borderTopColor: colors.border },
        tabBarActiveTintColor: colors.primaryLight,
        tabBarInactiveTintColor: colors.textMuted,
      }}
    >
      <Tab.Screen name="Chats" component={ChatListScreen} />
      <Tab.Screen name="Contacts" component={ContactsScreen} />
      <Tab.Screen name="Calls" component={CallHistoryScreen} />
      <Tab.Screen name="Profile" component={ProfileScreen} />
    </Tab.Navigator>
  );
}

export function RootNavigator() {
  const { isHydrated, isAuthenticated, pendingRecoveryCodes } = useAuthStore();
  const { ingestIncomingMessage, setTyping, updatePresence } = useChatStore();
  const setActiveCall = useCallStore((s) => s.setActiveCall);

  useEffect(() => {
    if (!isAuthenticated) {
      wsService.disconnect();
      return;
    }
    secureStorage.getTokens().then((tokens) => {
      if (!tokens?.accessToken) return;
      wsService.connect(tokens.accessToken, {
        onMessage: (msg) => ingestIncomingMessage(msg),
        onTyping: (ev) => setTyping(ev.conversationId, ev.typing),
        onPresence: (ev) => updatePresence(ev.userId, ev.online),
        onCallSignal: (ev) => {
          if (ev.signalType === 'ANSWER') {
            webrtcService.handleRemoteAnswer(ev.payload);
          } else if (ev.signalType === 'ICE_CANDIDATE') {
            webrtcService.handleRemoteIceCandidate(ev.payload);
          } else if (ev.signalType === 'END' || ev.signalType === 'REJECT') {
            webrtcService.endCall(false);
            setActiveCall(null);
          } else if (ev.signalType === 'INCOMING_CALL' && ev.caller) {
            setActiveCall({
              callId: ev.callId,
              peer: ev.caller,
              callType: ev.callType ?? 'VOICE',
              direction: 'INCOMING',
            });
          }
        },
      });
    });
    return () => wsService.disconnect();
  }, [isAuthenticated, ingestIncomingMessage, setTyping, updatePresence, setActiveCall]);

  if (!isHydrated) {
    return <SplashScreen />;
  }

  return (
    <NavigationContainer theme={NavTheme}>
      <Stack.Navigator
        screenOptions={{
          headerStyle: { backgroundColor: colors.surface },
          headerTintColor: colors.text,
          headerTitleStyle: { fontWeight: '700' },
        }}
      >
        {!isAuthenticated || (pendingRecoveryCodes && pendingRecoveryCodes.length > 0) ? (
          <>
            <Stack.Screen name="Welcome" component={WelcomeScreen} options={{ headerShown: false }} />
            <Stack.Screen name="Register" component={RegisterScreen} options={{ title: 'Create Account' }} />
            <Stack.Screen name="Login" component={LoginScreen} options={{ title: 'Sign In' }} />
            <Stack.Screen name="Recovery" component={RecoveryScreen} options={{ title: 'Recover Account' }} />
            <Stack.Screen name="ServerSettings" component={ServerSettingsScreen} options={{ title: 'Server Settings' }} />
          </>
        ) : (
          <>
            <Stack.Screen name="Home" component={MainTabs} options={{ headerShown: false }} />
            <Stack.Screen name="DirectChat" component={DirectChatScreen} />
            <Stack.Screen name="GroupChat" component={GroupChatScreen} />
            <Stack.Screen name="NewGroup" component={NewGroupScreen} options={{ title: 'New Group' }} />
            <Stack.Screen name="MyQrCode" component={MyQrCodeScreen} options={{ title: 'My QR Code' }} />
            <Stack.Screen name="QrScanner" component={QrScannerScreen} options={{ title: 'Scan QR Code' }} />
            <Stack.Screen name="EnterCode" component={EnterCodeScreen} options={{ title: 'Connection Code' }} />
            <Stack.Screen name="SearchUsers" component={SearchUsersScreen} options={{ title: 'Find Username' }} />
            <Stack.Screen name="ConnectionRequests" component={ConnectionRequestsScreen} options={{ title: 'Requests' }} />
            <Stack.Screen name="VoiceCall" component={VoiceCallScreen} options={{ headerShown: false }} />
            <Stack.Screen name="VideoCall" component={VideoCallScreen} options={{ headerShown: false }} />
            <Stack.Screen name="EditProfile" component={EditProfileScreen} options={{ title: 'Edit Profile' }} />
            <Stack.Screen name="PrivacySettings" component={PrivacySettingsScreen} options={{ title: 'Privacy' }} />
            <Stack.Screen name="BlockedUsers" component={BlockedUsersScreen} options={{ title: 'Blocked Users' }} />
            <Stack.Screen name="Notifications" component={NotificationsScreen} options={{ title: 'Notifications' }} />
            <Stack.Screen name="AppSettings" component={AppSettingsScreen} options={{ title: 'Settings' }} />
          </>
        )}
      </Stack.Navigator>
    </NavigationContainer>
  );
}
