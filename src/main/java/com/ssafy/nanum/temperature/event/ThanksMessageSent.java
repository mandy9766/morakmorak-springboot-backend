package com.ssafy.nanum.temperature.event;

public record ThanksMessageSent(Long tradeId, Long senderId, Long receiverId, String preview) {
}
