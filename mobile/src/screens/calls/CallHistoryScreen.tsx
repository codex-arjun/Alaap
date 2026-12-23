import React, { useEffect } from 'react';
import { FlatList, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { Avatar, Screen } from '../../components/UI';
import { useCallStore } from '../../store/callStore';
import { colors, spacing } from '../../theme/tokens';

export function CallHistoryScreen({ navigation }: any) {
  const { history, loadHistory, setActiveCall } = useCallStore();

  useEffect(() => {
    loadHistory();
  }, [loadHistory]);

  return (
    <Screen>
      <View style={styles.header}>
        <Text style={styles.title}>Calls</Text>
      </View>
      <FlatList
        data={history}
        keyExtractor={(c) => c.id}
        ListEmptyComponent={<Text style={styles.empty}>No calls yet.</Text>}
        renderItem={({ item }) => (
          <TouchableOpacity
            style={styles.row}
            onPress={() => {
              setActiveCall({
                callId: item.id,
                peer: item.peer,
                callType: item.callType,
                direction: 'OUTGOING',
              });
              navigation.navigate(item.callType === 'VIDEO' ? 'VideoCall' : 'VoiceCall');
            }}
          >
            <Avatar name={item.peer.fullName} />
            <View style={{ flex: 1 }}>
              <Text style={styles.name}>{item.peer.fullName}</Text>
              <Text style={styles.sub}>
                {item.callType} · {item.status} · {item.durationSeconds}s
              </Text>
            </View>
            <Text style={styles.time}>
              {new Date(item.startedAt).toLocaleDateString()}
            </Text>
          </TouchableOpacity>
        )}
      />
    </Screen>
  );
}

const styles = StyleSheet.create({
  header: { padding: spacing.lg, borderBottomWidth: 1, borderBottomColor: colors.border },
  title: { fontSize: 24, fontWeight: '800', color: colors.text },
  row: {
    flexDirection: 'row', alignItems: 'center', gap: 12,
    paddingHorizontal: spacing.lg, paddingVertical: 14,
    borderBottomWidth: 1, borderBottomColor: colors.border,
  },
  name: { color: colors.text, fontSize: 15, fontWeight: '700' },
  sub: { color: colors.textSecondary, fontSize: 12, marginTop: 2 },
  time: { color: colors.textMuted, fontSize: 11 },
  empty: { color: colors.textSecondary, textAlign: 'center', padding: 36 },
});
