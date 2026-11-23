package com.ssafy.nanum.temperature.repository;

import com.ssafy.nanum.temperature.domain.ThanksMessage;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface ThanksMessageMapper {

	void insert(ThanksMessage message);

	boolean existsByTradeIdAndSenderId(
		@Param("tradeId") Long tradeId,
		@Param("senderId") Long senderId
	);

	List<ThanksMessage> listByReceiver(@Param("receiverId") Long receiverId);
}
