import React, { useState } from 'react';
import { Alert, StyleSheet, Text, View } from 'react-native';
import { api } from '../../api/client';
import { Avatar, Field, PrimaryButton, Screen } from '../../components/UI';
import { colors, radius, spacing } from '../../theme/tokens';
import type { PublicProfile } from '../../types';

export function SearchUsersScreen({ navigation }: any) {
  const [username, setUsername] = useState('');
  const [found, setFound] = useState<PublicProfile | null>(null);
  const [loading, setLoading] = useState(false);

  const search = async () => {
    setLoading(true);
    setFound(null);
    try {
      const profile = await api.lookupUsername(username.trim().toLowerCase());
      setFound(profile);
    } catch (err: any) {
      Alert.alert('Not found', err.response?.data?.message || 'No matching exact username found');
    } finally {
      setLoading(false);
    }
  };

  const connect = async () => {
    if (!found) return;
    try {
      await api.sendConnectionRequest(found.id, 'USERNAME');
      Alert.alert('Request sent', `Sent to @${found.username}`);
      navigation.goBack();
    } catch (err: any) {
      Alert.alert('Error', err.response?.data?.message || 'Unable to send request');
    }
  };

  return (
    <Screen>
      <View style={styles.wrap}>
        <Text style={styles.title}>Search Exact Username</Text>
        <Field label="Username" value={username} onChangeText={setUsername} autoCapitalize="none" placeholder="exact_username" />
        <PrimaryButton title="Search" onPress={search} loading={loading} />
        {found && (
          <View style={styles.card}>
            <Avatar name={found.fullName} size={56} />
            <Text style={styles.name}>{found.fullName}</Text>
            <Text style={styles.username}>@{found.username}</Text>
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
});
