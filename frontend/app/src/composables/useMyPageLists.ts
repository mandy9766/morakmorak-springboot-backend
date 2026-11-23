import { useApi } from '@/composables/useApi'
import type { PageResponse } from '@/types/post'
import type {
  MyBid,
  MyBidStatusFilter,
  MyDonation,
  MyDonationStatusFilter,
  MyPayment,
  MyPaymentStatusFilter,
  MyPost,
  MyPostStatusFilter,
  MyPostTypeFilter,
  MyTrade,
  MyTradeRole,
  MyTradeStatusFilter,
  PaymentRole,
} from '@/types/mypageLists'

export function useMyPageLists() {
  const { loading, error, request } = useApi()

  function fetchMyPosts(page: number, status: MyPostStatusFilter, type: MyPostTypeFilter = '', size = 10): Promise<PageResponse<MyPost>> {
    const q = pageQuery(page, size)
    if (status) q.set('status', status)
    if (type) q.set('type', type)
    return request(`/api/members/me/posts?${q.toString()}`, {
      method: 'GET',
    }, '내 게시글을 불러오지 못했어요.')
  }

  function fetchMyDonations(page: number, status: MyDonationStatusFilter, size = 10): Promise<PageResponse<MyDonation>> {
    const q = pageQuery(page, size)
    if (status) q.set('status', status)
    q.set('sort', 'appliedAt,desc')
    return request(`/api/members/me/share-applications?${q.toString()}`, {
      method: 'GET',
    }, '나눔 신청 내역을 불러오지 못했어요.')
  }

  function fetchMyBids(page: number, status: MyBidStatusFilter, size = 10): Promise<PageResponse<MyBid>> {
    const q = pageQuery(page, size)
    if (status) q.set('status', status)
    return request(`/api/members/me/bids?${q.toString()}`, {
      method: 'GET',
    }, '내 입찰을 불러오지 못했어요.')
  }

  function fetchMyTrades(
    page: number,
    status: MyTradeStatusFilter,
    role: MyTradeRole | '',
    size = 10,
  ): Promise<PageResponse<MyTrade>> {
    const q = pageQuery(page, size)
    if (status) q.set('status', status)
    if (role) q.set('role', role)
    q.set('sort', 'createdAt,desc')
    return request(`/api/members/me/trades?${q.toString()}`, {
      method: 'GET',
    }, '내 거래를 불러오지 못했어요.')
  }

  function fetchMyPayments(
    page: number,
    status: MyPaymentStatusFilter,
    role: PaymentRole,
    size = 10,
  ): Promise<PageResponse<MyPayment>> {
    const q = pageQuery(page, size)
    if (status) q.set('status', status)
    q.set('role', role)
    return request(`/api/members/me/payments?${q.toString()}`, {
      method: 'GET',
    }, '결제 내역을 불러오지 못했어요.')
  }

  return { loading, error, fetchMyPosts, fetchMyDonations, fetchMyBids, fetchMyTrades, fetchMyPayments }
}

function pageQuery(page: number, size: number): URLSearchParams {
  const q = new URLSearchParams()
  q.set('page', String(page))
  q.set('size', String(size))
  return q
}
