package com.ssafy.nanum.donation.application;

import com.ssafy.nanum.donation.domain.DonationBoard;
import com.ssafy.nanum.donation.domain.DonationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class DonationCancellationService {

	private final DonationRepository donationRepository;

	public DonationCancellationService(DonationRepository donationRepository) {
		this.donationRepository = donationRepository;
	}

	@Transactional
	public void reopenWaitingAfterTradeCanceled(Long postId) {
		DonationBoard board = donationRepository.findByPostIdForUpdate(postId);
		board.reopenWaitingAfterSelectedTradeCanceled();
		donationRepository.save(board);
	}
}
