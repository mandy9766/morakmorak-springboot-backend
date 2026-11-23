package com.ssafy.nanum;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.mybatis.spring.annotation.MapperScan;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
@MapperScan({
	"com.ssafy.nanum.member.repository",
	"com.ssafy.nanum.post.repository",
	"com.ssafy.nanum.auction.infrastructure",
	"com.ssafy.nanum.payment.infrastructure",
	"com.ssafy.nanum.donation.infrastructure",
	"com.ssafy.nanum.trade.infrastructure",
	"com.ssafy.nanum.temperature.repository",
	"com.ssafy.nanum.chat.repository",
	"com.ssafy.nanum.notification.repository",
	"com.ssafy.nanum.wallet.repository"
})
public class NanumApplication {

	public static void main(String[] args) {
		SpringApplication.run(NanumApplication.class, args);
	}

}
