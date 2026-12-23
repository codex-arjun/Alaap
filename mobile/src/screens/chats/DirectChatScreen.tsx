import React, { useEffect, useState } from 'react';
import {
  Alert,
  FlatList,
  KeyboardAvoidingView,
  Platform,
  StyleSheet,
  Text,
  TextInput,
  TouchableOpacity,
  View,
} from 'react-native';
import { api } from '../../api/client';
import { Screen } from '../../components/UI';
import { cryptoService } from '../../services/cryptoService';
import { wsService } from '../../services/websocketService';
import { useAuthStore } from '../../store/authStore';
import { useCallStore } from '../../store/callStore';
import { useChatStore } from '../../store/chatStore';
import { colors, radius, spacing } from '../../theme/tokens';
import type { ChatMessage } from '../../types';

export function DirectChatScreen({ route, navigation }: any) {
  const { conversationId, title, peer } = route.params;
  const myId = useAuthStore((s) => s.profile?.id);
  const { messagesByConv, typingByConv, loadMessages, sendMessage } = useChatStore();
  const setActiveCall = useCallStore((s) => s.setActiveCall);

  const [text, setText] = useState('');
  const [replyTo, setReplyTo] = useState<ChatMessage | null>(null);
  const messages = messagesByConv[conversationId] ?? [];
  const isTyping = typingByConv[conversationId] ?? false;

  useEffect(() => {
    navigation.setOptions({ title });
    loadMessages(conversationId);
  }, [conversationId, loadMessages, navigation, title]);

  const onSend = async () => {
    const trimmed = text.trim();
    if (!trimmed) return;
    setText('');
    wsService.sendTyping(conversationId, false);
    try {
      await sendMessage(conversationId, trimmed, 'TEXT', replyTo?.id);
      setReplyTo(null);
    } catch (err: any) {
      Alert.alert('Send failed', err.response?.data?.message || 'Message could not be sent');
    }
  };

  const startCall = async (callType: 'VOICE' | 'VIDEO') => {
    if (!peer) return;
    try {
      const call = await api.initiateCall(peer.id, callType, conversationId);
      setActiveCall({ callId: call.id, peer, callType, direction: 'OUTGOING' });
      navigation.navigate(callType === 'VIDEO' ? 'VideoCall' : 'VoiceCall');
    } catch (err: any) {
      Alert.alert('Call failed', err.response?.data?.message || 'Unable to start call');
    }
  };

  return (
    <Screen>
      <KeyboardAvoidingView
        style={{ flex: 1 }}
        behavior={Platform.OS === 'ios' ? 'padding' : undefined}
        keyboardVerticalOffset={90}
      >
        <View style={styles.topBar}>
          <View>
            <Text style={styles.e2ee}>🔒 End-to-end encrypted</Text>
            {isTyping && <Text style={styles.typing}>typing...</Text>}
          </View>
          {peer && (
            <View style={{ flexDirection: 'row', gap: 10 }}>
              <TouchableOpacity style={styles.callBtn} onPress={() => startCall('VOICE')}>
                <Text style={styles.callBtnText}>Voice</Text>
              </TouchableOpacity>
              <TouchableOpacity style={styles.callBtn} onPress={() => startCall('VIDEO')}>
                <Text style={styles.callBtnText}>Video</Text>
              </TouchableOpacity>
            </View>
          )}
        </View>

        <FlatList
          inverted
          data={messages}
          keyExtractor={(m) => m.id}
          contentContainerStyle={{ padding: spacing.md }}
          renderItem={({ item }) => {
            const mine = item.senderId === myId;
            const body = cryptoService.decryptMessage(item.ciphertext, item.deletedForEveryone);
            return (
              <TouchableOpacity
                onLongPress={() =>
                  Alert.alert('Message Actions', '', [
                    { text: 'Reply', onPress: () => setReplyTo(item) },
                    { text: 'React 👍', onPress: () => api.toggleReaction(item.id, '👍') },
                    { text: 'React ❤️', onPress: () => api.toggleReaction(item.id, '❤️') },
                    ...(mine
                      ? [{ text: 'Delete for everyone', style: 'destructive' as const, onPress: () => api.deleteMessage(item.id) }]
                      : []),
                    { text: 'Cancel', style: 'cancel' },
                  ])
                }
                style={[styles.bubble, mine ? styles.bubbleOut : styles.bubbleIn]}
              >
                <Text style={styles.bubbleText}>{body}</Text>
                <View style={styles.bubbleMeta}>
                  {item.edited && <Text style={styles.metaText}>edited · </Text>}
                  <Text style={styles.metaText}>
                    {new Date(item.createdAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
                  </Text>
                  {mine && (
                    <Text style={styles.metaText}>
                      {' '}{item.receipts?.some((r) => r.status === 'READ') ? '✓✓' : '✓'}
                    </Text>
                  )}
                </View>
                {item.reactions.length > 0 && (
                  <Text style={styles.reactions}>{item.reactions.map((r) => r.emoji).join(' ')}</Text>
                )}
              </TouchableOpacity>
            );
          }}
        />

        {replyTo && (
          <View style={styles.replyBar}>
            <Text style={styles.replyText} numberOfLines={1}>
              Replying to: {cryptoService.decryptMessage(replyTo.ciphertext)}
            </Text>
            <TouchableOpacity onPress={() => setReplyTo(null)}>
              <Text style={{ color: colors.danger, fontWeight: '700' }}>✕</Text>
            </TouchableOpacity>
          </View>
        )}

        <View style={styles.composer}>
          <TextInput
            value={text}
            onChangeText={(v) => {
              setText(v);
              wsService.sendTyping(conversationId, v.length > 0);
            }}
            placeholder="Write an encrypted message..."
            placeholderTextColor={colors.textMuted}
            style={styles.input}
          />
          <TouchableOpacity onPress={onSend} style={styles.sendBtn}>
            <Text style={styles.sendText}>Send</Text>
          </TouchableOpacity>
        </View>
      </KeyboardAvoidingView>
    </Screen>
  );
}

const styles = StyleSheet.create({
  topBar: {
    flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center',
    paddingHorizontal: spacing.md, paddingVertical: 8,
    backgroundColor: colors.surface, borderBottomWidth: 1, borderBottomColor: colors.border,
  },
  e2ee: { color: colors.primaryLight, fontSize: 11, fontWeight: '600' },
  typing: { color: colors.accentBlue, fontSize: 11, marginTop: 2 },
  callBtn: {
    backgroundColor: colors.primaryMuted, paddingHorizontal: 12, paddingVertical: 5,
    borderRadius: radius.full, borderWidth: 1, borderColor: colors.primary,
  },
  callBtnText: { color: colors.primaryLight, fontSize: 12, fontWeight: '700' },
  bubble: { maxWidth: '78%', paddingHorizontal: 14, paddingVertical: 10, borderRadius: radius.lg, marginBottom: 8 },
  bubbleOut: { alignSelf: 'flex-end', backgroundColor: colors.bubbleOut, borderBottomRightRadius: 4 },
  bubbleIn: { alignSelf: 'flex-start', backgroundColor: colors.bubbleIn, borderBottomLeftRadius: 4 },
  bubbleText: { color: colors.text, fontSize: 15, lineHeight: 21 },
  bubbleMeta: { flexDirection: 'row', justifyContent: 'flex-end', marginTop: 4 },
  metaText: { color: 'rgba(255,255,255,0.6)', fontSize: 10 },
  reactions: { fontSize: 13, marginTop: 4 },
  replyBar: {
    flexDirection: 'row', justifyContent: 'space-between', padding: 10,
    backgroundColor: colors.surfaceElevated, borderTopWidth: 1, borderTopColor: colors.border,
  },
  replyText: { color: colors.textSecondary, fontSize: 12, flex: 1, marginRight: 8 },
  composer: {
    flexDirection: 'row', alignItems: 'center', gap: 8, padding: spacing.sm,
    backgroundColor: colors.surface, borderTopWidth: 1, borderTopColor: colors.border,
  },
  input: {
    flex: 1, backgroundColor: colors.bg, borderRadius: radius.full,
    paddingHorizontal: 16, paddingVertical: 10, color: colors.text, fontSize: 15,
  },
  sendBtn: { backgroundColor: colors.primary, borderRadius: radius.full, paddingHorizontal: 18, paddingVertical: 10 },
  sendText: { color: '#FFF', fontWeight: '700', fontSize: 14 },
});
