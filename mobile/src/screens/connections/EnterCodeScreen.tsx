import React, { useState } from 'react';
import { Alert, StyleSheet, Text, View } from 'react-native';
import { api } from '../../api/client';
import { Avatar, Field, PrimaryButton, Screen } from '../../components/UI';
import { colors, radius, spacing } from '../../theme/tokens';
import type { PublicProfile } from '../../types';

export function EnterCodeScreen({ navigation }: any) {
  const [code, setCode] = useState('');
  const [found, setFound] = useState<PublicProfile | null>(null);
  const [loading, setLoading] = useState(false);

  const search = async () => {
    setLoading(true);
    setFound(null);
    try {
      const profile = await api.lookupCode(code.trim().toUpperCase());
      setFound(profile);
    } catch (err: any) {
      Alert.alert('Not found', err.response?.data?.message || 'No user found for that connection code');
    } finally {
      setLoading(false);
    }
  };

  const connect = async () => {
    if (!found) return;
    try {
      await api.sendConnectionRequest(found.id, 'CODE');
      Alert.alert('Request sent', `Connection request sent to @${found.username}`);
      navigation.goBack();
    } catch (err: any) {
      Alert.alert('Error', err.response?.data?.message || 'Could not send request');
    }
  };

  return (
    <Screen>
      <View style={styles.wrap}>
        <Text style={styles.title}>Enter Connection Code</Text>
        <Field label="Unique Code" value={code} onChangeText={setCode} autoCapitalize="characters" placeholder="ALP-XXXX-XXXX" />
        <PrimaryButton title="Find User" onPress={search} loading={loading} />
        {found && (
          <View style={styles.card}>
            <Avatar name={found.fullName} size={56} />
            <Text style={styles.name}>{found.fullName}</Text>
            <Text style={styles.username}>@{found.username}</Text>
            <Text style={styles.status}>Status: {found.connectionStatus}</Text>
            {found.connectionStatus === 'NONE' && (
              <View style={{ width: '100%', marginTop: 14 }}>
                <PrimaryButton title="Send Connection Request" onPress={connect} />
              </View>
            )}
          </View>
        )}
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  wrap: { flex: 1, padding: spacing.xl },
  title: { fontSize: 22, fontWeight: '800', color: colors.text, marginBottom: 16 },
  card: {
    marginTop: 24, backgroundColor: colors.surface, borderRadius: radius.lg,
    borderWidth: 1, borderColor: colors.border, padding: spacing.xl, alignItems: 'center',
  },
  name: { color: colors.text, fontSize: 18, fontWeight: '700', marginTop: 10 },
  username: { color: colors.textSecondary, fontSize: 13 },
  status: { color: colors.primaryLight, fontSize: 12, marginTop: 6 },
});
