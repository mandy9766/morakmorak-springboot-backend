import { ref } from 'vue'
import SockJS from 'sockjs-client'
import { useApi } from '@/composables/useApi'
import { HttpError } from '@/types/auth'
import type { NotificationItem } from '@/types/notification'

export const notificationUnreadCount = ref(0)

export function setNotificationUnreadCount(count: number) {
  notificationUnreadCount.value = Math.max(0, count)
}

export function incrementNotificationUnreadCount(count = 1) {
  notificationUnreadCount.value += count
}

export function decrementNotificationUnreadCount(count = 1) {
  notificationUnreadCount.value = Math.max(0, notificationUnreadCount.value - count)
}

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

export function useNotification() {
  const { loading, error, request } = useApi()

  async function requestNotification<T>(
    path: string,
    init: Omit<RequestInit, 'headers'> & { headers?: HeadersInit },
    fallback: string,
  ): Promise<T> {
    try {
      return await request<T>(path, init, fallback)
    } catch (e) {
      if (e instanceof HttpError && e.status === 401) {
        setNotificationUnreadCount(0)
      }
      throw e
    }
  }

  function list(cursor?: number, size = 20): Promise<NotificationItem[]> {
    const params = new URLSearchParams({ size: String(size) })
    if (cursor) params.set('cursor', String(cursor))
    return requestNotification(`/api/notifications?${params.toString()}`, {
      method: 'GET',
    }, '알림 목록을 불러오지 못했어요.')
  }

  async function unreadCount(): Promise<number> {
    const count = await requestNotification<number>('/api/notifications/unread-count', {
      method: 'GET',
    }, '알림 개수를 불러오지 못했어요.')
    setNotificationUnreadCount(count)
    return count
  }

  function markRead(notificationId: number): Promise<void> {
    return requestNotification(`/api/notifications/${notificationId}/read`, {
      method: 'PATCH',
    }, '알림을 읽음 처리하지 못했어요.')
  }

  async function markAllRead(): Promise<void> {
    await requestNotification('/api/notifications/read-all', {
      method: 'PATCH',
    }, '알림을 모두 읽음 처리하지 못했어요.')
    setNotificationUnreadCount(0)
  }

  return { loading, error, list, unreadCount, markRead, markAllRead }
}

export function createNotificationSocket(
  token: string,
  memberId: number,
  onNotification: (notification: NotificationItem) => void,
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
          id: 'notifications',
          destination: `/topic/members/${memberId}/notifications`,
          ack: 'auto',
        }))
      }
      if (frame.command === 'MESSAGE' && frame.body) {
        onNotification(JSON.parse(frame.body) as NotificationItem)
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
