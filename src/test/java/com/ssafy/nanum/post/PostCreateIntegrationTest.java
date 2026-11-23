package com.ssafy.nanum.post;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import com.ssafy.nanum.global.security.UserPrincipal;
import com.ssafy.nanum.global.security.jwt.JwtProvider;
import com.ssafy.nanum.member.domain.Member;
import com.ssafy.nanum.member.service.MemberService;
import com.ssafy.nanum.post.domain.Post;
import com.ssafy.nanum.post.service.PostService;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PostCreateIntegrationTest {

	private final MockMvc mockMvc;
	private final ObjectMapper objectMapper;
	private final MemberService memberService;
	private final PostService postService;
	private final PasswordEncoder passwordEncoder;
	private final JwtProvider jwtProvider;
	private final JdbcTemplate jdbcTemplate;

	@Autowired
	PostCreateIntegrationTest(
		MockMvc mockMvc,
		ObjectMapper objectMapper,
		MemberService memberService,
		PostService postService,
		PasswordEncoder passwordEncoder,
		JwtProvider jwtProvider,
		JdbcTemplate jdbcTemplate
	) {
		this.mockMvc = mockMvc;
		this.objectMapper = objectMapper;
		this.memberService = memberService;
		this.postService = postService;
		this.passwordEncoder = passwordEncoder;
		this.jwtProvider = jwtProvider;
		this.jdbcTemplate = jdbcTemplate;
	}

	@Test
	void createDonationPostStoresPostImagesAndThumbnail() throws Exception {
		String token = accessToken("donation");

		String response = mockMvc.perform(multipart("/api/posts")
				.file(metadata(Map.of(
					"title", "나눔 글",
					"content", "나눔 내용",
					"tradeType", "DONATION",
					"category", "기타",
					"location", "강남구"
				)))
				.file(image("first.png"))
				.file(image("second.png"))
				.header("Authorization", bearer(token)))
			.andExpect(status().isCreated())
			.andExpect(header().string("Location", org.hamcrest.Matchers.startsWith("/api/posts/")))
			.andExpect(jsonPath("$.tradeType").value("DONATION"))
			.andExpect(jsonPath("$.status").value("OPEN"))
			.andReturn()
			.getResponse()
			.getContentAsString(StandardCharsets.UTF_8);

		long postId = objectMapper.readTree(response).get("postId").asLong();
		Integer imageCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM post_image WHERE post_id = ?",
			Integer.class,
			postId
		);
		String thumbnail = jdbcTemplate.queryForObject(
			"SELECT thumbnail_image_url FROM post WHERE post_id = ?",
			String.class,
			postId
		);

		assertThat(imageCount).isEqualTo(2);
		assertThat(thumbnail).contains("/posts/");
	}

	@Test
	void createAuctionPostStoresAuctionInSameRequest() throws Exception {
		String token = accessToken("auction");
		LocalDateTime endAt = LocalDateTime.now().plusDays(1);

		String response = mockMvc.perform(multipart("/api/posts")
				.file(metadata(Map.of(
					"title", "경매 글",
					"content", "경매 내용",
					"tradeType", "AUCTION",
					"category", "기타",
					"location", "서초구",
					"startPrice", 1000,
					"buyNowPrice", 5000,
					"endAt", endAt.toString()
				)))
				.file(image("auction.png"))
				.header("Authorization", bearer(token)))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.tradeType").value("AUCTION"))
			.andReturn()
			.getResponse()
			.getContentAsString(StandardCharsets.UTF_8);

		long postId = objectMapper.readTree(response).get("postId").asLong();
		Map<String, Object> auction = jdbcTemplate.queryForMap(
			"SELECT start_price, current_price, buy_now_price, status FROM auction WHERE post_id = ?",
			postId
		);

		assertThat(auction.get("start_price")).isEqualTo(1000L);
		assertThat(auction.get("current_price")).isEqualTo(1000L);
		assertThat(auction.get("buy_now_price")).isEqualTo(5000L);
		assertThat(auction.get("status")).isEqualTo("OPEN");
	}

	@Test
	void createAuctionPostRejectsInvalidAuctionMetadataBeforeDbInsert() throws Exception {
		String token = accessToken("invalid-auction");
		Integer before = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM post", Integer.class);

		mockMvc.perform(multipart("/api/posts")
				.file(metadata(Map.of(
					"title", "경매 글",
					"content", "경매 내용",
					"tradeType", "AUCTION",
					"category", "기타"
				)))
				.file(image("auction.png"))
				.header("Authorization", bearer(token)))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.field").value("startPrice"));

		Integer after = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM post", Integer.class);
		assertThat(after).isEqualTo(before);
	}

	@Test
	void listPostsReturnsAuctionFieldsWithAnonymousAccess() throws Exception {
		String token = accessToken("list-auction");
		LocalDateTime endAt = LocalDateTime.now().plusDays(1);

		mockMvc.perform(multipart("/api/posts")
				.file(metadata(Map.of(
					"title", "목록 경매",
					"content", "경매 내용",
					"tradeType", "AUCTION",
					"category", "기타",
					"location", "서초구",
					"startPrice", 3000,
					"buyNowPrice", 7000,
					"endAt", endAt.toString()
				)))
				.file(image("auction-list.png"))
				.header("Authorization", bearer(token)))
			.andExpect(status().isCreated());

		mockMvc.perform(get("/api/posts")
				.param("tradeType", "AUCTION")
				.param("sort", "END_TIME")
				.param("page", "0")
				.param("size", "10"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[0].tradeType").value("AUCTION"))
			.andExpect(jsonPath("$.content[0].thumbnailUrl").exists())
			.andExpect(jsonPath("$.content[0].currentPrice").value(3000))
			.andExpect(jsonPath("$.content[0].buyNowPrice").value(7000))
			.andExpect(jsonPath("$.content[0].auctionEndAt").exists())
			.andExpect(jsonPath("$.number").value(0))
			.andExpect(jsonPath("$.last").exists());
	}

	@Test
	void getPostDetailReturnsAuthorImagesAndIncrementsViewCount() throws Exception {
		String token = accessToken("detail");
		String response = mockMvc.perform(multipart("/api/posts")
				.file(metadata(Map.of(
					"title", "상세 나눔",
					"content", "상세 내용",
					"tradeType", "DONATION",
					"category", "기타",
					"location", "강남구"
				)))
				.file(image("detail.png"))
				.header("Authorization", bearer(token)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString(StandardCharsets.UTF_8);
		long postId = objectMapper.readTree(response).get("postId").asLong();

		mockMvc.perform(get("/api/posts/{postId}", postId))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.postId").value(postId))
			.andExpect(jsonPath("$.author.memberId").exists())
			.andExpect(jsonPath("$.images[0].imageUrl").exists())
			.andExpect(jsonPath("$.auction").doesNotExist())
			.andExpect(jsonPath("$.viewCount").value(1));

		Integer viewCount = jdbcTemplate.queryForObject(
			"SELECT view_count FROM post WHERE post_id = ?",
			Integer.class,
			postId
		);
		assertThat(viewCount).isEqualTo(1);
	}

	@Test
	void updatePostAllowsOwnerOnlyWhenOpenAndAppliesImageDiff() throws Exception {
		String token = accessToken("update");
		String response = mockMvc.perform(multipart("/api/posts")
				.file(metadata(Map.of(
					"title", "수정 전",
					"content", "수정 전 내용",
					"tradeType", "DONATION",
					"category", "기타",
					"location", "강남구"
				)))
				.file(image("keep.png"))
				.file(image("remove.png"))
				.header("Authorization", bearer(token)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString(StandardCharsets.UTF_8);
		long postId = objectMapper.readTree(response).get("postId").asLong();
		Long keepImageId = jdbcTemplate.queryForObject(
			"SELECT image_id FROM post_image WHERE post_id = ? ORDER BY sort_order ASC LIMIT 1",
			Long.class,
			postId
		);

		mockMvc.perform(multipart("/api/posts/{postId}", postId)
				.file(updateMetadata(Map.of(
					"title", "수정 후",
					"content", "수정 후 내용",
					"category", "디지털",
					"location", "서초구",
					"keepImageIds", List.of(keepImageId)
				)))
				.file(image("added.png"))
				.header("Authorization", bearer(token))
				.with(request -> {
					request.setMethod("PUT");
					return request;
				}))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.title").value("수정 후"))
			.andExpect(jsonPath("$.images.length()").value(2))
			.andExpect(jsonPath("$.images[0].imageId").value(keepImageId));

		Integer imageCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM post_image WHERE post_id = ?",
			Integer.class,
			postId
		);
		String title = jdbcTemplate.queryForObject(
			"SELECT title FROM post WHERE post_id = ?",
			String.class,
			postId
		);

		assertThat(imageCount).isEqualTo(2);
		assertThat(title).isEqualTo("수정 후");
	}

	@Test
	void updatePostRejectsNonOwnerAndNonOpenPost() throws Exception {
		String ownerToken = accessToken("owner");
		String otherToken = accessToken("other");
		String response = mockMvc.perform(multipart("/api/posts")
				.file(metadata(Map.of(
					"title", "권한 글",
					"content", "권한 내용",
					"tradeType", "DONATION",
					"category", "기타"
				)))
				.file(image("owner.png"))
				.header("Authorization", bearer(ownerToken)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString(StandardCharsets.UTF_8);
		long postId = objectMapper.readTree(response).get("postId").asLong();

		mockMvc.perform(multipart("/api/posts/{postId}", postId)
				.file(updateMetadata(Map.of(
					"title", "다른 사람 수정",
					"content", "내용",
					"category", "기타",
					"keepImageIds", List.of()
				)))
				.header("Authorization", bearer(otherToken))
				.with(request -> {
					request.setMethod("PUT");
					return request;
				}))
			.andExpect(status().isForbidden());

		jdbcTemplate.update("UPDATE post SET status = 'RESERVED' WHERE post_id = ?", postId);

		mockMvc.perform(multipart("/api/posts/{postId}", postId)
				.file(updateMetadata(Map.of(
					"title", "상태 수정",
					"content", "내용",
					"category", "기타",
					"keepImageIds", List.of()
				)))
				.file(image("new.png"))
				.header("Authorization", bearer(ownerToken))
				.with(request -> {
					request.setMethod("PUT");
					return request;
				}))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("POST_NOT_EDITABLE"));
	}

	@Test
	void deletePostMarksDeletedForOwner() throws Exception {
		String token = accessToken("delete");
		String response = mockMvc.perform(multipart("/api/posts")
				.file(metadata(Map.of(
					"title", "삭제 글",
					"content", "삭제 내용",
					"tradeType", "DONATION",
					"category", "기타"
				)))
				.file(image("delete.png"))
				.header("Authorization", bearer(token)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString(StandardCharsets.UTF_8);
		long postId = objectMapper.readTree(response).get("postId").asLong();

		mockMvc.perform(delete("/api/posts/{postId}", postId)
				.header("Authorization", bearer(token)))
			.andExpect(status().isNoContent());

		String status = jdbcTemplate.queryForObject(
			"SELECT status FROM post WHERE post_id = ?",
			String.class,
			postId
		);
		assertThat(status).isEqualTo("DELETED");
	}

	@Test
	void deleteCompletedPostMarksDeletedForOwner() throws Exception {
		String token = accessToken("delete-completed");
		long postId = createDonationPost(token, "완료 삭제 글");
		jdbcTemplate.update("UPDATE post SET status = 'COMPLETED' WHERE post_id = ?", postId);

		mockMvc.perform(delete("/api/posts/{postId}", postId)
				.header("Authorization", bearer(token)))
			.andExpect(status().isNoContent());

		String status = jdbcTemplate.queryForObject(
			"SELECT status FROM post WHERE post_id = ?",
			String.class,
			postId
		);
		assertThat(status).isEqualTo("DELETED");
	}

	@Test
	void changeStatusRejectsInvalidTransition() throws Exception {
		String token = accessToken("invalid-transition");
		String response = mockMvc.perform(multipart("/api/posts")
				.file(metadata(Map.of(
					"title", "상태 전이 글",
					"content", "상태 전이 내용",
					"tradeType", "DONATION",
					"category", "기타"
				)))
				.file(image("transition.png"))
				.header("Authorization", bearer(token)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString(StandardCharsets.UTF_8);
		long postId = objectMapper.readTree(response).get("postId").asLong();

		assertThatThrownBy(() -> postService.changeStatus(postId, Post.Status.COMPLETED))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode")
			.isEqualTo(ErrorCode.POST_NOT_EDITABLE);
	}

	@Test
	void addFavoriteIncrementsCountAndRejectsDuplicate() throws Exception {
		String ownerToken = accessToken("favorite-owner");
		String memberToken = accessToken("favorite-member");
		long postId = createDonationPost(ownerToken, "찜 글");

		mockMvc.perform(post("/api/posts/{postId}/favorites", postId)
				.header("Authorization", bearer(memberToken)))
			.andExpect(status().isNoContent());

		Integer favoriteRows = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM post_favorite WHERE post_id = ?",
			Integer.class,
			postId
		);
		Integer favoriteCount = jdbcTemplate.queryForObject(
			"SELECT favorite_count FROM post WHERE post_id = ?",
			Integer.class,
			postId
		);

		assertThat(favoriteRows).isEqualTo(1);
		assertThat(favoriteCount).isEqualTo(1);

		mockMvc.perform(post("/api/posts/{postId}/favorites", postId)
				.header("Authorization", bearer(memberToken)))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("FAVORITE_DUPLICATED"));
	}

	@Test
	void deleteFavoriteDecrementsCount() throws Exception {
		String ownerToken = accessToken("favorite-delete-owner");
		String memberToken = accessToken("favorite-delete-member");
		long postId = createDonationPost(ownerToken, "찜 삭제 글");

		mockMvc.perform(post("/api/posts/{postId}/favorites", postId)
				.header("Authorization", bearer(memberToken)))
			.andExpect(status().isNoContent());
		mockMvc.perform(delete("/api/posts/{postId}/favorites", postId)
				.header("Authorization", bearer(memberToken)))
			.andExpect(status().isNoContent());

		Integer favoriteRows = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM post_favorite WHERE post_id = ?",
			Integer.class,
			postId
		);
		Integer favoriteCount = jdbcTemplate.queryForObject(
			"SELECT favorite_count FROM post WHERE post_id = ?",
			Integer.class,
			postId
		);

		assertThat(favoriteRows).isZero();
		assertThat(favoriteCount).isZero();
	}

	@Test
	void listMyFavoritesReturnsPagedPosts() throws Exception {
		String ownerToken = accessToken("favorite-list-owner");
		String memberToken = accessToken("favorite-list-member");
		long postId = createDonationPost(ownerToken, "내 찜 글");

		mockMvc.perform(post("/api/posts/{postId}/favorites", postId)
				.header("Authorization", bearer(memberToken)))
			.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/members/me/favorites")
				.param("page", "0")
				.param("size", "10")
				.header("Authorization", bearer(memberToken)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[0].postId").value(postId))
			.andExpect(jsonPath("$.content[0].title").value("내 찜 글"))
			.andExpect(jsonPath("$.totalElements").value(1))
			.andExpect(jsonPath("$.number").value(0));
	}

	@Test
	void listMyFavoritesKeepsNonOpenPostsButExcludesDeleted() throws Exception {
		String ownerToken = accessToken("favorite-status-owner");
		String memberToken = accessToken("favorite-status-member");
		long postId = createDonationPost(ownerToken, "상태 찜 글");

		mockMvc.perform(post("/api/posts/{postId}/favorites", postId)
				.header("Authorization", bearer(memberToken)))
			.andExpect(status().isNoContent());

		jdbcTemplate.update("UPDATE post SET status = 'RESERVED' WHERE post_id = ?", postId);
		mockMvc.perform(get("/api/members/me/favorites")
				.param("page", "0")
				.param("size", "10")
				.header("Authorization", bearer(memberToken)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[0].postId").value(postId))
			.andExpect(jsonPath("$.content[0].status").value("RESERVED"))
			.andExpect(jsonPath("$.totalElements").value(1));

		jdbcTemplate.update("UPDATE post SET status = 'DELETED' WHERE post_id = ?", postId);
		mockMvc.perform(get("/api/members/me/favorites")
				.param("page", "0")
				.param("size", "10")
				.header("Authorization", bearer(memberToken)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(0));
	}

	private MockMultipartFile metadata(Map<String, Object> value) throws Exception {
		return new MockMultipartFile(
			"metadata",
			"metadata.json",
			MediaType.APPLICATION_JSON_VALUE,
			objectMapper.writeValueAsBytes(value)
		);
	}

	private MockMultipartFile updateMetadata(Map<String, Object> value) throws Exception {
		return new MockMultipartFile(
			"metadata",
			"metadata.json",
			MediaType.APPLICATION_JSON_VALUE,
			objectMapper.writeValueAsBytes(value)
		);
	}

	private MockMultipartFile image(String fileName) {
		return new MockMultipartFile("images", fileName, MediaType.IMAGE_PNG_VALUE, "image".getBytes(StandardCharsets.UTF_8));
	}

	private long createDonationPost(String token, String title) throws Exception {
		String response = mockMvc.perform(multipart("/api/posts")
				.file(metadata(Map.of(
					"title", title,
					"content", "내용",
					"tradeType", "DONATION",
					"category", "기타"
				)))
				.file(image(title + ".png"))
				.header("Authorization", bearer(token)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString(StandardCharsets.UTF_8);
		return objectMapper.readTree(response).get("postId").asLong();
	}

	private String accessToken(String prefix) {
		Member member = memberService.create(
			uniqueEmail(prefix),
			passwordEncoder.encode("password123"),
			uniqueNickname(prefix)
		);
		return jwtProvider.createAccessToken(new UserPrincipal(
			member.getMemberId(),
			member.getEmail(),
			member.getRole().name(),
			member.getStatus().name()
		));
	}

	private String bearer(String token) {
		return "Bearer " + token;
	}

	private String uniqueEmail(String prefix) {
		return prefix + "-" + System.nanoTime() + "@example.com";
	}

	private String uniqueNickname(String prefix) {
		return prefix + "-" + System.nanoTime();
	}
}
