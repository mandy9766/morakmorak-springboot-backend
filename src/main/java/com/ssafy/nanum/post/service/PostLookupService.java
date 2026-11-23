package com.ssafy.nanum.post.service;

import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import com.ssafy.nanum.post.domain.Post;
import com.ssafy.nanum.post.repository.PostMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PostLookupService {

	private final PostMapper postMapper;

	public PostLookupService(PostMapper postMapper) {
		this.postMapper = postMapper;
	}

	public Post getById(Long postId) {
		return postMapper.findById(postId)
			.orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
	}
}
