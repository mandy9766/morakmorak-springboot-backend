package com.ssafy.nanum.temperature.repository;

import com.ssafy.nanum.temperature.domain.TemperatureHistory;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface TemperatureHistoryMapper {

	void insert(TemperatureHistory history);

	List<TemperatureHistory> listByMember(@Param("memberId") Long memberId);
}
