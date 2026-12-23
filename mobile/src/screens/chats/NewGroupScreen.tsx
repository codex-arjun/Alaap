import React, { useEffect, useState } from 'react';
import { Alert, FlatList, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { api } from '../../api/client';
import { Field, PrimaryButton, Screen } from '../../components/UI';
import { useConnectionStore } from '../../store/connectionStore';
import { colors, radius, spacing } from '../../theme/tokens';

export function NewGroupScreen({ navigation }: any) {
  const { connections, loadAll } = useConnectionStore();
  const [name, setName] = useState('');
  const [selected, setSelected] = useState<string[]>([]);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  const toggle = (id: string) =>
    setSelected((prev) => (prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id]));

  const create = async () => {
    if (!name.trim() || selected.length === 0) {
      Alert.alert('Missing info', 'Enter a group name and select at least one connection.');
      return;
    }
    setLoading(true);
    try {
      const conv = await api.createGroup(name.trim(), selected);
      navigation.replace('GroupChat', { conversationId: conv.id, title: conv.group?.name ?? name });
    } catch (err: any) {
      Alert.alert('Failed', err.response?.data?.message || 'Unable to create group');
    } finally {
      setLoading(false);
    }
  };

  return (
    <Screen>
      <View style={styles.wrap}>
        <Field label="Group Name" value={name} onChangeText={setName} placeholder="Team Alaap" />
        <Text style={styles.label}>Select Members ({selected.length})</Text>
        <FlatList
          data={connections}
          keyExtractor={(c) => c.user.id}
          renderItem={({ item }) => {
            const active = selected.includes(item.user.id);
            return (
              <TouchableOpacity
                onPress={() => toggle(item.user.id)}
                style={[styles.row, active && styles.rowActive]}
              >
                <Text style={styles.name}>{item.user.fullName}</Text>
                <Text style={styles.check}>{active ? '✓' : ''}</Text>
              </TouchableOpacity>
            );
          }}
        />
        <PrimaryButton title="Create Group" onPress={create} loading={loading} />
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  wrap: { flex: 1, padding: spacing.lg },
  label: { color: colors.textSecondary, fontSize: 12, fontWeight: '700', textTransform: 'uppercase', marginBottom: 8 },
  row: {
    flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center',
    backgroundColor: colors.surface, borderRadius: radius.md, borderWidth: 1,
    borderColor: colors.border, padding: 14, marginBottom: 8,
  },
  rowActive: { borderColor: colors.primary, backgroundColor: colors.primaryMuted },
  name: { color: colors.text, fontSize: 15, fontWeight: '600' },
  check: { color: colors.primaryLight, fontSize: 16, fontWeight: '800' },
});
