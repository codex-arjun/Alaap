import React, { useEffect, useState } from 'react';
import { FlatList, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { api } from '../../api/client';
import { Screen } from '../../components/UI';
import { colors, radius, spacing } from '../../theme/tokens';
import type { NotificationItem } from '../../types';

export function NotificationsScreen() {
  const [items, setItems] = useState<NotificationItem[]>([]);

  const load = () => {
    api.listNotifications(0, 40).then((p) => setItems(p.items));
  };

  useEffect(() => {
    load();
  }, []);

  const markAll = async () => {
    await api.markAllNotificationsRead();
    load();
  };

  return (
    <Screen>
      <View style={styles.top}>
        <Text style={styles.title}>Notifications</Text>
        <TouchableOpacity onPress={markAll}>
          <Text style={styles.markAll}>Mark all read</Text>
        </TouchableOpacity>
      </View>
      <FlatList
        contentContainerStyle={{ padding: spacing.md }}
        data={items}
        keyExtractor={(n) => n.id}
        ListEmptyComponent={<Text style={styles.empty}>You are all caught up.</Text>}
        renderItem={({ item }) => (
          <View style={[styles.card, !item.read && styles.unread]}>
            <Text style={styles.itemTitle}>{item.title}</Text>
            <Text style={styles.body}>{item.body}</Text>
            <Text style={styles.time}>{new Date(item.createdAt).toLocaleString()}</Text>
          </View>
        )}
      />
    </Screen>
  );
}

const styles = StyleSheet.create({
  top: {
    flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center',
    padding: spacing.lg, borderBottomWidth: 1, borderBottomColor: colors.border,
  },
  title: { color: colors.text, fontSize: 20, fontWeight: '800' },
  markAll: { color: colors.primaryLight, fontSize: 13, fontWeight: '700' },
  card: {
    backgroundColor: colors.surface, borderRadius: radius.md,
    borderWidth: 1, borderColor: colors.border, padding: 14, marginBottom: 10,
  },
  unread: { borderColor: colors.primary },
  itemTitle: { color: colors.text, fontSize: 14, fontWeight: '700' },
  body: { color: colors.textSecondary, fontSize: 13, marginTop: 4 },
  time: { color: colors.textMuted, fontSize: 11, marginTop: 6 },
  empty: { color: colors.textSecondary, textAlign: 'center', padding: 36 },
});
