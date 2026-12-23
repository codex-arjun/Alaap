import React from 'react';
import { Alert, ScrollView, StyleSheet, Text, View } from 'react-native';
import { api } from '../../api/client';
import { PrimaryButton, Screen } from '../../components/UI';
import { useAuthStore } from '../../store/authStore';
import { colors, radius, spacing } from '../../theme/tokens';

export function AppSettingsScreen() {
  const { logout } = useAuthStore();

  const confirmDelete = () => {
    Alert.alert(
      'Delete Account',
      'This permanently anonymizes your identity, signs out all devices, and invalidates your QR code. Continue?',
      [
        { text: 'Cancel', style: 'cancel' },
        {
          text: 'Delete Account',
          style: 'destructive',
          onPress: async () => {
            await api.deleteAccount();
            await logout();
          },
        },
      ],
    );
  };

  return (
    <Screen>
      <ScrollView contentContainerStyle={{ padding: spacing.lg, gap: 16 }}>
        <View style={styles.card}>
          <Text style={styles.title}>Security & Encryption</Text>
          <Text style={styles.body}>
            End-to-end encryption keys are stored strictly on your device keychain. Alaap servers cannot read your messages, media, or calls.
          </Text>
        </View>
        <View style={styles.card}>
          <Text style={styles.title}>Danger Zone</Text>
          <Text style={styles.body}>Delete your Alaap account and release your username.</Text>
          <View style={{ marginTop: 12 }}>
            <PrimaryButton title="Delete My Account" variant="danger" onPress={confirmDelete} />
          </View>
        </View>
      </ScrollView>
    </Screen>
  );
}

const styles = StyleSheet.create({
  card: { backgroundColor: colors.surface, borderRadius: radius.lg, borderWidth: 1, borderColor: colors.border, padding: spacing.lg },
  title: { color: colors.text, fontSize: 16, fontWeight: '700', marginBottom: 6 },
  body: { color: colors.textSecondary, fontSize: 13, lineHeight: 20 },
});
