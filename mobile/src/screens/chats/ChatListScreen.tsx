import React, { useEffect } from 'react';
import { FlatList, RefreshControl, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { Avatar, Screen } from '../../components/UI';
import { cryptoService } from '../../services/cryptoService';
import { useChatStore } from '../../store/chatStore';
import { colors, radius, spacing } from '../../theme/tokens';

export function ChatListScreen({ navigation }: any) {
  const { conversations, loading, loadConversations } = useChatStore();

  useEffect(() => {
    loadConversations();
  }, [loadConversations]);

  return (
    <Screen>
      <View style={styles.header}>
        <Text style={styles.title}>Chats</Text>
        <View style={styles.headerActions}>
          <TouchableOpacity onPress={() => navigation.navigate('Notifications')} style={styles.chip}>
            <Text style={styles.chipText}>Alerts</Text>
          </TouchableOpacity>
          <TouchableOpacity onPress={() => navigation.navigate('NewGroup')} style={styles.chip}>
            <Text style={styles.chipText}>+ Group</Text>
          </TouchableOpacity>
        </View>
      </View>

      <FlatList
        data={conversations}
        keyExtractor={(c) => c.id}
        refreshControl={<RefreshControl refreshing={loading} onRefresh={loadConversations} tintColor={colors.primary} />}
        ListEmptyComponent={
          <View style={styles.empty}>
            <Text style={styles.emptyTitle}>No conversations yet</Text>
            <Text style={styles.emptySub}>Connect with friends via QR code, connection code, or username.</Text>
          </View>
        }
        renderItem={({ item }) => {
          const title = item.type === 'GROUP' ? item.group?.name ?? 'Group' : item.peer?.fullName ?? 'User';
          const preview = item.lastMessage
            ? cryptoService.decryptMessage(item.lastMessage.ciphertext, item.lastMessage.deletedForEveryone)
            : 'End-to-end encrypted chat';
          return (
            <TouchableOpacity
              style={styles.row}
              onPress={() =>
                navigation.navigate(item.type === 'GROUP' ? 'GroupChat' : 'DirectChat', {
                  conversationId: item.id,
                  title,
                  peer: item.peer,
                })
              }
            >
              <Avatar name={title} online={item.type === 'DIRECT' ? item.peer?.online : undefined} />
              <View style={styles.meta}>
                <View style={styles.topLine}>
                  <Text style={styles.name} numberOfLines={1}>
                    {item.pinned ? '📌 ' : ''}{title}
                  </Text>
                  {item.lastMessageAt && (
                    <Text style={styles.time}>
                      {new Date(item.lastMessageAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
                    </Text>
                  )}
                </View>
                <View style={styles.bottomLine}>
                  <Text style={styles.preview} numberOfLines={1}>{preview}</Text>
                  {item.unreadCount > 0 && (
                    <View style={styles.badge}>
                      <Text style={styles.badgeText}>{item.unreadCount}</Text>
                    </View>
                  )}
                </View>
              </View>
            </TouchableOpacity>
          );
        }}
      />
    </Screen>
  );
}

const styles = StyleSheet.create({
  header: {
    flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center',
    paddingHorizontal: spacing.lg, paddingVertical: spacing.md,
    borderBottomWidth: 1, borderBottomColor: colors.border,
  },
  title: { fontSize: 24, fontWeight: '800', color: colors.text },
  headerActions: { flexDirection: 'row', gap: 8 },
  chip: {
    backgroundColor: colors.primaryMuted, borderRadius: radius.full,
    paddingHorizontal: 12, paddingVertical: 6, borderWidth: 1, borderColor: colors.primary,
  },
  chipText: { color: colors.primaryLight, fontSize: 12, fontWeight: '700' },
  row: {
    flexDirection: 'row', alignItems: 'center', gap: 12,
    paddingHorizontal: spacing.lg, paddingVertical: 14,
    borderBottomWidth: 1, borderBottomColor: colors.border,
  },
  meta: { flex: 1 },
  topLine: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
  bottomLine: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center', marginTop: 4 },
  name: { color: colors.text, fontSize: 16, fontWeight: '700', flex: 1 },
  time: { color: colors.textMuted, fontSize: 11 },
  preview: { color: colors.textSecondary, fontSize: 13, flex: 1, marginRight: 8 },
  badge: {
    backgroundColor: colors.primary, borderRadius: radius.full,
    minWidth: 20, height: 20, alignItems: 'center', justifyContent: 'center', paddingHorizontal: 6,
  },
  badgeText: { color: '#FFF', fontSize: 11, fontWeight: '800' },
  empty: { alignItems: 'center', padding: 48 },
  emptyTitle: { color: colors.text, fontSize: 17, fontWeight: '700' },
  emptySub: { color: colors.textSecondary, fontSize: 13, textAlign: 'center', marginTop: 6 },
});
