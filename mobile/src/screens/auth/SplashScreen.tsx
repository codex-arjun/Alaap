import React, { useEffect } from 'react';
import { ActivityIndicator, StyleSheet, Text, View } from 'react-native';
import { colors } from '../../theme/tokens';
import { useAuthStore } from '../../store/authStore';

export function SplashScreen() {
  const hydrate = useAuthStore((s) => s.hydrate);
  useEffect(() => {
    hydrate();
  }, [hydrate]);

  return (
    <View style={styles.root}>
      <View style={styles.logo}>
        <Text style={styles.logoText}>A</Text>
      </View>
      <Text style={styles.title}>Alaap</Text>
      <Text style={styles.subtitle}>Private Identity Messaging</Text>
      <ActivityIndicator color={colors.primary} style={{ marginTop: 28 }} />
    </View>
  );
}

const styles = StyleSheet.create({
  root: { flex: 1, backgroundColor: colors.bg, alignItems: 'center', justifyContent: 'center' },
  logo: {
    width: 76, height: 76, borderRadius: 24,
    backgroundColor: colors.primaryMuted, borderWidth: 1.5, borderColor: colors.primary,
    alignItems: 'center', justifyContent: 'center', marginBottom: 16,
  },
  logoText: { fontSize: 36, fontWeight: '800', color: colors.primaryLight },
  title: { fontSize: 32, fontWeight: '800', color: colors.text, letterSpacing: 1 },
  subtitle: { fontSize: 13, color: colors.textSecondary, marginTop: 4 },
});
