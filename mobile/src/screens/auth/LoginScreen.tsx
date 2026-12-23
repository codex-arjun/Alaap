import React, { useState } from 'react';
import { Alert, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { Field, PrimaryButton, Screen } from '../../components/UI';
import { useAuthStore } from '../../store/authStore';
import { colors, spacing } from '../../theme/tokens';

export function LoginScreen({ navigation }: any) {
  const login = useAuthStore((s) => s.login);
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);

  const onSubmit = async () => {
    if (!username.trim() || !password) {
      Alert.alert('Missing credentials', 'Enter your username and password.');
      return;
    }
    setLoading(true);
    try {
      await login(username.trim().toLowerCase(), password);
    } catch (err: any) {
      Alert.alert('Sign in failed', err.response?.data?.message || 'Invalid username or password');
    } finally {
      setLoading(false);
    }
  };

  return (
    <Screen>
      <View style={styles.wrap}>
        <Text style={styles.title}>Welcome Back</Text>
        <Text style={styles.subtitle}>Sign in using your private Alaap username.</Text>
        <Field label="Username" value={username} onChangeText={setUsername} autoCapitalize="none" placeholder="your_username" />
        <Field label="Password" value={password} onChangeText={setPassword} secureTextEntry placeholder="••••••••" />
        <PrimaryButton title="Sign In" onPress={onSubmit} loading={loading} />
        <TouchableOpacity onPress={() => navigation.navigate('Recovery')} style={styles.link}>
          <Text style={styles.linkText}>Forgot password? Use a recovery code</Text>
        </TouchableOpacity>
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  wrap: { flex: 1, justifyContent: 'center', padding: spacing.xl },
  title: { fontSize: 28, fontWeight: '800', color: colors.text, marginBottom: 6 },
  subtitle: { fontSize: 14, color: colors.textSecondary, marginBottom: 24 },
  link: { marginTop: 18, alignItems: 'center' },
  linkText: { color: colors.primaryLight, fontSize: 13, fontWeight: '600' },
});
