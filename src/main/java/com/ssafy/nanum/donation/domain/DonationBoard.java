package com.ssafy.nanum.donation.domain;

import com.ssafy.nanum.donation.domain.event.CandidateApplied;
import com.ssafy.nanum.donation.domain.event.CandidateSelected;
import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import java.util.ArrayList;
import java.util.List;

/**
 * 나눔 애그리거트 루트. 한 나눔글(postId)의 신청 현황 전체를 표현한다.
 * 전용 테이블 없이 {@code donation_candidate} 행들을 postId 로 묶어 재구성하는 모델 (DDD §7.2).
 *
 * <p>불변식을 루트 메서드에서 강제한다: 회원당 후보 1건(R02), 작성자 후보 불가(R03),
 * SELECTED 최대 1명(R05), WAITING→SELECTED만 전이, SELECTED 확정 시 나머지 WAITING은 REJECTED(F29).
 */
public class DonationBoard {

	private final Long postId;
	private final List<DonationCandidate> candidates;
	private final List<DonationCandidate> addedCandidates = new ArrayList<>();
	private final List<DonationCandidate> modifiedCandidates = new ArrayList<>();
	private final List<Object> events = new ArrayList<>();

	private DonationBoard(Long postId, List<DonationCandidate> candidates) {
		this.postId = postId;
		this.candidates = new ArrayList<>(candidates);
	}

	/** 재구성 팩토리 — 영속화된 후보 전체로 보드를 복원한다(상태 무관, 불변식 판단에 모두 필요). */
	public static DonationBoard of(Long postId, List<DonationCandidate> candidates) {
		return new DonationBoard(postId, candidates);
	}

	/** R02(회원당 1건)·R03(작성자 불가) 강제. ownerId 는 서비스가 게시글에서 조회해 주입. */
	public DonationCandidate apply(Long memberId, Long ownerId, String message) {
		if (memberId.equals(ownerId)) {
			throw new BusinessException(ErrorCode.DONATION_SELF_APPLY_FORBIDDEN);
		}
		boolean alreadyApplied = candidates.stream().anyMatch(candidate -> candidate.belongsTo(memberId));
		if (alreadyApplied) {
			throw new BusinessException(ErrorCode.DONATION_ALREADY_APPLIED);
		}
		DonationCandidate candidate = DonationCandidate.apply(postId, memberId, message);
		candidates.add(candidate);
		addedCandidates.add(candidate);
		events.add(new CandidateApplied(postId, ownerId, memberId));
		return candidate;
	}

	/** R05(SELECTED 1명)·F29(나머지 WAITING→REJECTED) 강제. */
	public DonationCandidate select(Long candidateId) {
		if (candidates.stream().anyMatch(DonationCandidate::isSelected)) {
			throw new BusinessException(ErrorCode.DONATION_ALREADY_SELECTED);
		}
		DonationCandidate selected = candidates.stream()
			.filter(candidate -> candidateId.equals(candidate.getCandidateId()))
			.findFirst()
			.orElseThrow(() -> new BusinessException(ErrorCode.DONATION_CANDIDATE_NOT_FOUND));

		selected.select();
		modifiedCandidates.add(selected);
		for (DonationCandidate candidate : candidates) {
			if (candidate != selected && candidate.isWaiting()) {
				candidate.reject();
				modifiedCandidates.add(candidate);
			}
		}
		events.add(new CandidateSelected(postId, selected.getCandidateId(), selected.getMemberId()));
		return selected;
	}

	/** 신청자 본인이 WAITING 신청을 철회 (WAITING → CANCELED). */
	public void cancelApplication(Long memberId) {
		DonationCandidate candidate = candidates.stream()
			.filter(target -> target.belongsTo(memberId) && target.isWaiting())
			.findFirst()
			.orElseThrow(() -> new BusinessException(ErrorCode.DONATION_CANDIDATE_NOT_FOUND));
		candidate.cancel();
		modifiedCandidates.add(candidate);
	}

	/** 선택된 나눔 거래가 취소되면 선택자는 취소, 기존 대기열은 WAITING 으로 복구한다. */
	public void reopenWaitingAfterSelectedTradeCanceled() {
		for (DonationCandidate candidate : candidates) {
			if (candidate.isSelected()) {
				candidate.cancelSelected();
				modifiedCandidates.add(candidate);
				continue;
			}
			if (candidate.getStatus() == DonationCandidate.Status.REJECTED) {
				candidate.reopenRejected();
				modifiedCandidates.add(candidate);
			}
		}
	}

	public Long getPostId() {
		return postId;
	}

	public List<DonationCandidate> getAddedCandidates() {
		return addedCandidates;
	}

	public List<DonationCandidate> getModifiedCandidates() {
		return modifiedCandidates;
	}

	/** 루트에 모인 도메인 이벤트를 꺼내고 비운다 — 서비스가 save() 후 발행한다(DDD §8 발행 규약). */
	public List<Object> pullEvents() {
		List<Object> pulled = new ArrayList<>(events);
		events.clear();
		return pulled;
	}
}
