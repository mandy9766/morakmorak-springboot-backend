package com.ssafy.nanum.post.repository;

import com.ssafy.nanum.post.domain.Post;
import com.ssafy.nanum.post.domain.PostFavorite;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface FavoriteMapper {

	int insert(PostFavorite favorite);

	int delete(
		@Param("postId") Long postId,
		@Param("memberId") Long memberId
	);

	boolean exists(
		@Param("postId") Long postId,
		@Param("memberId") Long memberId
	);

	List<Post> listByMember(
		@Param("memberId") Long memberId,
		@Param("condition") PostSearchCondition condition
	);

	long countByMember(
		@Param("memberId") Long memberId,
		@Param("condition") PostSearchCondition condition
	);
}
