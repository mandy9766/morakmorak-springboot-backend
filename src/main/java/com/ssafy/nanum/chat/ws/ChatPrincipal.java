package com.ssafy.nanum.chat.ws;

import java.security.Principal;

public record ChatPrincipal(Long memberId) implements Principal {

	@Override
	public String getName() {
		return String.valueOf(memberId);
	}
}
