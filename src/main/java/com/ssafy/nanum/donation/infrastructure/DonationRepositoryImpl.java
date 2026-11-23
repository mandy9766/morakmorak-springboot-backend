package com.ssafy.nanum.donation.infrastructure;

import com.ssafy.nanum.donation.domain.DonationBoard;
import com.ssafy.nanum.donation.domain.DonationCandidate;
import com.ssafy.nanum.donation.domain.DonationRepository;
import org.springframework.stereotype.Repository;

@Repository
public class DonationRepositoryImpl implements DonationRepository {

	private final DonationCandidateMapper candidateMapper;

	public DonationRepositoryImpl(DonationCandidateMapper candidateMapper) {
		this.candidateMapper = candidateMapper;
	}

	@Override
	public DonationBoard findByPostId(Long postId) {
		return DonationBoard.of(postId, candidateMapper.listByPost(postId));
	}

	@Override
	public java.util.List<DonationCandidate> listWaitingByPost(Long postId) {
		return candidateMapper.listWaitingByPost(postId);
	}

	@Override
	public DonationBoard findByPostIdForUpdate(Long postId) {
		return DonationBoard.of(postId, candidateMapper.listByPostForUpdate(postId));
	}

	@Override
	public void save(DonationBoard board) {
		for (DonationCandidate candidate : board.getAddedCandidates()) {
			candidateMapper.insert(candidate);
		}
		for (DonationCandidate candidate : board.getModifiedCandidates()) {
			candidateMapper.updateStatus(candidate);
		}
	}
}
