package com.ssafy.nanum.post.controller;

import com.ssafy.nanum.global.response.PageResponse;
import com.ssafy.nanum.global.security.annotation.AuthMember;
import com.ssafy.nanum.post.domain.Post;
import com.ssafy.nanum.post.dto.PostListResponse;
import com.ssafy.nanum.post.service.PostService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/members/me/posts")
public class MyPostController {

	private final PostService postService;

	public MyPostController(PostService postService) {
		this.postService = postService;
	}

	@GetMapping
	public ResponseEntity<PageResponse<PostListResponse>> listMyPosts(
		@AuthMember Long memberId,
		@RequestParam(required = false) Post.Status status,
		@RequestParam(defaultValue = "0") int page,
		@RequestParam(defaultValue = "20") int size
	) {
		return ResponseEntity.ok(postService.listMyPosts(memberId, status, page, size));
	}
}
