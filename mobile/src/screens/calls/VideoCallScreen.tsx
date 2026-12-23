import React, { useEffect, useState } from 'react';
import { StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { MediaStream, RTCView } from 'react-native-webrtc';
import { Screen } from '../../components/UI';
import { webrtcService } from '../../services/webrtcService';
import { useCallStore } from '../../store/callStore';
import { colors, radius, spacing } from '../../theme/tokens';

export function VideoCallScreen({ navigation }: any) {
  const { activeCall, setActiveCall } = useCallStore();
  const [localStream, setLocalStream] = useState<MediaStream | null>(null);
  const [remoteStream, setRemoteStream] = useState<MediaStream | null>(null);
  const [muted, setMuted] = useState(false);
  const [cameraOn, setCameraOn] = useState(true);
  const [seconds, setSeconds] = useState(0);

  useEffect(() => {
    if (!activeCall) {
      navigation.goBack();
      return;
    }
    const timer = setInterval(() => setSeconds((s) => s + 1), 1000);
    if (activeCall.direction === 'OUTGOING') {
      webrtcService.startCall(activeCall.callId, activeCall.peer.id, true, setRemoteStream, setLocalStream);
    } else if (activeCall.remoteOffer) {
      webrtcService.answerCall(activeCall.callId, activeCall.peer.id, activeCall.remoteOffer, true, setRemoteStream, setLocalStream);
    }
    return () => clearInterval(timer);
  }, [activeCall, navigation]);

  const end = () => {
    webrtcService.endCall(true);
    setActiveCall(null);
    navigation.goBack();
  };

  return (
    <Screen>
      <View style={styles.root}>
        {remoteStream ? (
          <RTCView streamURL={remoteStream.toURL()} style={StyleSheet.absoluteFill} objectFit="cover" />
        ) : (
          <View style={styles.waiting}>
            <Text style={styles.waitingText}>Connecting video with {activeCall?.peer.fullName}...</Text>
          </View>
        )}

        {localStream && cameraOn && (
          <RTCView streamURL={localStream.toURL()} style={styles.localPip} objectFit="cover" mirror />
        )}

        <View style={styles.header}>
          <Text style={styles.peerName}>{activeCall?.peer.fullName}</Text>
          <Text style={styles.timer}>
            {String(Math.floor(seconds / 60)).padStart(2, '0')}:{String(seconds % 60).padStart(2, '0')}
          </Text>
        </View>

        <View style={styles.controls}>
          <TouchableOpacity
            style={styles.ctrl}
            onPress={() => {
              const next = !muted;
              setMuted(next);
              webrtcService.toggleMute(next);
            }}
          >
            <Text style={styles.ctrlText}>{muted ? 'Unmute' : 'Mute'}</Text>
          </TouchableOpacity>
          <TouchableOpacity
            style={styles.ctrl}
            onPress={() => {
              const next = !cameraOn;
              setCameraOn(next);
              webrtcService.toggleCamera(next);
            }}
          >
            <Text style={styles.ctrlText}>{cameraOn ? 'Cam Off' : 'Cam On'}</Text>
          </TouchableOpacity>
          <TouchableOpacity style={styles.ctrl} onPress={() => webrtcService.switchCamera()}>
            <Text style={styles.ctrlText}>Flip</Text>
          </TouchableOpacity>
          <TouchableOpacity style={[styles.ctrl, { backgroundColor: colors.danger }]} onPress={end}>
            <Text style={styles.ctrlText}>End</Text>
          </TouchableOpacity>
        </View>
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  root: { flex: 1, backgroundColor: '#000' },
  waiting: { flex: 1, alignItems: 'center', justifyContent: 'center' },
  waitingText: { color: colors.textSecondary, fontSize: 15 },
  localPip: {
    position: 'absolute', top: 60, right: 16, width: 110, height: 155,
    borderRadius: radius.md, overflow: 'hidden', borderWidth: 1.5, borderColor: colors.primary,
  },
  header: { position: 'absolute', top: 20, left: 20 },
  peerName: { color: '#FFF', fontSize: 18, fontWeight: '800' },
  timer: { color: colors.primaryLight, fontSize: 13, fontFamily: 'monospace' },
  controls: {
    position: 'absolute', bottom: 32, left: 0, right: 0,
    flexDirection: 'row', justifyContent: 'center', gap: 10, paddingHorizontal: spacing.md,
  },
  ctrl: { backgroundColor: 'rgba(15,23,42,0.85)', paddingHorizontal: 16, paddingVertical: 14, borderRadius: 999 },
  ctrlText: { color: '#FFF', fontWeight: '700', fontSize: 13 },
});
