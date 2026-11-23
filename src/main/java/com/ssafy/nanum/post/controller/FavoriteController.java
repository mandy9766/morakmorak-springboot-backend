package com.ssafy.nanum.post.controller;

import com.ssafy.nanum.global.response.PageResponse;
import com.ssafy.nanum.global.security.annotation.AuthMember;
import com.ssafy.nanum.post.domain.Post;
import com.ssafy.nanum.post.dto.PostListResponse;
import com.ssafy.nanum.post.repository.PostSearchCondition;
import com.ssafy.nanum.post.service.PostService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/members/me/favorites")
public class FavoriteController {

	private final PostService postService;

	public FavoriteController(PostService postService) {
		this.postService = postService;
	}

	@GetMapping
	public ResponseEntity<PageResponse<PostListResponse>> listFavorites(
		@AuthMember Long memberId,
		@RequestParam(required = false) Post.TradeType type,
		@RequestParam(required = false) Post.TradeType tradeType,
		@RequestParam(required = false) String category,
		@RequestParam(required = false) String location,
		@RequestParam(required = false) String region,
		@RequestParam(required = false) String q,
		@RequestParam(required = false) String keyword,
		@RequestParam(defaultValue = "LATEST") String sort,
		@RequestParam(defaultValue = "0") int page,
		@RequestParam(defaultValue = "10") int size
	) {
		Post.TradeType nextTradeType = tradeType == null ? type : tradeType;
		String nextLocation = hasText(region) ? region : location;
		String nextKeyword = hasText(keyword) ? keyword : q;
		PostSearchCondition condition = PostSearchCondition.forFavorites(
			nextTradeType,
			category,
			nextLocation,
			nextKeyword,
			sort,
			page,
			size
		);
		return ResponseEntity.ok(postService.listFavorites(memberId, condition, page, size));
	}

	private boolean hasText(String value) {
		return value != null && !value.isBlank();
	}
}
