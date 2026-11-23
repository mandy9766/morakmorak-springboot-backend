package com.ssafy.nanum.donation.domain;

import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import java.time.LocalDateTime;

/**
 * 나눔 신청자 후보. {@link DonationBoard} 애그리거트의 내부 엔티티 —
 * 상태 전이(select/reject/cancel)는 루트를 통해서만 호출된다(패키지 가시성).
 */
public class DonationCandidate {

	private Long candidateId;
	private Long postId;
	private Long memberId;
	private String message;
	private Status status;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;
	private LocalDateTime selectedAt;
	private LocalDateTime canceledAt;

	public DonationCandidate() {
	}

	static DonationCandidate apply(Long postId, Long memberId, String message) {
		DonationCandidate candidate = new DonationCandidate();
		candidate.postId = postId;
		candidate.memberId = memberId;
		candidate.message = message;
		candidate.status = Status.WAITING;
		return candidate;
	}

	boolean isWaiting() {
		return status == Status.WAITING;
	}

	boolean isSelected() {
		return status == Status.SELECTED;
	}

	boolean belongsTo(Long memberId) {
		return this.memberId != null && this.memberId.equals(memberId);
	}

	void select() {
		if (status != Status.WAITING) {
			throw new BusinessException(ErrorCode.DONATION_CANDIDATE_NOT_WAITING);
		}
		status = Status.SELECTED;
		selectedAt = LocalDateTime.now();
	}

	void reject() {
		if (status != Status.WAITING) {
			return;
		}
		status = Status.REJECTED;
	}

	void cancel() {
		if (status != Status.WAITING) {
			throw new BusinessException(ErrorCode.DONATION_CANDIDATE_NOT_WAITING);
		}
		status = Status.CANCELED;
		canceledAt = LocalDateTime.now();
	}

	void cancelSelected() {
		if (status != Status.SELECTED) {
			return;
		}
		status = Status.CANCELED;
		canceledAt = LocalDateTime.now();
	}

	void reopenRejected() {
		if (status != Status.REJECTED) {
			return;
		}
		status = Status.WAITING;
		selectedAt = null;
		canceledAt = null;
	}

	public Long getCandidateId() {
		return candidateId;
	}

	public void setCandidateId(Long candidateId) {
		this.candidateId = candidateId;
	}

	public Long getPostId() {
		return postId;
	}

	public void setPostId(Long postId) {
		this.postId = postId;
	}

	public Long getMemberId() {
		return memberId;
	}

	public void setMemberId(Long memberId) {
		this.memberId = memberId;
	}

	public String getMessage() {
		return message;
	}

	public void setMessage(String message) {
		this.message = message;
	}

	public Status getStatus() {
		return status;
	}

	public void setStatus(Status status) {
		this.status = status;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(LocalDateTime updatedAt) {
		this.updatedAt = updatedAt;
	}

	public LocalDateTime getSelectedAt() {
		return selectedAt;
	}

	public void setSelectedAt(LocalDateTime selectedAt) {
		this.selectedAt = selectedAt;
	}

	public LocalDateTime getCanceledAt() {
		return canceledAt;
	}

	public void setCanceledAt(LocalDateTime canceledAt) {
		this.canceledAt = canceledAt;
	}

	public enum Status {
		WAITING,
		SELECTED,
		REJECTED,
		CANCELED
	}
}
