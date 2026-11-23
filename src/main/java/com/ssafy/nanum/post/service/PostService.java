package com.ssafy.nanum.post.service;

import com.ssafy.nanum.auction.domain.Auction;
import com.ssafy.nanum.auction.application.AuctionService;
import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import com.ssafy.nanum.global.response.PageResponse;
import com.ssafy.nanum.global.storage.StoredFile;
import com.ssafy.nanum.member.domain.Member;
import com.ssafy.nanum.member.service.MemberService;
import com.ssafy.nanum.post.domain.Post;
import com.ssafy.nanum.post.domain.PostFavorite;
import com.ssafy.nanum.post.domain.PostImage;
import com.ssafy.nanum.post.dto.PostDetailResponse;
import com.ssafy.nanum.post.dto.PostCreateRequest;
import com.ssafy.nanum.post.dto.PostListResponse;
import com.ssafy.nanum.post.dto.PostUpdateRequest;
import com.ssafy.nanum.post.repository.FavoriteMapper;
import com.ssafy.nanum.post.repository.PostImageMapper;
import com.ssafy.nanum.post.repository.PostMapper;
import com.ssafy.nanum.post.repository.PostSearchCondition;
import com.ssafy.nanum.trade.infrastructure.TradeQueryMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@Transactional(readOnly = true)
public class PostService {

	private final PostMapper postMapper;
	private final PostImageMapper postImageMapper;
	private final FavoriteMapper favoriteMapper;
	private final AuctionService auctionService;
	private final MemberService memberService;
	private final PostStatusService postStatusService;
	private final TradeQueryMapper tradeQueryMapper;

	public PostService(
		PostMapper postMapper,
		PostImageMapper postImageMapper,
		FavoriteMapper favoriteMapper,
		AuctionService auctionService,
		MemberService memberService,
		PostStatusService postStatusService,
		TradeQueryMapper tradeQueryMapper
	) {
		this.postMapper = postMapper;
		this.postImageMapper = postImageMapper;
		this.favoriteMapper = favoriteMapper;
		this.auctionService = auctionService;
		this.memberService = memberService;
		this.postStatusService = postStatusService;
		this.tradeQueryMapper = tradeQueryMapper;
	}

	public PageResponse<PostListResponse> list(PostSearchCondition condition, int page, int size) {
		List<PostListResponse> content = toListResponses(postMapper.list(condition));
		long totalElements = postMapper.count(condition);
		return PageResponse.of(content, Math.max(0, page), Math.max(1, Math.min(size, 50)), totalElements);
	}

	public PageResponse<PostListResponse> listFavorites(Long memberId, PostSearchCondition condition, int page, int size) {
		List<PostListResponse> content = toListResponses(favoriteMapper.listByMember(memberId, condition));
		long totalElements = favoriteMapper.countByMember(memberId, condition);
		return PageResponse.of(content, Math.max(0, page), Math.max(1, Math.min(size, 50)), totalElements);
	}

	public PageResponse<PostListResponse> listMyPosts(Long memberId, Post.Status status, int page, int size) {
		int safePage = Math.max(0, page);
		int safeSize = Math.max(1, Math.min(size, 50));
		int offset = safePage * safeSize;
		List<PostListResponse> content = toListResponses(postMapper.listByMember(memberId, status, safeSize, offset));
		long totalElements = postMapper.countByMember(memberId, status);
		return PageResponse.of(content, safePage, safeSize, totalElements);
	}

	// 목록의 경매 게시글 auction을 1회 IN 조회로 모아 N+1을 제거 (CLAUDE.md §12)
	private List<PostListResponse> toListResponses(List<Post> posts) {
		List<Long> auctionPostIds = posts.stream()
			.filter(post -> post.getTradeType() == Post.TradeType.AUCTION)
			.map(Post::getPostId)
			.toList();
		java.util.Map<Long, Auction> auctionsByPostId = auctionService.mapByPostIds(auctionPostIds);
		return posts.stream()
			.map(post -> PostListResponse.from(post, auctionsByPostId.get(post.getPostId())))
			.toList();
	}

	@Transactional
	public PostDetailResponse getDetail(Long postId) {
		return getDetail(postId, null);
	}

	@Transactional
	public PostDetailResponse getDetail(Long postId, Long viewerMemberId) {
		Post post = getPost(postId);
		postMapper.incrementView(postId);
		post.increaseView();

		Member author = memberService.getById(post.getMemberId());
		List<PostImage> images = postImageMapper.findByPostId(postId);
		Auction auction = findAuction(post);
		long bidderCount = countDistinctBidders(auction);
		Long tradeId = tradeQueryMapper.findTradeIdByPostId(postId).orElse(null);
		Long chatRoomId = resolveChatRoomId(postId, viewerMemberId);
		return PostDetailResponse.from(post, author, images, auction, bidderCount, tradeId, chatRoomId);
	}

