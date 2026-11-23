import SockJS from 'sockjs-client'
import { useApi } from '@/composables/useApi'
import type {
  AuctionBidBroadcast,
  BidConfirmResult,
  BidHistoryItem,
  BuyNowConfirmResult,
} from '@/types/auction'
import type { PageResponse } from '@/types/post'

export function useAuction() {
  const { loading, error, request } = useApi()

  function placeBid(auctionId: number, bidPrice: number): Promise<BidConfirmResult> {
    return request(`/api/auctions/${auctionId}/bids`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ bidPrice }),
    }, '입찰에 실패했어요.')
  }

  function fetchBidHistory(auctionId: number, page = 0, size = 10): Promise<PageResponse<BidHistoryItem>> {
    return request(`/api/auctions/${auctionId}/bids?page=${page}&size=${size}`, {
      method: 'GET',
    }, '입찰 내역을 불러오지 못했어요.')
  }

  function buyNow(auctionId: number): Promise<BuyNowConfirmResult> {
    return request(`/api/auctions/${auctionId}/buy-now`, {
      method: 'POST',
    }, '즉시구매에 실패했어요.')
  }

  return { loading, error, placeBid, fetchBidHistory, buyNow }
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

export function createAuctionSocket(
  auctionId: number,
  token: string | null,
  onMessage: (message: AuctionBidBroadcast) => void,
  onStatus?: (status: 'connecting' | 'connected' | 'closed' | 'error') => void,
) {
  let socket: WebSocket | null = new SockJS('/ws-stomp')
  let connected = false

  socket.onopen = () => {
    onStatus?.('connecting')
    const headers: Record<string, string> = {
      'accept-version': '1.2',
      'heart-beat': '0,0',
    }
    if (token) headers.Authorization = `Bearer ${token}`
    socket?.send(stompFrame('CONNECT', headers))
  }

  socket.onmessage = (event) => {
    for (const frame of parseStompFrames(String(event.data))) {
      if (frame.command === 'CONNECTED') {
        connected = true
        onStatus?.('connected')
        socket?.send(stompFrame('SUBSCRIBE', {
          id: `auction-${auctionId}`,
          destination: `/topic/auction/${auctionId}`,
          ack: 'auto',
        }))
      }
      if (frame.command === 'MESSAGE' && frame.body) {
        onMessage(JSON.parse(frame.body) as AuctionBidBroadcast)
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
