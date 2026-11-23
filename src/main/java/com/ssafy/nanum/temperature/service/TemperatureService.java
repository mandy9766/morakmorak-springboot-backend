package com.ssafy.nanum.temperature.service;

import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import com.ssafy.nanum.member.service.MemberService;
import com.ssafy.nanum.temperature.domain.ThanksMessage;
import com.ssafy.nanum.temperature.domain.TemperatureHistory;
import com.ssafy.nanum.temperature.dto.ThanksMessageResponse;
import com.ssafy.nanum.temperature.dto.TemperatureHistoryResponse;
import com.ssafy.nanum.temperature.event.ThanksMessageSent;
import com.ssafy.nanum.temperature.repository.ThanksMessageMapper;
import com.ssafy.nanum.temperature.repository.TemperatureHistoryMapper;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@Transactional(readOnly = true)
public class TemperatureService {

	private static final BigDecimal TRADE_COMPLETION_DELTA = new BigDecimal("0.5");
	private static final String TRADE_COMPLETED_REASON = "TRADE_COMPLETED";

	private final TemperatureHistoryMapper temperatureHistoryMapper;
	private final ThanksMessageMapper thanksMessageMapper;
	private final MemberService memberService;
	private final ApplicationEventPublisher eventPublisher;

	public TemperatureService(
		TemperatureHistoryMapper temperatureHistoryMapper,
		ThanksMessageMapper thanksMessageMapper,
		MemberService memberService,
		ApplicationEventPublisher eventPublisher
	) {
		this.temperatureHistoryMapper = temperatureHistoryMapper;
		this.thanksMessageMapper = thanksMessageMapper;
		this.memberService = memberService;
		this.eventPublisher = eventPublisher;
	}

	@Transactional
	public void increaseForTradeCompletion(Long tradeId, Long providerId, Long receiverId) {
		recordChange(providerId, tradeId, TRADE_COMPLETION_DELTA, TRADE_COMPLETED_REASON);
		recordChange(receiverId, tradeId, TRADE_COMPLETION_DELTA, TRADE_COMPLETED_REASON);
	}

	@Transactional
	public void recordChange(Long memberId, Long tradeId, BigDecimal changeValue, String reason) {
		if (changeValue == null || changeValue.signum() == 0) {
			return;
		}
		memberService.increaseTemperature(memberId, changeValue);
		temperatureHistoryMapper.insert(TemperatureHistory.create(memberId, tradeId, changeValue, reason));
	}

	public List<TemperatureHistoryResponse> listTemperatureHistories(Long memberId) {
		return temperatureHistoryMapper.listByMember(memberId).stream()
			.map(TemperatureHistoryResponse::from)
			.toList();
	}

	public List<ThanksMessageResponse> listReceivedThanksMessages(Long receiverId) {
		return thanksMessageMapper.listByReceiver(receiverId).stream()
			.map(ThanksMessageResponse::from)
			.toList();
	}

	@Transactional
	public void createThanksMessage(Long tradeId, Long senderId, Long receiverId, String content) {
		if (senderId.equals(receiverId)) {
			throw new BusinessException(ErrorCode.THANKS_MESSAGE_INVALID_STATE);
		}
		String normalizedContent = normalizeContent(content);
		if (thanksMessageMapper.existsByTradeIdAndSenderId(tradeId, senderId)) {
			throw new BusinessException(ErrorCode.THANKS_MESSAGE_DUPLICATED);
		}
		try {
			thanksMessageMapper.insert(ThanksMessage.create(tradeId, senderId, receiverId, normalizedContent));
		} catch (DuplicateKeyException e) {
			throw new BusinessException(ErrorCode.THANKS_MESSAGE_DUPLICATED);
		}
		eventPublisher.publishEvent(new ThanksMessageSent(tradeId, senderId, receiverId, preview(normalizedContent)));
	}

	private String normalizeContent(String content) {
		if (!StringUtils.hasText(content)) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED, "감사 메시지를 입력해 주세요.", "content");
		}
		return content.trim();
	}

	private String preview(String content) {
		if (content.length() <= 80) {
			return content;
		}
		return content.substring(0, 80) + "...";
	}
}
