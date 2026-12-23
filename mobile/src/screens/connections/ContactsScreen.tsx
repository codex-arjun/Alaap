import React, { useEffect } from 'react';
import { FlatList, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { api } from '../../api/client';
import { Avatar, Screen } from '../../components/UI';
import { useConnectionStore } from '../../store/connectionStore';
import { colors, radius, spacing } from '../../theme/tokens';

export function ContactsScreen({ navigation }: any) {
  const { connections, incoming, loadAll } = useConnectionStore();

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  const openChat = async (targetUserId: string, fullName: string, peer: any) => {
    const conv = await api.createDirectConversation(targetUserId);
    navigation.navigate('DirectChat', { conversationId: conv.id, title: fullName, peer });
  };

  return (
    <Screen>
      <View style={styles.header}>
        <Text style={styles.title}>Contacts</Text>
      </View>

      <View style={styles.actions}>
        <TouchableOpacity style={styles.actionCard} onPress={() => navigation.navigate('QrScanner')}>
          <Text style={styles.actionTitle}>Scan QR</Text>
          <Text style={styles.actionSub}>Camera</Text>
        </TouchableOpacity>
        <TouchableOpacity style={styles.actionCard} onPress={() => navigation.navigate('EnterCode')}>
          <Text style={styles.actionTitle}>Code</Text>
          <Text style={styles.actionSub}>ALP-XXXX</Text>
        </TouchableOpacity>
        <TouchableOpacity style={styles.actionCard} onPress={() => navigation.navigate('SearchUsers')}>
          <Text style={styles.actionTitle}>Username</Text>
          <Text style={styles.actionSub}>Exact search</Text>
        </TouchableOpacity>
        <TouchableOpacity style={styles.actionCard} onPress={() => navigation.navigate('ConnectionRequests')}>
          <Text style={styles.actionTitle}>Requests</Text>
          <Text style={styles.actionSub}>{incoming.length} pending</Text>
        </TouchableOpacity>
      </View>

      <FlatList
        data={connections}
        keyExtractor={(c) => c.connectionId}
        ListEmptyComponent={<Text style={styles.empty}>No accepted connections yet.</Text>}
        renderItem={({ item }) => (
          <TouchableOpacity
            style={styles.row}
            onPress={() => openChat(item.user.id, item.user.fullName, item.user)}
          >
            <Avatar name={item.user.fullName} online={item.user.online} />
            <View style={{ flex: 1 }}>
              <Text style={styles.name}>{item.user.fullName}</Text>
              <Text style={styles.sub}>@{item.user.username}</Text>
            </View>
            <Text style={styles.chatHint}>Chat</Text>
          </TouchableOpacity>
        )}
      />
    </Screen>
  );
}

const styles = StyleSheet.create({
  header: { padding: spacing.lg, borderBottomWidth: 1, borderBottomColor: colors.border },
  title: { fontSize: 24, fontWeight: '800', color: colors.text },
  actions: { flexDirection: 'row', gap: 8, padding: spacing.md },
  actionCard: {
    flex: 1, backgroundColor: colors.surface, borderRadius: radius.md,
    borderWidth: 1, borderColor: colors.border, padding: 10, alignItems: 'center',
  },
  actionTitle: { color: colors.primaryLight, fontSize: 12, fontWeight: '700' },
  actionSub: { color: colors.textMuted, fontSize: 10, marginTop: 2 },
  row: {
    flexDirection: 'row', alignItems: 'center', gap: 12,
    paddingHorizontal: spacing.lg, paddingVertical: 12,
    borderBottomWidth: 1, borderBottomColor: colors.border,
  },
  name: { color: colors.text, fontSize: 15, fontWeight: '700' },
  sub: { color: colors.textSecondary, fontSize: 12 },
  chatHint: { color: colors.primaryLight, fontSize: 12, fontWeight: '700' },
  empty: { color: colors.textSecondary, textAlign: 'center', padding: 36 },
});
