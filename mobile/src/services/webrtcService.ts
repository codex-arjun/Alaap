import {
  mediaDevices,
  MediaStream,
  RTCIceCandidate,
  RTCPeerConnection,
  RTCSessionDescription,
} from 'react-native-webrtc';
import { api } from '../api/client';
import { wsService } from './websocketService';

class WebRTCService {
  private pc: RTCPeerConnection | null = null;
  private localStream: MediaStream | null = null;
  private activeCallId: string | null = null;
  private activePeerId: string | null = null;

  async startCall(
    callId: string,
    peerId: string,
    isVideo: boolean,
    onRemoteStream: (stream: MediaStream) => void,
    onLocalStream: (stream: MediaStream) => void,
  ): Promise<void> {
    this.activeCallId = callId;
    this.activePeerId = peerId;
    const iceServers = await api.getIceServers();
    const pc = new RTCPeerConnection({ iceServers });
    this.pc = pc;

    const stream = await mediaDevices.getUserMedia({
      audio: true,
      video: isVideo ? { facingMode: 'user' } : false,
    });
    this.localStream = stream;
    onLocalStream(stream);
    stream.getTracks().forEach((track) => pc.addTrack(track, stream));

    (pc as any).ontrack = (event: any) => {
      if (event.streams && event.streams[0]) {
        onRemoteStream(event.streams[0]);
      }
    };

    (pc as any).onicecandidate = (event: any) => {
      if (event.candidate) {
        wsService.sendCallSignal(callId, peerId, 'ICE_CANDIDATE', event.candidate.toJSON());
      }
    };

    const offer = await pc.createOffer({});
    await pc.setLocalDescription(offer);
    wsService.sendCallSignal(callId, peerId, 'OFFER', offer);
  }

  async answerCall(
    callId: string,
    peerId: string,
    remoteOffer: any,
    isVideo: boolean,
    onRemoteStream: (stream: MediaStream) => void,
    onLocalStream: (stream: MediaStream) => void,
  ): Promise<void> {
    this.activeCallId = callId;
    this.activePeerId = peerId;
    const iceServers = await api.getIceServers();
    const pc = new RTCPeerConnection({ iceServers });
    this.pc = pc;

    const stream = await mediaDevices.getUserMedia({
      audio: true,
      video: isVideo ? { facingMode: 'user' } : false,
    });
    this.localStream = stream;
    onLocalStream(stream);
    stream.getTracks().forEach((track) => pc.addTrack(track, stream));

    (pc as any).ontrack = (event: any) => {
      if (event.streams && event.streams[0]) {
        onRemoteStream(event.streams[0]);
      }
    };

    (pc as any).onicecandidate = (event: any) => {
      if (event.candidate) {
        wsService.sendCallSignal(callId, peerId, 'ICE_CANDIDATE', event.candidate.toJSON());
      }
    };

    await pc.setRemoteDescription(new RTCSessionDescription(remoteOffer));
    const answer = await pc.createAnswer();
    await pc.setLocalDescription(answer);
    wsService.sendCallSignal(callId, peerId, 'ACCEPT', {});
    wsService.sendCallSignal(callId, peerId, 'ANSWER', answer);
  }

  async handleRemoteAnswer(answer: any) {
    if (this.pc) {
      await this.pc.setRemoteDescription(new RTCSessionDescription(answer));
    }
  }

  async handleRemoteIceCandidate(candidate: any) {
    if (this.pc && candidate) {
      await this.pc.addIceCandidate(new RTCIceCandidate(candidate));
    }
  }

  toggleMute(muted: boolean) {
    this.localStream?.getAudioTracks().forEach((t) => {
      t.enabled = !muted;
    });
  }

  toggleCamera(enabled: boolean) {
    this.localStream?.getVideoTracks().forEach((t) => {
      t.enabled = enabled;
    });
  }

  switchCamera() {
    const videoTrack = this.localStream?.getVideoTracks()[0] as any;
    videoTrack?._switchCamera?.();
  }

  endCall(notifyPeer = true) {
    if (notifyPeer && this.activeCallId && this.activePeerId) {
      wsService.sendCallSignal(this.activeCallId, this.activePeerId, 'END', {});
    }
    this.localStream?.getTracks().forEach((t) => t.stop());
    this.pc?.close();
    this.localStream = null;
    this.pc = null;
    this.activeCallId = null;
    this.activePeerId = null;
  }
}

export const webrtcService = new WebRTCService();
