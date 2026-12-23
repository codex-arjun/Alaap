import React, { useState } from 'react';
import { Alert, StyleSheet, Text, View } from 'react-native';
import { api } from '../../api/client';
import { Field, PrimaryButton, Screen } from '../../components/UI';
import { colors, spacing } from '../../theme/tokens';

export function RecoveryScreen({ navigation }: any) {
  const [username, setUsername] = useState('');
  const [code, setCode] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [loading, setLoading] = useState(false);

  const submit = async () => {
    setLoading(true);
    try {
      await api.recoverPassword(username.trim().toLowerCase(), code.trim(), newPassword);
      Alert.alert('Password reset', 'Your password has been updated. Please sign in.', [
        { text: 'OK', onPress: () => navigation.navigate('Login') },
      ]);
    } catch (err: any) {
      Alert.alert('Recovery failed', err.response?.data?.message || 'Invalid username or recovery code');
    } finally {
      setLoading(false);
    }
  };

  return (
    <Screen>
      <View style={styles.wrap}>
        <Text style={styles.title}>Recover Account</Text>
        <Text style={styles.subtitle}>
          Enter one of the 8 recovery codes shown when you registered. Each code works once.
        </Text>
        <Field label="Username" value={username} onChangeText={setUsername} autoCapitalize="none" />
        <Field label="One-Time Recovery Code" value={code} onChangeText={setCode} autoCapitalize="characters" placeholder="XXXX-XXXX-XXXX" />
        <Field label="New Password" value={newPassword} onChangeText={setNewPassword} secureTextEntry placeholder="Minimum 8 characters" />
        <PrimaryButton title="Reset Password" onPress={submit} loading={loading} />
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  wrap: { flex: 1, justifyContent: 'center', padding: spacing.xl },
  title: { fontSize: 26, fontWeight: '800', color: colors.text, marginBottom: 6 },
  subtitle: { fontSize: 13, color: colors.textSecondary, marginBottom: 22, lineHeight: 20 },
});
