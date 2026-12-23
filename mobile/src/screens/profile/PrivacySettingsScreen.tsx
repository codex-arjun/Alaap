import React, { useState } from 'react';
import { Alert, ScrollView, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { PrimaryButton, Screen } from '../../components/UI';
import { useAuthStore } from '../../store/authStore';
import { colors, radius, spacing } from '../../theme/tokens';
import type { PrivacySettings } from '../../types';

export function PrivacySettingsScreen({ navigation }: any) {
  const { profile, updatePrivacy } = useAuthStore();
  const [settings, setSettings] = useState<PrivacySettings>(
    profile?.privacy ?? {
      profileVisibility: 'EVERYONE',
      ageVisibility: 'PRIVATE',
      genderVisibility: 'PRIVATE',
      onlineStatusVisibility: 'CONNECTIONS',
      lastSeenVisibility: 'CONNECTIONS',
      connectionRequestPolicy: 'EVERYONE',
      callPolicy: 'CONNECTIONS',
    },
  );
  const [saving, setSaving] = useState(false);

  const cycle = <K extends keyof PrivacySettings>(key: K, options: PrivacySettings[K][]) => {
    const idx = options.indexOf(settings[key]);
    setSettings((s) => ({ ...s, [key]: options[(idx + 1) % options.length] }));
  };

  const save = async () => {
    setSaving(true);
    try {
      await updatePrivacy(settings);
      Alert.alert('Updated', 'Your privacy preferences are saved.');
      navigation.goBack();
    } finally {
      setSaving(false);
    }
  };

  const rows: Array<{ label: string; value: string; onPress: () => void }> = [
    { label: 'Who can see profile', value: settings.profileVisibility, onPress: () => cycle('profileVisibility', ['EVERYONE', 'CONNECTIONS', 'NOBODY']) },
    { label: 'Who can see age', value: settings.ageVisibility, onPress: () => cycle('ageVisibility', ['PRIVATE', 'CONNECTIONS', 'EVERYONE']) },
    { label: 'Who can see gender', value: settings.genderVisibility, onPress: () => cycle('genderVisibility', ['PRIVATE', 'CONNECTIONS', 'EVERYONE']) },
    { label: 'Who can see online status', value: settings.onlineStatusVisibility, onPress: () => cycle('onlineStatusVisibility', ['CONNECTIONS', 'EVERYONE', 'NOBODY']) },
    { label: 'Who can see last seen', value: settings.lastSeenVisibility, onPress: () => cycle('lastSeenVisibility', ['CONNECTIONS', 'EVERYONE', 'NOBODY']) },
    { label: 'Who can send requests', value: settings.connectionRequestPolicy, onPress: () => cycle('connectionRequestPolicy', ['EVERYONE', 'CODE_ONLY', 'NOBODY']) },
    { label: 'Who can call me', value: settings.callPolicy, onPress: () => cycle('callPolicy', ['CONNECTIONS', 'NOBODY']) },
  ];

  return (
    <Screen>
      <ScrollView contentContainerStyle={{ padding: spacing.lg }}>
        <Text style={styles.hint}>Tap any row to cycle visibility. Age & gender default to PRIVATE.</Text>
        <View style={styles.card}>
          {rows.map((r) => (
            <TouchableOpacity key={r.label} style={styles.row} onPress={r.onPress}>
              <Text style={styles.label}>{r.label}</Text>
              <Text style={styles.value}>{r.value}</Text>
            </TouchableOpacity>
          ))}
        </View>
        <PrimaryButton title="Save Privacy Settings" onPress={save} loading={saving} />
      </ScrollView>
    </Screen>
  );
}

const styles = StyleSheet.create({
  hint: { color: colors.textSecondary, fontSize: 12, marginBottom: 14 },
  card: { backgroundColor: colors.surface, borderRadius: radius.lg, borderWidth: 1, borderColor: colors.border, marginBottom: 20 },
  row: {
    flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center',
    padding: spacing.lg, borderBottomWidth: 1, borderBottomColor: colors.border,
  },
  label: { color: colors.text, fontSize: 14, fontWeight: '600' },
  value: { color: colors.primaryLight, fontSize: 12, fontWeight: '800' },
});
