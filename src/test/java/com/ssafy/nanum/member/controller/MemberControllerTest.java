package com.ssafy.nanum.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.nanum.global.storage.FileStorage;
import com.ssafy.nanum.global.storage.StoredFile;
import com.ssafy.nanum.member.domain.Member;
import com.ssafy.nanum.member.dto.MyPageResponse;
import com.ssafy.nanum.member.dto.TradeSummaryResponse;
import com.ssafy.nanum.member.dto.UpdateProfileResponse;
import com.ssafy.nanum.member.service.MemberService;
import com.ssafy.nanum.trade.application.TradeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;

class MemberControllerTest {

	private MemberService memberService;
	private TradeService tradeService;
	private FileStorage fileStorage;
	private MemberController memberController;

	@BeforeEach
	void setUp() {
		memberService = Mockito.mock(MemberService.class);
		tradeService = Mockito.mock(TradeService.class);
		fileStorage = Mockito.mock(FileStorage.class);
		memberController = new MemberController(memberService, tradeService, fileStorage);
	}

	@Test
	void getMeReturnsCurrentMember() {
		Member member = member("user", "url");
		when(memberService.getActiveById(1L)).thenReturn(member);
		when(tradeService.getMyTradeSummary(1L)).thenReturn(new TradeSummaryResponse(6, 2, 3, 1));

		ResponseEntity<MyPageResponse> response = memberController.getMe(1L);

		assertThat(response.getBody().email()).isEqualTo("user@example.com");
		assertThat(response.getBody().tradeSummary().totalCount()).isEqualTo(6);
		assertThat(response.getBody().tradeSummary().inProgressCount()).isEqualTo(2);
		assertThat(response.getBody().tradeSummary().completedCount()).isEqualTo(3);
		assertThat(response.getBody().tradeSummary().canceledCount()).isEqualTo(1);
	}

	@Test
	void updateMeStoresProfileImageAndUpdatesMember() {
		MockMultipartFile image = new MockMultipartFile("profileImage", "profile.png", "image/png", "image".getBytes());
		when(fileStorage.store(image, "profiles"))
			.thenReturn(new StoredFile("profile.png", "stored.png", "profiles/stored.png", "http://image", "image/png", 5));
		when(memberService.updateProfile(1L, "new", "http://image")).thenReturn(member("new", "http://image"));

		ResponseEntity<UpdateProfileResponse> response = memberController.updateMe(1L, " new ", image);

		assertThat(response.getBody().nickname()).isEqualTo("new");
		assertThat(response.getBody().profileImageUrl()).isEqualTo("http://image");
		verify(memberService).updateProfile(1L, "new", "http://image");
	}

	@Test
	void withdrawDelegatesToService() {
		memberController.withdraw(1L);

		verify(memberService).withdraw(1L);
	}

	private Member member(String nickname, String profileImageUrl) {
		Member member = Member.createUser("user@example.com", "encoded", nickname);
		member.setMemberId(1L);
		member.setProfileImageUrl(profileImageUrl);
		return member;
	}
}
