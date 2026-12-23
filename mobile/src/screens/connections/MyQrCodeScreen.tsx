import React, { useState } from 'react';
import { Alert, StyleSheet, Text, View } from 'react-native';
import QRCode from 'react-native-qrcode-svg';
import { api } from '../../api/client';
import { PrimaryButton, Screen } from '../../components/UI';
import { useAuthStore } from '../../store/authStore';
import { colors, radius, spacing } from '../../theme/tokens';

export function MyQrCodeScreen() {
  const { profile, refreshProfile } = useAuthStore();
  const [rotating, setRotating] = useState(false);

  if (!profile) return null;
  const payload = `alaap://connect?t=${profile.qrToken}`;

  const rotate = async () => {
    setRotating(true);
    try {
      await api.rotateConnectionCode();
      await refreshProfile();
      Alert.alert('Rotated', 'Your old QR code and connection code have been invalidated.');
    } finally {
      setRotating(false);
    }
  };

  return (
    <Screen>
      <View style={styles.container}>
        <Text style={styles.title}>Your Private QR Identity</Text>
        <Text style={styles.sub}>
          Contains only an opaque random token — never your password, age, gender, or login token.
        </Text>
        <View style={styles.qrCard}>
          <QRCode value={payload} size={220} backgroundColor="#FFFFFF" color="#0F172A" />
        </View>
        <Text style={styles.codeLabel}>HUMAN-READABLE CODE</Text>
        <Text style={styles.code}>{profile.connectionCode}</Text>
        <View style={{ width: '100%', marginTop: 24 }}>
          <PrimaryButton title="Rotate QR & Connection Code" variant="secondary" onPress={rotate} loading={rotating} />
        </View>
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, alignItems: 'center', justifyContent: 'center', padding: spacing.xl },
  title: { fontSize: 22, fontWeight: '800', color: colors.text },
  sub: { fontSize: 13, color: colors.textSecondary, textAlign: 'center', marginTop: 6, marginBottom: 24, lineHeight: 19 },
  qrCard: { backgroundColor: '#FFF', padding: 20, borderRadius: radius.xl, marginBottom: 20 },
  codeLabel: { fontSize: 11, fontWeight: '700', color: colors.textMuted, letterSpacing: 1 },
  code: { fontSize: 22, fontWeight: '800', color: colors.primaryLight, fontFamily: 'monospace', marginTop: 4 },
});
