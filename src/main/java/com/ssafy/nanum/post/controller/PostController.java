package com.ssafy.nanum.post.controller;

import com.ssafy.nanum.global.response.PageResponse;
import com.ssafy.nanum.global.security.annotation.AuthMember;
import com.ssafy.nanum.global.storage.FileStorage;
import com.ssafy.nanum.global.storage.StoredFile;
import com.ssafy.nanum.post.domain.Post;
import com.ssafy.nanum.post.dto.PostCreateRequest;
import com.ssafy.nanum.post.dto.PostCreateResponse;
import com.ssafy.nanum.post.dto.PostDetailResponse;
import com.ssafy.nanum.post.dto.PostListResponse;
import com.ssafy.nanum.post.dto.PostUpdateRequest;
import com.ssafy.nanum.post.repository.PostSearchCondition;
import com.ssafy.nanum.post.service.PostService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import com.ssafy.nanum.global.security.UserPrincipal;

@RestController
@RequestMapping("/api/posts")
public class PostController {

	private static final String POST_IMAGE_DIRECTORY = "posts";

	private final PostService postService;
	private final FileStorage fileStorage;

	public PostController(PostService postService, FileStorage fileStorage) {
		this.postService = postService;
		this.fileStorage = fileStorage;
	}

	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<PostCreateResponse> create(
		@AuthMember Long memberId,
		@Valid @RequestPart("metadata") PostCreateRequest request,
		@RequestPart("images") List<MultipartFile> images
	) {
		postService.validateCreateRequest(request);
		List<StoredFile> storedImages = fileStorage.storeAll(images, POST_IMAGE_DIRECTORY);
		Post post;
		try {
			post = postService.create(memberId, request, storedImages);
		} catch (RuntimeException exception) {
			deleteQuietly(storedImages);
			throw exception;
		}
		return ResponseEntity
			.created(URI.create("/api/posts/" + post.getPostId()))
			.body(PostCreateResponse.from(post));
	}

	@GetMapping
	public ResponseEntity<PageResponse<PostListResponse>> list(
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
		PostSearchCondition condition = PostSearchCondition.of(
			nextTradeType,
			category,
			nextLocation,
			nextKeyword,
			sort,
			page,
			size
		);
		return ResponseEntity.ok(postService.list(condition, page, size));
	}

	@GetMapping("/{postId}")
	public ResponseEntity<PostDetailResponse> getDetail(
		@PathVariable Long postId,
		Authentication authentication
	) {
		return ResponseEntity.ok(postService.getDetail(postId, currentMemberId(authentication)));
	}

	@PutMapping(value = "/{postId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<PostDetailResponse> update(
		@AuthMember Long memberId,
		@PathVariable Long postId,
		@Valid @RequestPart("metadata") PostUpdateRequest request,
		@RequestPart(value = "images", required = false) List<MultipartFile> images
	) {
		postService.validateCanUpdate(memberId, postId);
		List<StoredFile> storedImages = hasImages(images)
			? fileStorage.storeAll(images, POST_IMAGE_DIRECTORY)
			: List.of();
		return ResponseEntity.ok(postService.update(memberId, postId, request, storedImages));
	}

	@DeleteMapping("/{postId}")
	public ResponseEntity<Void> delete(
		@AuthMember Long memberId,
		@PathVariable Long postId
	) {
		postService.delete(memberId, postId);
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/{postId}/favorites")
	public ResponseEntity<Void> addFavorite(
		@AuthMember Long memberId,
		@PathVariable Long postId
	) {
		postService.addFavorite(memberId, postId);
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/{postId}/favorites")
	public ResponseEntity<Void> removeFavorite(
		@AuthMember Long memberId,
		@PathVariable Long postId
	) {
		postService.removeFavorite(memberId, postId);
		return ResponseEntity.noContent().build();
	}

	private boolean hasText(String value) {
		return value != null && !value.isBlank();
	}

	private boolean hasImages(List<MultipartFile> images) {
		return images != null && !images.isEmpty();
	}

	private Long currentMemberId(Authentication authentication) {
		if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
			return null;
		}
		return principal.memberId();
	}

	// 게시글 INSERT 실패 시 디스크에 남은 이미지를 고아로 두지 않는다. 삭제 실패가 원본 예외를 가리지 않도록 무시.
	private void deleteQuietly(List<StoredFile> storedImages) {
		for (StoredFile storedImage : storedImages) {
			try {
				fileStorage.delete(storedImage.storedPath());
			} catch (RuntimeException ignored) {
				// 보상 삭제 실패는 무시 — 원본 예외 전파 우선
			}
		}
	}
}
