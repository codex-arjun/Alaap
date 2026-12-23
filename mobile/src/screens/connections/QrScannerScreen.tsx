import React, { useState } from 'react';
import { Alert, StyleSheet, Text, View } from 'react-native';
import { Camera, useCameraDevice, useCodeScanner } from 'react-native-vision-camera';
import { api } from '../../api/client';
import { Avatar, PrimaryButton, Screen } from '../../components/UI';
import { colors, radius, spacing } from '../../theme/tokens';
import type { PublicProfile } from '../../types';

export function QrScannerScreen({ navigation }: any) {
  const device = useCameraDevice('back');
  const [found, setFound] = useState<PublicProfile | null>(null);
  const [scanned, setScanned] = useState(false);

  const codeScanner = useCodeScanner({
    codeTypes: ['qr'],
    onCodeScanned: async (codes) => {
      if (scanned || codes.length === 0) return;
      const value = codes[0]?.value;
      if (!value) return;
      setScanned(true);
      try {
        const profile = await api.lookupQr(value);
        setFound(profile);
      } catch (err: any) {
        Alert.alert('Invalid QR', err.response?.data?.message || 'Could not resolve QR code', [
          { text: 'Retry', onPress: () => setScanned(false) },
        ]);
      }
    },
  });

  const sendRequest = async () => {
    if (!found) return;
    try {
      await api.sendConnectionRequest(found.id, 'QR');
      Alert.alert('Sent', `Connection request sent to @${found.username}`);
      navigation.goBack();
    } catch (err: any) {
      Alert.alert('Failed', err.response?.data?.message || 'Unable to send request');
    }
  };

  return (
    <Screen>
      {!found ? (
        <View style={{ flex: 1 }}>
          {device ? (
            <Camera style={StyleSheet.absoluteFill} device={device} isActive={!scanned} codeScanner={codeScanner} />
          ) : (
            <View style={styles.fallback}>
              <Text style={styles.sub}>Camera unavailable on this device or simulator.</Text>
              <PrimaryButton title="Enter Connection Code Instead" onPress={() => navigation.replace('EnterCode')} />
            </View>
          )}
          <View style={styles.overlay}>
            <View style={styles.frame} />
            <Text style={styles.hint}>Align another user's Alaap QR code inside the frame</Text>
          </View>
        </View>
      ) : (
        <View style={styles.cardWrap}>
          <View style={styles.card}>
            <Avatar name={found.fullName} size={68} />
            <Text style={styles.name}>{found.fullName}</Text>
            <Text style={styles.username}>@{found.username}</Text>
            <View style={{ width: '100%', marginTop: 20, gap: 10 }}>
              <PrimaryButton title="Send Connection Request" onPress={sendRequest} />
              <PrimaryButton title="Scan Another" variant="secondary" onPress={() => { setFound(null); setScanned(false); }} />
            </View>
          </View>
        </View>
      )}
    </Screen>
  );
}

const styles = StyleSheet.create({
  fallback: { flex: 1, justifyContent: 'center', padding: spacing.xl, gap: 16 },
  overlay: { ...StyleSheet.absoluteFillObject, justifyContent: 'center', alignItems: 'center' },
  frame: { width: 240, height: 240, borderRadius: 24, borderWidth: 3, borderColor: colors.primary },
  hint: { color: '#FFF', marginTop: 20, backgroundColor: 'rgba(0,0,0,0.6)', paddingHorizontal: 14, paddingVertical: 8, borderRadius: radius.full },
  cardWrap: { flex: 1, justifyContent: 'center', padding: spacing.xl },
  card: { backgroundColor: colors.surface, borderRadius: radius.xl, padding: spacing.xl, alignItems: 'center', borderWidth: 1, borderColor: colors.border },
  name: { fontSize: 22, fontWeight: '800', color: colors.text, marginTop: 12 },
  username: { fontSize: 14, color: colors.textSecondary, marginTop: 2 },
  sub: { color: colors.textSecondary, textAlign: 'center' },
});
