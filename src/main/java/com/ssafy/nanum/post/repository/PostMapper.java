package com.ssafy.nanum.post.repository;

import com.ssafy.nanum.post.domain.Post;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Param;

public interface PostMapper {

	List<Post> list(PostSearchCondition condition);

	long count(PostSearchCondition condition);

	List<Post> listByMember(
		@Param("memberId") Long memberId,
		@Param("status") Post.Status status,
		@Param("limit") int limit,
		@Param("offset") int offset
	);

	long countByMember(
		@Param("memberId") Long memberId,
		@Param("status") Post.Status status
	);

	Optional<Post> findById(Long postId);

	int insert(Post post);

	int update(Post post);

	int updateStatus(
		@Param("postId") Long postId,
		@Param("status") Post.Status status
	);

	int incrementView(Long postId);

	int syncFavoriteCount(Long postId);
}
