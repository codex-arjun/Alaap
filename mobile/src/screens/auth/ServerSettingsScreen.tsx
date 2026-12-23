import React, { useEffect, useState } from 'react';
import { Alert, ScrollView, StyleSheet, Text, View } from 'react-native';
import { Field, PrimaryButton, Screen } from '../../components/UI';
import { getApiBaseUrl, getWsUrl, updateServerUrls } from '../../config/env';
import { colors, radius, spacing } from '../../theme/tokens';

export function ServerSettingsScreen({ navigation }: any) {
  const [apiUrl, setApiUrl] = useState(getApiBaseUrl());
  const [wsUrl, setWsUrl] = useState(getWsUrl());
  const [testing, setTesting] = useState(false);

  useEffect(() => {
    setApiUrl(getApiBaseUrl());
    setWsUrl(getWsUrl());
  }, []);

  const save = async () => {
    if (!apiUrl.trim().startsWith('http://') && !apiUrl.trim().startsWith('https://')) {
      Alert.alert('Invalid URL', 'API URL must start with http:// or https://');
      return;
    }
    await updateServerUrls(apiUrl, wsUrl);
    Alert.alert('Saved', `Server updated to:\n${getApiBaseUrl()}`, [
      { text: 'OK', onPress: () => navigation.goBack() },
    ]);
  };

  const testConnection = async () => {
    const clean = apiUrl.trim().replace(/\/+$/, '').replace(/\/api\/v1$/, '');
    setTesting(true);
    try {
      const res = await fetch(`${clean}/actuator/health`);
      if (res.ok) {
        Alert.alert('Connected!', `Server responded HTTP ${res.status} (healthy).`);
      } else {
        Alert.alert('Server responded', `HTTP ${res.status} from ${clean}/actuator/health`);
      }
    } catch (e: any) {
      Alert.alert(
        'Cannot reach server',
        `Failed to connect to ${clean}/actuator/health.\n\nMake sure your backend is running and your phone is on the same Wi-Fi (or using a public HTTPS URL).`,
      );
    } finally {
      setTesting(false);
    }
  };

  return (
    <Screen>
      <ScrollView contentContainerStyle={styles.container}>
        <Text style={styles.title}>Backend Server URL</Text>
        <Text style={styles.note}>
          Point Alaap to your live cloud server (https://...) or your PC on the same Wi-Fi (e.g.
          http://192.168.1.13:8080/api/v1). No APK rebuild required.
        </Text>

        <Field
          label="REST API Base URL"
          value={apiUrl}
          onChangeText={setApiUrl}
          autoCapitalize="none"
          autoCorrect={false}
          placeholder="http://192.168.1.13:8080/api/v1"
        />
        <Field
          label="WebSocket URL (Optional — auto-derived)"
          value={wsUrl}
          onChangeText={setWsUrl}
          autoCapitalize="none"
          autoCorrect={false}
          placeholder="ws://192.168.1.13:8080/ws"
        />

        <View style={{ gap: 10, marginTop: 8 }}>
          <PrimaryButton title="Test Connection" variant="secondary" onPress={testConnection} loading={testing} />
          <PrimaryButton title="Save Server URL" onPress={save} />
        </View>

        <View style={styles.tipBox}>
          <Text style={styles.tipTitle}>Tip</Text>
          <Text style={styles.tipText}>
            If you use your PC Wi-Fi IP, allow TCP port 8080 through Windows Firewall so your phone can connect.
          </Text>
        </View>
      </ScrollView>
    </Screen>
  );
}

const styles = StyleSheet.create({
  container: { padding: spacing.xl },
  title: { fontSize: 24, fontWeight: '800', color: colors.text, marginBottom: 6 },
  note: { fontSize: 13, color: colors.textSecondary, marginBottom: 20, lineHeight: 20 },
  tipBox: {
    marginTop: 24, backgroundColor: colors.surface, borderRadius: radius.md,
    borderWidth: 1, borderColor: colors.border, padding: spacing.lg,
  },
  tipTitle: { color: colors.primaryLight, fontSize: 12, fontWeight: '700', marginBottom: 4, textTransform: 'uppercase' },
  tipText: { color: colors.textSecondary, fontSize: 12, lineHeight: 18 },
});
