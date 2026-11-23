package com.ssafy.nanum.post.repository;

import com.ssafy.nanum.post.domain.PostImage;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface PostImageMapper {

	int insertAll(List<PostImage> images);

	List<PostImage> findByPostId(Long postId);

	int deleteByPostId(Long postId);

	int deleteExceptIds(
		@Param("postId") Long postId,
		@Param("imageIds") List<Long> imageIds
	);

	int updateSortOrder(
		@Param("imageId") Long imageId,
		@Param("sortOrder") int sortOrder
	);
}
