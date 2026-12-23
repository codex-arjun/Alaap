import React, { useEffect, useState } from 'react';
import { StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { Avatar, Screen } from '../../components/UI';
import { webrtcService } from '../../services/webrtcService';
import { useCallStore } from '../../store/callStore';
import { colors, spacing } from '../../theme/tokens';

export function VoiceCallScreen({ navigation }: any) {
  const { activeCall, setActiveCall } = useCallStore();
  const [muted, setMuted] = useState(false);
  const [speaker, setSpeaker] = useState(false);
  const [seconds, setSeconds] = useState(0);

  useEffect(() => {
    if (!activeCall) {
      navigation.goBack();
      return;
    }
    const timer = setInterval(() => setSeconds((s) => s + 1), 1000);
    if (activeCall.direction === 'OUTGOING') {
      webrtcService.startCall(activeCall.callId, activeCall.peer.id, false, () => {}, () => {});
    } else if (activeCall.remoteOffer) {
      webrtcService.answerCall(activeCall.callId, activeCall.peer.id, activeCall.remoteOffer, false, () => {}, () => {});
    }
    return () => {
      clearInterval(timer);
    };
  }, [activeCall, navigation]);

  const end = () => {
    webrtcService.endCall(true);
    setActiveCall(null);
    navigation.goBack();
  };

  const mm = String(Math.floor(seconds / 60)).padStart(2, '0');
  const ss = String(seconds % 60).padStart(2, '0');

  return (
    <Screen>
      <View style={styles.root}>
        <Text style={styles.label}>VOICE CALL · WEBRTC P2P</Text>
        <Avatar name={activeCall?.peer.fullName ?? 'Caller'} size={108} />
        <Text style={styles.name}>{activeCall?.peer.fullName}</Text>
        <Text style={styles.timer}>{mm}:{ss}</Text>

        <View style={styles.controls}>
          <TouchableOpacity
            style={[styles.ctrl, muted && styles.ctrlActive]}
            onPress={() => {
              const next = !muted;
              setMuted(next);
              webrtcService.toggleMute(next);
            }}
          >
            <Text style={styles.ctrlText}>{muted ? 'Unmute' : 'Mute'}</Text>
          </TouchableOpacity>

          <TouchableOpacity
            style={[styles.ctrl, speaker && styles.ctrlActive]}
            onPress={() => setSpeaker((v) => !v)}
          >
            <Text style={styles.ctrlText}>{speaker ? 'Speaker On' : 'Speaker'}</Text>
          </TouchableOpacity>

          <TouchableOpacity style={[styles.ctrl, styles.endBtn]} onPress={end}>
            <Text style={styles.ctrlText}>End</Text>
          </TouchableOpacity>
        </View>
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  root: { flex: 1, alignItems: 'center', justifyContent: 'space-evenly', padding: spacing.xl },
  label: { color: colors.primaryLight, fontSize: 11, fontWeight: '700', letterSpacing: 1.4 },
  name: { color: colors.text, fontSize: 26, fontWeight: '800', marginTop: 12 },
  timer: { color: colors.textSecondary, fontSize: 18, fontFamily: 'monospace' },
  controls: { flexDirection: 'row', gap: 16 },
  ctrl: { backgroundColor: colors.surfaceElevated, paddingHorizontal: 22, paddingVertical: 16, borderRadius: 999 },
  ctrlActive: { backgroundColor: colors.primaryDark },
  endBtn: { backgroundColor: colors.danger },
  ctrlText: { color: '#FFF', fontWeight: '700', fontSize: 14 },
});
