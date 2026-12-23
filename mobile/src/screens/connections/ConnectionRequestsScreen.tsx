import React, { useEffect } from 'react';
import { FlatList, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { Avatar, Screen } from '../../components/UI';
import { useConnectionStore } from '../../store/connectionStore';
import { colors, radius, spacing } from '../../theme/tokens';

export function ConnectionRequestsScreen() {
  const { incoming, outgoing, loadAll, accept, reject, cancel } = useConnectionStore();

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  return (
    <Screen>
      <FlatList
        contentContainerStyle={{ padding: spacing.lg }}
        ListHeaderComponent={<Text style={styles.section}>Incoming Requests ({incoming.length})</Text>}
        data={incoming}
        keyExtractor={(r) => r.id}
        renderItem={({ item }) => (
          <View style={styles.card}>
            <Avatar name={item.sender.fullName} />
            <View style={{ flex: 1 }}>
              <Text style={styles.name}>{item.sender.fullName}</Text>
              <Text style={styles.sub}>@{item.sender.username} · via {item.source}</Text>
            </View>
            <View style={{ flexDirection: 'row', gap: 6 }}>
              <TouchableOpacity style={styles.accept} onPress={() => accept(item.id)}>
                <Text style={styles.btnText}>Accept</Text>
              </TouchableOpacity>
              <TouchableOpacity style={styles.reject} onPress={() => reject(item.id)}>
                <Text style={styles.btnText}>Decline</Text>
              </TouchableOpacity>
            </View>
          </View>
        )}
        ListFooterComponent={
          <View style={{ marginTop: 24 }}>
            <Text style={styles.section}>Sent Requests ({outgoing.length})</Text>
            {outgoing.map((item) => (
              <View key={item.id} style={styles.card}>
                <Avatar name={item.receiver.fullName} />
                <View style={{ flex: 1 }}>
                  <Text style={styles.name}>{item.receiver.fullName}</Text>
                  <Text style={styles.sub}>@{item.receiver.username} · Pending</Text>
                </View>
                <TouchableOpacity style={styles.reject} onPress={() => cancel(item.id)}>
                  <Text style={styles.btnText}>Cancel</Text>
                </TouchableOpacity>
              </View>
            ))}
          </View>
        }
      />
    </Screen>
  );
}

const styles = StyleSheet.create({
  section: { color: colors.textSecondary, fontSize: 12, fontWeight: '700', textTransform: 'uppercase', marginBottom: 10 },
  card: {
    flexDirection: 'row', alignItems: 'center', gap: 10,
    backgroundColor: colors.surface, borderRadius: radius.md, borderWidth: 1,
    borderColor: colors.border, padding: 12, marginBottom: 10,
  },
  name: { color: colors.text, fontSize: 15, fontWeight: '700' },
  sub: { color: colors.textSecondary, fontSize: 12 },
  accept: { backgroundColor: colors.primary, borderRadius: radius.sm, paddingHorizontal: 10, paddingVertical: 6 },
  reject: { backgroundColor: colors.surfaceElevated, borderRadius: radius.sm, paddingHorizontal: 10, paddingVertical: 6 },
  btnText: { color: '#FFF', fontSize: 12, fontWeight: '700' },
});
