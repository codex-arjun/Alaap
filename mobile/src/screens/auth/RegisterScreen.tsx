import React, { useState } from 'react';
import { Alert, ScrollView, StyleSheet, Text, View } from 'react-native';
import { Field, PrimaryButton, Screen } from '../../components/UI';
import { getApiBaseUrl } from '../../config/env';
import { useAuthStore } from '../../store/authStore';
import { colors, radius, spacing } from '../../theme/tokens';

export function RegisterScreen({ navigation }: any) {
  const register = useAuthStore((s) => s.register);
  const pendingCodes = useAuthStore((s) => s.pendingRecoveryCodes);
  const clearRecoveryCodes = useAuthStore((s) => s.clearRecoveryCodes);

  const [fullName, setFullName] = useState('');
  const [age, setAge] = useState('');
  const [gender, setGender] = useState('');
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [bio, setBio] = useState('');
  const [country, setCountry] = useState('');
  const [language, setLanguage] = useState('en');
  const [loading, setLoading] = useState(false);

  if (pendingCodes && pendingCodes.length > 0) {
    return (
      <Screen>
        <ScrollView contentContainerStyle={styles.container}>
          <Text style={styles.title}>Save Your Recovery Codes</Text>
          <Text style={styles.note}>
            Because Alaap does not require email or phone, these 8 one-time codes are the only way
            to reset your password. Store them somewhere offline and safe — they are shown only once.
          </Text>
          <View style={styles.codeBox}>
            {pendingCodes.map((c) => (
              <Text key={c} style={styles.codeItem}>{c}</Text>
            ))}
          </View>
          <PrimaryButton title="I Have Saved My Codes — Enter Alaap" onPress={clearRecoveryCodes} />
        </ScrollView>
      </Screen>
    );
  }

  const submit = async () => {
    const parsedAge = Number(age);
    if (!fullName.trim() || !username.trim() || !password || !gender.trim() || !parsedAge) {
      Alert.alert('Missing fields', 'Please fill in all required identity fields.');
      return;
    }
    setLoading(true);
    try {
      await register({
        fullName: fullName.trim(),
        age: parsedAge,
        gender: gender.trim(),
        username: username.trim().toLowerCase(),
        password,
        bio: bio.trim() || undefined,
        country: country.trim() || undefined,
        preferredLanguage: language.trim() || 'en',
      });
    } catch (err: any) {
      const serverMsg = err.response?.data?.message;
      const detail = serverMsg
        ? serverMsg
        : `Cannot reach backend at:\n${getApiBaseUrl()}\n\nTap "Server Settings" to set your live server URL or PC Wi-Fi IP.`;
      Alert.alert('Registration failed', detail);
    } finally {
      setLoading(false);
    }
  };

  return (
    <Screen>
      <ScrollView contentContainerStyle={styles.container}>
        <Text style={styles.title}>Create Your Identity</Text>
        <Text style={styles.note}>No email or phone required. Age & gender are private by default.</Text>
        <Field label="Full Name *" value={fullName} onChangeText={setFullName} placeholder="Alice Rahman" />
        <Field label="Age *" value={age} onChangeText={setAge} keyboardType="number-pad" placeholder="25" />
        <Field label="Gender *" value={gender} onChangeText={setGender} placeholder="Female / Male / Non-binary" />
        <Field label="Username *" value={username} onChangeText={setUsername} autoCapitalize="none" placeholder="alice_r" />
        <Field label="Password *" value={password} onChangeText={setPassword} secureTextEntry placeholder="Minimum 8 characters" />
        <Field label="Bio (Optional)" value={bio} onChangeText={setBio} placeholder="A short line about you" />
        <Field label="Country (Optional)" value={country} onChangeText={setCountry} placeholder="Bangladesh" />
        <Field label="Preferred Language" value={language} onChangeText={setLanguage} autoCapitalize="none" placeholder="en" />
        <PrimaryButton title="Register" onPress={submit} loading={loading} />
        <View style={{ height: 12 }} />
        <PrimaryButton title="Already have an account? Sign In" variant="secondary" onPress={() => navigation.navigate('Login')} />
        <View style={{ height: 12 }} />
        <PrimaryButton title="Server Settings (Backend URL)" variant="secondary" onPress={() => navigation.navigate('ServerSettings')} />
      </ScrollView>
    </Screen>
  );
}

const styles = StyleSheet.create({
  container: { padding: spacing.xl, paddingBottom: 48 },
  title: { fontSize: 26, fontWeight: '800', color: colors.text, marginBottom: 6 },
  note: { fontSize: 13, color: colors.textSecondary, marginBottom: 20, lineHeight: 20 },
  codeBox: {
    backgroundColor: colors.surface, borderRadius: radius.lg, borderWidth: 1,
    borderColor: colors.primary, padding: spacing.lg, marginBottom: 24, gap: 10,
  },
  codeItem: { color: colors.primaryLight, fontFamily: 'monospace', fontSize: 16, fontWeight: '700', textAlign: 'center' },
});
