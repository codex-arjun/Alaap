import { Client, IMessage } from '@stomp/stompjs';
import { getWsUrl } from '../config/env';
import type { ChatMessage, NotificationItem } from '../types';

export interface CallSignalEvent {
  callId: string;
  fromUserId?: string;
  signalType: string;
  callType?: 'VOICE' | 'VIDEO';
  payload?: any;
  caller?: any;
  timestamp?: string;
}

type Handlers = {
  onMessage?: (msg: ChatMessage) => void;
  onTyping?: (ev: { conversationId: string; userId: string; typing: boolean }) => void;
  onPresence?: (ev: { userId: string; online: boolean }) => void;
  onCallSignal?: (ev: CallSignalEvent) => void;
  onNotification?: (n: NotificationItem) => void;
  onReceipt?: (ev: any) => void;
};

class AlaapWebSocketService {
  private client: Client | null = null;
  private heartbeatTimer: ReturnType<typeof setInterval> | null = null;

  connect(accessToken: string, handlers: Handlers) {
    this.disconnect();
    const client = new Client({
      brokerURL: getWsUrl(),
      connectHeaders: {
        Authorization: `Bearer ${accessToken}`,
      },
      reconnectDelay: 4000,
      heartbeatIncoming: 15000,
      heartbeatOutgoing: 15000,
      forceBinaryWSFrames: false,
      onConnect: () => {
        client.subscribe('/user/queue/messages', (m: IMessage) => {
          handlers.onMessage?.(JSON.parse(m.body));
        });
        client.subscribe('/user/queue/typing', (m: IMessage) => {
          handlers.onTyping?.(JSON.parse(m.body));
        });
        client.subscribe('/user/queue/presence', (m: IMessage) => {
          handlers.onPresence?.(JSON.parse(m.body));
        });
        client.subscribe('/user/queue/call', (m: IMessage) => {
          handlers.onCallSignal?.(JSON.parse(m.body));
        });
        client.subscribe('/user/queue/notifications', (m: IMessage) => {
          handlers.onNotification?.(JSON.parse(m.body));
        });
        client.subscribe('/user/queue/receipts', (m: IMessage) => {
          handlers.onReceipt?.(JSON.parse(m.body));
        });
        this.heartbeatTimer = setInterval(() => {
          if (client.connected) {
            client.publish({ destination: '/app/presence.heartbeat', body: '{}' });
          }
        }, 60000);
      },
    });
    client.activate();
    this.client = client;
  }

  sendTyping(conversationId: string, typing: boolean) {
    if (this.client?.connected) {
      this.client.publish({
        destination: '/app/chat.typing',
        body: JSON.stringify({ conversationId, typing }),
      });
    }
  }

  sendCallSignal(callId: string, targetUserId: string, signalType: string, payload?: unknown) {
    if (this.client?.connected) {
      this.client.publish({
        destination: '/app/call.signal',
        body: JSON.stringify({ callId, targetUserId, signalType, payload }),
      });
    }
  }

  disconnect() {
    if (this.heartbeatTimer) {
      clearInterval(this.heartbeatTimer);
      this.heartbeatTimer = null;
    }
    if (this.client) {
      this.client.deactivate();
      this.client = null;
    }
  }
}

export const wsService = new AlaapWebSocketService();
