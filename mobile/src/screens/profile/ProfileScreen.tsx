import React from 'react';
import { ScrollView, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { Avatar, PrimaryButton, Screen } from '../../components/UI';
import { useAuthStore } from '../../store/authStore';
import { colors, radius, spacing } from '../../theme/tokens';

export function ProfileScreen({ navigation }: any) {
  const { profile, logout } = useAuthStore();
  if (!profile) return null;

  const items = [
    { label: 'My QR Code & Identity', screen: 'MyQrCode' },
    { label: 'Edit Profile', screen: 'EditProfile' },
    { label: 'Privacy Settings', screen: 'PrivacySettings' },
    { label: 'Blocked Users', screen: 'BlockedUsers' },
    { label: 'Notifications', screen: 'Notifications' },
    { label: 'Application Settings', screen: 'AppSettings' },
  ];

  return (
    <Screen>
      <ScrollView contentContainerStyle={styles.container}>
        <View style={styles.hero}>
          <Avatar name={profile.fullName} size={72} online />
          <Text style={styles.name}>{profile.fullName}</Text>
          <Text style={styles.username}>@{profile.username}</Text>
          <View style={styles.codePill}>
            <Text style={styles.codeLabel}>CONNECTION CODE</Text>
            <Text style={styles.codeValue}>{profile.connectionCode}</Text>
          </View>
          {profile.bio ? <Text style={styles.bio}>{profile.bio}</Text> : null}
        </View>

        <View style={styles.menu}>
          {items.map((it) => (
            <TouchableOpacity
              key={it.screen}
              style={styles.menuRow}
              onPress={() => navigation.navigate(it.screen)}
            >
              <Text style={styles.menuLabel}>{it.label}</Text>
              <Text style={styles.chevron}>›</Text>
            </TouchableOpacity>
          ))}
        </View>

        <PrimaryButton title="Sign Out" variant="danger" onPress={logout} />
      </ScrollView>
    </Screen>
  );
}

const styles = StyleSheet.create({
  container: { padding: spacing.lg, paddingBottom: 40 },
  hero: { alignItems: 'center', paddingVertical: spacing.lg },
  name: { color: colors.text, fontSize: 22, fontWeight: '800', marginTop: 12 },
  username: { color: colors.textSecondary, fontSize: 14, marginTop: 2 },
  codePill: {
    marginTop: 14, backgroundColor: colors.surface, borderRadius: radius.md,
    borderWidth: 1, borderColor: colors.primary, paddingHorizontal: 18, paddingVertical: 10, alignItems: 'center',
  },
  codeLabel: { color: colors.textMuted, fontSize: 10, fontWeight: '700', letterSpacing: 1 },
  codeValue: { color: colors.primaryLight, fontSize: 16, fontWeight: '800', fontFamily: 'monospace', marginTop: 2 },
  bio: { color: colors.textSecondary, fontSize: 13, marginTop: 12, textAlign: 'center' },
  menu: {
    backgroundColor: colors.surface, borderRadius: radius.lg,
    borderWidth: 1, borderColor: colors.border, marginVertical: spacing.lg, overflow: 'hidden',
  },
  menuRow: {
    flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center',
    paddingHorizontal: spacing.lg, paddingVertical: 15,
    borderBottomWidth: 1, borderBottomColor: colors.border,
  },
  menuLabel: { color: colors.text, fontSize: 15, fontWeight: '600' },
  chevron: { color: colors.textMuted, fontSize: 20 },
});
