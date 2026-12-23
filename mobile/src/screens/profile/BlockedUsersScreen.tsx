import React, { useEffect } from 'react';
import { FlatList, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { Avatar, Screen } from '../../components/UI';
import { useConnectionStore } from '../../store/connectionStore';
import { colors, radius, spacing } from '../../theme/tokens';

export function BlockedUsersScreen() {
  const { blocked, loadAll, unblock } = useConnectionStore();

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  return (
    <Screen>
      <FlatList
        contentContainerStyle={{ padding: spacing.lg }}
        data={blocked}
        keyExtractor={(b) => b.userId}
        ListEmptyComponent={<Text style={styles.empty}>You have not blocked anyone.</Text>}
        renderItem={({ item }) => (
          <View style={styles.row}>
            <Avatar name={item.fullName} />
            <View style={{ flex: 1 }}>
              <Text style={styles.name}>{item.fullName}</Text>
              <Text style={styles.sub}>@{item.username}</Text>
            </View>
            <TouchableOpacity style={styles.btn} onPress={() => unblock(item.userId)}>
              <Text style={styles.btnText}>Unblock</Text>
            </TouchableOpacity>
          </View>
        )}
      />
    </Screen>
  );
}

const styles = StyleSheet.create({
  row: {
    flexDirection: 'row', alignItems: 'center', gap: 12,
    backgroundColor: colors.surface, borderRadius: radius.md,
    borderWidth: 1, borderColor: colors.border, padding: 12, marginBottom: 10,
  },
  name: { color: colors.text, fontSize: 15, fontWeight: '700' },
  sub: { color: colors.textSecondary, fontSize: 12 },
  btn: { backgroundColor: colors.surfaceElevated, paddingHorizontal: 12, paddingVertical: 6, borderRadius: radius.sm },
  btnText: { color: colors.primaryLight, fontSize: 12, fontWeight: '700' },
  empty: { color: colors.textSecondary, textAlign: 'center', padding: 36 },
});
