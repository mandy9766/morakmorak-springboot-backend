package com.ssafy.nanum.global.lock;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.concurrent.TimeUnit;

/**
 * 메서드 실행 전 Redis 분산 락을 획득한다. DB 트랜잭션 시작 전에 경쟁 요청을 걸러
 * DB 커넥션/로우 락 점유가 전체 서비스로 전파되는 것을 막는다.
 *
 * <p>정합성 보증은 여전히 DB의 {@code SELECT ... FOR UPDATE}가 담당한다. 이 락은 부하 차단용(best-effort).
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface DistributedLock {

	/** SpEL. 메서드 파라미터 바인딩 가능. 예: {@code "'auction:' + #auctionId"} */
	String key();

	/** 락 획득 대기 시간. 이 시간 안에 못 잡으면 fail-fast 한다. */
	long waitTime() default 150L;

	/** 락 보유 시간(자동 해제 한도). 작업 최대 소요시간보다 넉넉히 잡는다. */
	long leaseTime() default 5000L;

	TimeUnit timeUnit() default TimeUnit.MILLISECONDS;
}