	@Transactional
	public Post create(Long memberId, PostCreateRequest request, List<StoredFile> storedImages) {
		validateImages(storedImages);

		Post post = Post.create(
			memberId,
			request.title().trim(),
			request.content().trim(),
			request.tradeType(),
			request.category().trim(),
			normalizeNullable(request.location()),
			storedImages.get(0).url()
		);
		postMapper.insert(post);

		List<PostImage> images = toPostImages(post.getPostId(), storedImages);
		postImageMapper.insertAll(images);

		if (post.getTradeType() == Post.TradeType.AUCTION) {
			auctionService.createForPost(
				post.getPostId(),
				request.startPrice(),
				request.buyNowPrice(),
				request.endAt()
			);
		}

		return post;
	}

	public void validateCreateRequest(PostCreateRequest request) {
		validateAuctionFields(request);
	}

	public void validateCanUpdate(Long memberId, Long postId) {
		Post post = getPost(postId);
		validateOwner(post, memberId);
		validateEditable(post);
		validateNotBidded(post);
	}

	@Transactional
	public PostDetailResponse update(Long memberId, Long postId, PostUpdateRequest request, List<StoredFile> storedImages) {
		Post post = getPost(postId);
		validateOwner(post, memberId);
		validateEditable(post);
		validateNotBidded(post);

		List<PostImage> existingImages = postImageMapper.findByPostId(postId);
		List<Long> keepImageIds = normalizeKeepImageIds(request.keepImageIds(), existingImages);
		int newImageCount = storedImages == null ? 0 : storedImages.size();
		if (keepImageIds.isEmpty() && newImageCount == 0) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED, "이미지는 최소 1장 이상 첨부해야 합니다.", "images");
		}

		post.update(
			request.title().trim(),
			request.content().trim(),
			request.category().trim(),
			normalizeNullable(request.location()),
			resolveThumbnail(existingImages, keepImageIds, storedImages)
		);
		postMapper.update(post);
		applyImageDiff(postId, keepImageIds, storedImages);

		return getDetailWithoutIncrement(postId);
	}

	@Transactional
	public void delete(Long memberId, Long postId) {
		Post post = getPost(postId);
		validateOwner(post, memberId);
		validateDeletable(post);
		changeStatus(postId, Post.Status.DELETED);
	}

	@Transactional
	public Post changeStatus(Long postId, Post.Status newStatus) {
		return postStatusService.changeStatus(postId, newStatus);
	}

	@Transactional
	public void markReserved(Long postId) {
		postStatusService.markReserved(postId);
	}

	@Transactional
	public void markCompleted(Long postId) {
		postStatusService.markCompleted(postId);
	}

	@Transactional
	public void markCanceled(Long postId) {
		postStatusService.markCanceled(postId);
	}

	@Transactional
	public void reopenDonationAfterTradeCanceled(Long postId) {
		postStatusService.reopenDonationAfterTradeCanceled(postId);
	}

	@Transactional
	public void addFavorite(Long memberId, Long postId) {
		getPost(postId);
		if (favoriteMapper.exists(postId, memberId)) {
			throw new BusinessException(ErrorCode.FAVORITE_DUPLICATED);
		}
		try {
			favoriteMapper.insert(PostFavorite.create(postId, memberId));
		} catch (DuplicateKeyException e) {
			throw new BusinessException(ErrorCode.FAVORITE_DUPLICATED);
		}
		postMapper.syncFavoriteCount(postId);
	}

	@Transactional
	public void removeFavorite(Long memberId, Long postId) {
		getPost(postId);
		favoriteMapper.delete(postId, memberId);
		postMapper.syncFavoriteCount(postId);
	}

	private void validateImages(List<StoredFile> storedImages) {
		if (storedImages == null || storedImages.isEmpty()) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED, "이미지는 최소 1장 이상 첨부해야 합니다.", "images");
		}
	}

	private void validateAuctionFields(PostCreateRequest request) {
		if (request.tradeType() == Post.TradeType.DONATION) {
			return;
		}
		if (request.startPrice() == null || request.startPrice() <= 0) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED, "경매 시작가는 0보다 커야 합니다.", "startPrice");
		}
		if (request.buyNowPrice() != null && request.buyNowPrice() < request.startPrice()) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED, "즉시구매가는 시작가보다 작을 수 없습니다.", "buyNowPrice");
		}
		if (request.endAt() == null || !request.endAt().isAfter(LocalDateTime.now())) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED, "경매 종료 시간은 현재 이후여야 합니다.", "endAt");
		}
	}

	private List<PostImage> toPostImages(Long postId, List<StoredFile> storedImages) {
		for (int index = 0; index < storedImages.size(); index++) {
			if (storedImages.get(index) == null) {
				throw new BusinessException(ErrorCode.VALIDATION_FAILED, "저장된 이미지 정보가 올바르지 않습니다.", "images");
			}
		}
		return java.util.stream.IntStream.range(0, storedImages.size())
			.mapToObj(index -> {
				StoredFile file = storedImages.get(index);
				return PostImage.create(
					postId,
					file.url(),
					file.originalFileName(),
					file.storedFileName(),
					index
				);
			})
			.toList();
	}

	private List<PostImage> toPostImages(Long postId, List<StoredFile> storedImages, int startSortOrder) {
		if (storedImages == null || storedImages.isEmpty()) {
			return List.of();
		}
		return java.util.stream.IntStream.range(0, storedImages.size())
			.mapToObj(index -> {
				StoredFile file = storedImages.get(index);
				return PostImage.create(
					postId,
					file.url(),
					file.originalFileName(),
					file.storedFileName(),
					startSortOrder + index
				);
			})
			.toList();
	}

	private String normalizeNullable(String value) {
		if (!StringUtils.hasText(value)) {
			return null;
		}
		return value.trim();
	}

	// 다른 컨텍스트(예: 나눔)가 게시글 작성자/거래방식/상태를 조회할 때 사용하는 읽기 메서드
	public Post getById(Long postId) {
		return getPost(postId);
	}

	private Post getPost(Long postId) {
		return postMapper.findById(postId)
			.orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
	}

	private PostDetailResponse getDetailWithoutIncrement(Long postId) {
		Post post = getPost(postId);
		Member author = memberService.getById(post.getMemberId());
		List<PostImage> images = postImageMapper.findByPostId(postId);
		Auction auction = findAuction(post);
		long bidderCount = countDistinctBidders(auction);
		Long tradeId = tradeQueryMapper.findTradeIdByPostId(postId).orElse(null);
		return PostDetailResponse.from(post, author, images, auction, bidderCount, tradeId, null);
	}

	private Long resolveChatRoomId(Long postId, Long viewerMemberId) {
		if (viewerMemberId == null) {
			return null;
		}
		return tradeQueryMapper.findActiveChatRoomIdByPostIdAndMemberId(postId, viewerMemberId).orElse(null);
	}

	private Auction findAuction(Post post) {
		if (post.getTradeType() != Post.TradeType.AUCTION) {
			return null;
		}
		return auctionService.findByPostId(post.getPostId());
	}

	private long countDistinctBidders(Auction auction) {
		if (auction == null) {
			return 0L;
		}
		return auctionService.countDistinctBidders(auction.getAuctionId());
	}

	private void validateOwner(Post post, Long memberId) {
		if (!post.isOwner(memberId)) {
			throw new BusinessException(ErrorCode.FORBIDDEN);
		}
	}

	private void validateEditable(Post post) {
		if (!post.isEditable()) {
			throw new BusinessException(ErrorCode.POST_NOT_EDITABLE);
		}
	}

	private void validateDeletable(Post post) {
		if (post.getStatus() == Post.Status.OPEN) {
			validateNotBidded(post);
			return;
		}
		if (post.getStatus() == Post.Status.COMPLETED || post.getStatus() == Post.Status.CANCELED) {
			return;
		}
		throw new BusinessException(ErrorCode.POST_NOT_EDITABLE);
	}

	private void validateNotBidded(Post post) {
		if (post.getTradeType() == Post.TradeType.AUCTION && auctionService.hasBids(post.getPostId())) {
			throw new BusinessException(ErrorCode.AUCTION_HAS_BIDS);
		}
	}

	private List<Long> normalizeKeepImageIds(List<Long> keepImageIds, List<PostImage> existingImages) {
		Set<Long> existingIds = new HashSet<>(existingImages.stream().map(PostImage::getImageId).toList());
		List<Long> result = new ArrayList<>();
		for (Long imageId : keepImageIds) {
			if (imageId == null || !existingIds.contains(imageId) || result.contains(imageId)) {
				continue;
			}
			result.add(imageId);
		}
		return result;
	}

	private String resolveThumbnail(List<PostImage> existingImages, List<Long> keepImageIds, List<StoredFile> storedImages) {
		if (!keepImageIds.isEmpty()) {
			Long firstId = keepImageIds.get(0);
			return existingImages.stream()
				.filter(image -> image.getImageId().equals(firstId))
				.findFirst()
				.map(PostImage::getImageUrl)
				.orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_FAILED, "이미지 정보가 올바르지 않습니다.", "images"));
		}
		return storedImages.get(0).url();
	}

	private void applyImageDiff(Long postId, List<Long> keepImageIds, List<StoredFile> storedImages) {
		postImageMapper.deleteExceptIds(postId, keepImageIds);
		for (int index = 0; index < keepImageIds.size(); index++) {
			postImageMapper.updateSortOrder(keepImageIds.get(index), index);
		}
		List<PostImage> newImages = toPostImages(postId, storedImages, keepImageIds.size());
		if (!newImages.isEmpty()) {
			postImageMapper.insertAll(newImages);
		}
	}
}
