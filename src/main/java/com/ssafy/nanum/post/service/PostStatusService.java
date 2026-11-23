package com.ssafy.nanum.post.service;

import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import com.ssafy.nanum.post.domain.Post;
import com.ssafy.nanum.post.repository.PostMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 게시글 상태 전이 전담 (§8 Post). PostMapper 외 의존이 없어
 * 핵심 도메인(auction·trade)에서 순환 참조 없이 호출할 수 있다.
 */
@Service
@Transactional(readOnly = true)
public class PostStatusService {

	private final PostMapper postMapper;

	public PostStatusService(PostMapper postMapper) {
		this.postMapper = postMapper;
	}

	@Transactional
	public Post changeStatus(Long postId, Post.Status newStatus) {
		Post post = getPost(postId);
		if (!canChangeStatus(post.getStatus(), newStatus)) {
			throw new BusinessException(ErrorCode.POST_NOT_EDITABLE);
		}
		postMapper.updateStatus(postId, newStatus);
		post.changeStatus(newStatus);
		return post;
	}

	@Transactional
	public void markReserved(Long postId) {
		Post post = getPost(postId);
		if (post.getStatus() != Post.Status.OPEN) {
			throw new BusinessException(ErrorCode.POST_INVALID_STATE);
		}
		changeStatus(postId, Post.Status.RESERVED);
	}

	@Transactional
	public void markCompleted(Long postId) {
		Post post = getPost(postId);
		if (post.getStatus() == Post.Status.OPEN) {
			changeStatus(postId, Post.Status.RESERVED);
			changeStatus(postId, Post.Status.IN_TRADE);
			changeStatus(postId, Post.Status.COMPLETED);
			return;
		}
		if (post.getStatus() == Post.Status.RESERVED) {
			changeStatus(postId, Post.Status.IN_TRADE);
			changeStatus(postId, Post.Status.COMPLETED);
			return;
		}
		if (post.getStatus() == Post.Status.IN_TRADE) {
			changeStatus(postId, Post.Status.COMPLETED);
			return;
		}
		throw new BusinessException(ErrorCode.POST_INVALID_STATE);
	}

	@Transactional
	public void markCanceled(Long postId) {
		Post post = getPost(postId);
		if (post.getStatus() == Post.Status.OPEN
			|| post.getStatus() == Post.Status.RESERVED
			|| post.getStatus() == Post.Status.IN_TRADE) {
			changeStatus(postId, Post.Status.CANCELED);
			return;
		}
		throw new BusinessException(ErrorCode.POST_INVALID_STATE);
	}

	@Transactional
	public void reopenDonationAfterTradeCanceled(Long postId) {
		Post post = getPost(postId);
		if (post.getTradeType() != Post.TradeType.DONATION) {
			throw new BusinessException(ErrorCode.POST_INVALID_STATE);
		}
		if (post.getStatus() == Post.Status.RESERVED || post.getStatus() == Post.Status.IN_TRADE) {
			postMapper.updateStatus(postId, Post.Status.OPEN);
			post.changeStatus(Post.Status.OPEN);
			return;
		}
		throw new BusinessException(ErrorCode.POST_INVALID_STATE);
	}

	private Post getPost(Long postId) {
		return postMapper.findById(postId)
			.orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
	}

	private boolean canChangeStatus(Post.Status currentStatus, Post.Status newStatus) {
		if (currentStatus == null || newStatus == null || currentStatus == newStatus) {
			return false;
		}
		if (newStatus == Post.Status.HIDDEN) {
			return true;
		}
		return switch (currentStatus) {
			case OPEN -> newStatus == Post.Status.RESERVED
				|| newStatus == Post.Status.CANCELED
				|| newStatus == Post.Status.DELETED;
			case RESERVED -> newStatus == Post.Status.IN_TRADE || newStatus == Post.Status.CANCELED;
			case IN_TRADE -> newStatus == Post.Status.COMPLETED || newStatus == Post.Status.CANCELED;
			case COMPLETED, CANCELED -> newStatus == Post.Status.DELETED;
			case HIDDEN, DELETED -> false;
		};
	}
}
