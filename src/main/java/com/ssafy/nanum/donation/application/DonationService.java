package com.ssafy.nanum.donation.application;

import com.ssafy.nanum.donation.domain.DonationBoard;
import com.ssafy.nanum.donation.domain.DonationCandidate;
import com.ssafy.nanum.donation.domain.DonationRepository;
import com.ssafy.nanum.donation.dto.MyDonationResponse;
import com.ssafy.nanum.donation.dto.ShareApplicantResponse;
import com.ssafy.nanum.donation.infrastructure.DonationQueryMapper;
import com.ssafy.nanum.global.response.PageResponse;
import com.ssafy.nanum.chat.service.ChatRoomService;
import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import com.ssafy.nanum.member.domain.Member;
import com.ssafy.nanum.member.service.MemberService;
import com.ssafy.nanum.post.domain.Post;
import com.ssafy.nanum.post.service.PostService;
import com.ssafy.nanum.trade.application.TradeService;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 나눔 애플리케이션 서비스. 트랜잭션 경계를 잡고 애그리거트를 로드/호출한 뒤,
 * save() 후 루트에 모인 도메인 이벤트를 발행한다 (DDD §8). 비즈니스 규칙 검증은 애그리거트가 강제한다.
 *
 * <p>컨텍스트 간 통신은 상대 애플리케이션 서비스({@link PostService})를 동기 호출하며,
 * 다른 컨텍스트의 Mapper/테이블을 직접 접근하지 않는다 (CLAUDE.md §10).
 */
@Service
@Transactional(readOnly = true)
public class DonationService {

	private final DonationRepository donationRepository;
	private final DonationQueryMapper donationQueryMapper;
	private final PostService postService;
	private final MemberService memberService;
	private final TradeService tradeService;
	private final ChatRoomService chatRoomService;
	private final ApplicationEventPublisher eventPublisher;

	public DonationService(
		DonationRepository donationRepository,
		DonationQueryMapper donationQueryMapper,
		PostService postService,
		MemberService memberService,
		TradeService tradeService,
		ChatRoomService chatRoomService,
		ApplicationEventPublisher eventPublisher
	) {
		this.donationRepository = donationRepository;
		this.donationQueryMapper = donationQueryMapper;
		this.postService = postService;
		this.memberService = memberService;
		this.tradeService = tradeService;
		this.chatRoomService = chatRoomService;
		this.eventPublisher = eventPublisher;
	}

	/** 나눔 신청 (F24~F27). ownerId 는 게시글에서 조회해 애그리거트에 주입한다. */
	@Transactional
	public Long apply(Long postId, Long memberId, String message) {
		Post post = postService.getById(postId);
		validateDonationOpen(post);
		String normalizedMessage = normalizeMessage(message);

		DonationBoard board = donationRepository.findByPostId(postId);
		DonationCandidate candidate = board.apply(memberId, post.getMemberId(), normalizedMessage);
		try {
			donationRepository.save(board);
		} catch (DuplicateKeyException e) {
			// uk_donation_candidate 동시 신청 경합 — 보드 로드 시점 이후 INSERT 된 경우 (R02)
			throw new BusinessException(ErrorCode.DONATION_ALREADY_APPLIED);
		}
		publishEvents(board);
		return candidate.getCandidateId();
	}

	/** 신청자 대기열 조회 (F28). 작성자만 호출 가능. 신청자 프로필은 1회 IN 조회로 보강(N+1 방지). */
	public List<ShareApplicantResponse> getWaitingApplicants(Long postId, Long callerId) {
		Post post = postService.getById(postId);
		if (!post.isOwner(callerId)) {
			throw new BusinessException(ErrorCode.FORBIDDEN);
		}
		List<DonationCandidate> waiting = donationRepository.listWaitingByPost(postId);
		if (waiting.isEmpty()) {
			return List.of();
		}
		List<Long> memberIds = waiting.stream().map(DonationCandidate::getMemberId).toList();
		Map<Long, Member> membersById = memberService.listByIds(memberIds).stream()
			.collect(Collectors.toMap(Member::getMemberId, Function.identity()));
		Map<Long, Long> givenCountsByMemberId = tradeService.countGivenDonationsByMemberIds(memberIds);
		return waiting.stream()
			.map(candidate -> {
				Member applicant = membersById.get(candidate.getMemberId());
				return new ShareApplicantResponse(
					candidate.getCandidateId(),
					candidate.getMemberId(),
					applicant == null ? null : applicant.getNickname(),
					applicant == null ? null : applicant.getProfileImageUrl(),
					applicant == null ? null : applicant.getTemperature(),
					candidate.getMessage(),
					givenCountsByMemberId.getOrDefault(candidate.getMemberId(), 0L),
					candidate.getCreatedAt()
				);
			})
			.toList();
	}

	/** 내가 신청한 나눔 목록 조회 (신청자 본인 기준). postId가 주어지면 해당 게시글만 필터링한다. */
	public PageResponse<MyDonationResponse> getMyApplications(Long memberId, String status, Long postId, int page, int size) {
		int safePage = Math.max(0, page);
		int safeSize = Math.max(1, Math.min(size, 50));
		int offset = safePage * safeSize;
		List<MyDonationResponse> content = donationQueryMapper.listByApplicant(memberId, status, postId, safeSize, offset);
		long totalElements = donationQueryMapper.countByApplicant(memberId, status, postId);
		return PageResponse.of(content, safePage, safeSize, totalElements);
	}

	/** 신청자 본인의 신청 철회 (WAITING → CANCELED). */
	@Transactional
	public void cancelApplication(Long postId, Long memberId) {
		DonationBoard board = donationRepository.findByPostId(postId);
		board.cancelApplication(memberId);
		donationRepository.save(board);
		publishEvents(board);
	}

	/** 신청자 선택 (F29~F31). 작성자만 호출 가능하며, 후보군을 FOR UPDATE 로 잠가 직렬화한다. */
	@Transactional
	public Long select(Long postId, Long candidateId, Long callerId) {
		Post post = postService.getById(postId);
		if (!post.isOwner(callerId)) {
			throw new BusinessException(ErrorCode.FORBIDDEN);
		}
		validateDonationOpen(post);

		DonationBoard board = donationRepository.findByPostIdForUpdate(postId);
		DonationCandidate selected = board.select(candidateId);
		donationRepository.save(board);
		postService.markReserved(postId);
		Long tradeId = tradeService.createDonationTrade(postId, selected.getCandidateId(), post.getMemberId(), selected.getMemberId());
		chatRoomService.createForTrade(tradeId, post.getMemberId(), selected.getMemberId());
		publishEvents(board);
		return tradeId;
	}

	@Transactional
	public void complete(Long postId, Long callerId) {
		tradeService.completeDonation(postId, callerId);
	}

	private void validateDonationOpen(Post post) {
		if (post.getTradeType() != Post.TradeType.DONATION) {
			throw new BusinessException(ErrorCode.DONATION_NOT_DONATION_POST);
		}
		if (post.getStatus() != Post.Status.OPEN) {
			throw new BusinessException(ErrorCode.DONATION_POST_NOT_OPEN);
		}
	}

	private void publishEvents(DonationBoard board) {
		for (Object event : board.pullEvents()) {
			eventPublisher.publishEvent(event);
		}
	}

	private String normalizeMessage(String message) {
		if (message == null || message.isBlank()) {
			return null;
		}
		return message.trim();
	}
}
