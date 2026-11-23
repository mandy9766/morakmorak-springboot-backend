import SockJS from 'sockjs-client'
import { useApi } from '@/composables/useApi'
import type { ChatMessage, ChatRoom, ChatSendPayload } from '@/types/chat'

function stompFrame(command: string, headers: Record<string, string>, body = '') {
  const headerLines = Object.entries(headers).map(([key, value]) => `${key}:${value}`)
  return `${command}\n${headerLines.join('\n')}\n\n${body}\0`
}

function parseStompFrames(chunk: string) {
  return chunk
    .split('\0')
    .filter(Boolean)
    .map((raw) => {
      const [head, body = ''] = raw.split('\n\n')
      const lines = head.split('\n')
      const command = lines.shift() || ''
      const headers: Record<string, string> = {}
      for (const line of lines) {
        const index = line.indexOf(':')
        if (index > -1) headers[line.slice(0, index)] = line.slice(index + 1)
      }
      return { command, headers, body }
    })
}

export function useChat() {
  const { loading, error, request } = useApi()

  function fetchRooms(): Promise<ChatRoom[]> {
    return request('/api/chat-rooms', {
      method: 'GET',
    }, '채팅방 목록을 불러오지 못했어요.')
  }

  function fetchRoom(chatRoomId: number): Promise<ChatRoom> {
    return request(`/api/chat-rooms/${chatRoomId}`, {
      method: 'GET',
    }, '채팅방 정보를 불러오지 못했어요.')
  }

  function fetchMessages(chatRoomId: number, cursor?: number, size = 30, fromLastRead = false): Promise<ChatMessage[]> {
    const params = new URLSearchParams({ size: String(size) })
    if (cursor) params.set('cursor', String(cursor))
    if (fromLastRead) params.set('fromLastRead', 'true')
    return request(`/api/chat-rooms/${chatRoomId}/messages?${params.toString()}`, {
      method: 'GET',
    }, '채팅 메시지를 불러오지 못했어요.')
  }

  function markRead(chatRoomId: number, lastReadMessageId?: number): Promise<void> {
    return request(`/api/chat-rooms/${chatRoomId}/read`, {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ lastReadMessageId: lastReadMessageId ?? null }),
    }, '채팅방 읽음 처리에 실패했어요.')
  }

  return {
    loading,
    error,
    fetchRooms,
    fetchRoom,
    fetchMessages,
    markRead,
  }
}

export function createChatSocket(
  chatRoomId: number,
  token: string,
  onMessage: (message: ChatMessage) => void,
  onStatus?: (status: 'connecting' | 'connected' | 'closed' | 'error') => void,
) {
  let socket: WebSocket | null = new SockJS('/ws-stomp')
  let connected = false

  socket.onopen = () => {
    onStatus?.('connecting')
    socket?.send(stompFrame('CONNECT', {
      'accept-version': '1.2',
      'heart-beat': '0,0',
      Authorization: `Bearer ${token}`,
    }))
  }

  socket.onmessage = (event) => {
    for (const frame of parseStompFrames(String(event.data))) {
      if (frame.command === 'CONNECTED') {
        connected = true
        onStatus?.('connected')
        socket?.send(stompFrame('SUBSCRIBE', {
          id: `chat-${chatRoomId}`,
          destination: `/topic/chat/${chatRoomId}`,
          ack: 'auto',
        }))
      }
      if (frame.command === 'MESSAGE' && frame.body) {
        onMessage(JSON.parse(frame.body) as ChatMessage)
      }
      if (frame.command === 'ERROR') {
        onStatus?.('error')
      }
    }
  }

  socket.onclose = () => onStatus?.(connected ? 'closed' : 'error')

  return {
    send(payload: string | ChatSendPayload) {
      if (!socket || socket.readyState !== WebSocket.OPEN || !connected) return false
      const body = typeof payload === 'string' ? { content: payload } : payload
      socket.send(stompFrame('SEND', {
        destination: `/app/chat/${chatRoomId}`,
        'content-type': 'application/json',
      }, JSON.stringify(body)))
      return true
    },
    close() {
      if (!socket) return
      if (socket.readyState === WebSocket.OPEN && connected) {
        socket.send(stompFrame('DISCONNECT', { receipt: `bye-${Date.now()}` }))
      }
      socket.close()
      socket = null
    },
  }
}

export function createChatRoomListSocket(
  memberId: number,
  token: string,
  onRoomUpdated: (room: ChatRoom) => void,
  onStatus?: (status: 'connecting' | 'connected' | 'closed' | 'error') => void,
) {
  let socket: WebSocket | null = new SockJS('/ws-stomp')
  let connected = false

  socket.onopen = () => {
    onStatus?.('connecting')
    socket?.send(stompFrame('CONNECT', {
      'accept-version': '1.2',
      'heart-beat': '0,0',
      Authorization: `Bearer ${token}`,
    }))
  }

  socket.onmessage = (event) => {
    for (const frame of parseStompFrames(String(event.data))) {
      if (frame.command === 'CONNECTED') {
        connected = true
        onStatus?.('connected')
        socket?.send(stompFrame('SUBSCRIBE', {
          id: `chat-room-list-${memberId}`,
          destination: `/topic/members/${memberId}/chat-rooms`,
          ack: 'auto',
        }))
      }
      if (frame.command === 'MESSAGE' && frame.body) {
        onRoomUpdated(JSON.parse(frame.body) as ChatRoom)
      }
      if (frame.command === 'ERROR') {
        onStatus?.('error')
      }
    }
  }

  socket.onclose = () => onStatus?.(connected ? 'closed' : 'error')

  return {
    close() {
      if (!socket) return
      if (socket.readyState === WebSocket.OPEN && connected) {
        socket.send(stompFrame('DISCONNECT', { receipt: `bye-${Date.now()}` }))
      }
      socket.close()
      socket = null
    },
  }
}
