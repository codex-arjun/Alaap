import { create } from 'zustand';
import { api } from '../api/client';
import { cryptoService } from '../services/cryptoService';
import type { ChatMessage, Conversation, MessageType } from '../types';

interface ChatState {
  conversations: Conversation[];
  messagesByConv: Record<string, ChatMessage[]>;
  typingByConv: Record<string, boolean>;
  loading: boolean;
  loadConversations: () => Promise<void>;
  loadMessages: (conversationId: string) => Promise<void>;
  sendMessage: (
    conversationId: string,
    plaintext: string,
    type?: MessageType,
    replyToMessageId?: string,
  ) => Promise<void>;
  ingestIncomingMessage: (msg: ChatMessage) => void;
  setTyping: (conversationId: string, typing: boolean) => void;
  updatePresence: (userId: string, online: boolean) => void;
}

export const useChatStore = create<ChatState>((set, get) => ({
  conversations: [],
  messagesByConv: {},
  typingByConv: {},
  loading: false,

  loadConversations: async () => {
    set({ loading: true });
    try {
      const conversations = await api.listConversations();
      set({ conversations });
    } finally {
      set({ loading: false });
    }
  },

  loadMessages: async (conversationId) => {
    const page = await api.getMessages(conversationId, 0, 50);
    set((s) => ({
      messagesByConv: {
        ...s.messagesByConv,
        [conversationId]: page.items,
      },
    }));
  },

  sendMessage: async (conversationId, plaintext, type = 'TEXT', replyToMessageId) => {
    const encrypted = cryptoService.encryptMessage(plaintext);
    const clientMessageId = cryptoService.generateClientMessageId();
    const sent = await api.sendMessage({
      clientMessageId,
      conversationId,
      type,
      ciphertext: encrypted.ciphertext,
      nonce: encrypted.nonce,
      algorithm: encrypted.algorithm,
      replyToMessageId,
    });
    get().ingestIncomingMessage(sent);
  },

  ingestIncomingMessage: (msg) => {
    set((s) => {
      const existing = s.messagesByConv[msg.conversationId] ?? [];
      const idx = existing.findIndex((m) => m.id === msg.id);
      const nextList =
        idx >= 0
          ? existing.map((m, i) => (i === idx ? msg : m))
          : [msg, ...existing];

      const convs = s.conversations.map((c) =>
        c.id === msg.conversationId
          ? { ...c, lastMessage: msg, lastMessageAt: msg.createdAt }
          : c,
      );
      return {
        messagesByConv: { ...s.messagesByConv, [msg.conversationId]: nextList },
        conversations: convs,
      };
    });
  },

  setTyping: (conversationId, typing) =>
    set((s) => ({ typingByConv: { ...s.typingByConv, [conversationId]: typing } })),

  updatePresence: (userId, online) =>
    set((s) => ({
      conversations: s.conversations.map((c) =>
        c.peer && c.peer.id === userId ? { ...c, peer: { ...c.peer, online } } : c,
      ),
    })),
}));
