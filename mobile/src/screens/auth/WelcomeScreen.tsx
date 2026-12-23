import React from 'react';
import { StyleSheet, Text, View } from 'react-native';
import { PrimaryButton, Screen } from '../../components/UI';
import { colors, spacing } from '../../theme/tokens';

export function WelcomeScreen({ navigation }: any) {
  return (
    <Screen>
      <View style={styles.wrap}>
        <View style={styles.badge}>
          <Text style={styles.badgeText}>NO EMAIL · NO PHONE NUMBER</Text>
        </View>
        <Text style={styles.title}>Private conversations, built around your identity.</Text>
        <Text style={styles.desc}>
          Alaap gives you a unique connection code, personal QR identity, end-to-end encrypted chat,
          and WebRTC voice & video calls — without ever asking for your email or mobile number.
        </Text>
        <View style={styles.actions}>
          <PrimaryButton title="Create Private Account" onPress={() => navigation.navigate('Register')} />
          <View style={{ height: 12 }} />
          <PrimaryButton title="Sign In with Username" variant="secondary" onPress={() => navigation.navigate('Login')} />
          <View style={{ height: 12 }} />
          <PrimaryButton title="Server Settings (Backend URL)" variant="secondary" onPress={() => navigation.navigate('ServerSettings')} />
        </View>
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  wrap: { flex: 1, justifyContent: 'center', padding: spacing.xl },
  badge: {
    alignSelf: 'flex-start', paddingHorizontal: 12, paddingVertical: 6, borderRadius: 99,
    backgroundColor: colors.primaryMuted, borderWidth: 1, borderColor: colors.primary, marginBottom: 20,
  },
  badgeText: { color: colors.primaryLight, fontSize: 11, fontWeight: '700', letterSpacing: 0.8 },
  title: { fontSize: 30, fontWeight: '800', color: colors.text, lineHeight: 38, marginBottom: 14 },
  desc: { fontSize: 15, color: colors.textSecondary, lineHeight: 23, marginBottom: 32 },
  actions: { width: '100%' },
});
