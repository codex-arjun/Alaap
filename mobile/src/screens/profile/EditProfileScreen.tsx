import React, { useState } from 'react';
import { Alert, ScrollView } from 'react-native';
import { Field, PrimaryButton, Screen } from '../../components/UI';
import { useAuthStore } from '../../store/authStore';
import { spacing } from '../../theme/tokens';

export function EditProfileScreen({ navigation }: any) {
  const { profile, updateProfile } = useAuthStore();
  const [fullName, setFullName] = useState(profile?.fullName ?? '');
  const [bio, setBio] = useState(profile?.bio ?? '');
  const [country, setCountry] = useState(profile?.country ?? '');
  const [preferredLanguage, setPreferredLanguage] = useState(profile?.preferredLanguage ?? 'en');
  const [loading, setLoading] = useState(false);

  const save = async () => {
    setLoading(true);
    try {
      await updateProfile({ fullName, bio, country, preferredLanguage });
      Alert.alert('Saved', 'Your profile has been updated.');
      navigation.goBack();
    } catch (err: any) {
      Alert.alert('Failed', err.response?.data?.message || 'Unable to save profile');
    } finally {
      setLoading(false);
    }
  };

  return (
    <Screen>
      <ScrollView contentContainerStyle={{ padding: spacing.lg }}>
        <Field label="Full Name" value={fullName} onChangeText={setFullName} />
        <Field label="Bio" value={bio} onChangeText={setBio} multiline />
        <Field label="Country" value={country} onChangeText={setCountry} />
        <Field label="Preferred Language" value={preferredLanguage} onChangeText={setPreferredLanguage} />
        <PrimaryButton title="Save Changes" onPress={save} loading={loading} />
      </ScrollView>
    </Screen>
  );
}
