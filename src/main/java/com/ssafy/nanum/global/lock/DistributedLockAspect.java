package com.ssafy.nanum.global.lock;

import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import java.lang.reflect.Method;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.Ordered;
import org.springframework.core.ParameterNameDiscoverer;
import org.springframework.core.annotation.Order;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;

/**
 * {@link DistributedLock}이 붙은 메서드를 Redis 락으로 감싼다.
 * 트랜잭션 어드바이저보다 바깥에서 돌아야 "락 획득 → DB 트랜잭션 시작" 순서가 보장되므로
 * {@link Ordered#HIGHEST_PRECEDENCE}로 우선순위를 가장 높게 둔다.
 */
@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class DistributedLockAspect {

	private static final ExpressionParser PARSER = new SpelExpressionParser();
	private static final ParameterNameDiscoverer PARAM_DISCOVERER = new DefaultParameterNameDiscoverer();

	private final RedissonClient redissonClient;

	public DistributedLockAspect(RedissonClient redissonClient) {
		this.redissonClient = redissonClient;
	}

	@Around("@annotation(com.ssafy.nanum.global.lock.DistributedLock)")
	public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
		MethodSignature signature = (MethodSignature) joinPoint.getSignature();
		DistributedLock distributedLock = signature.getMethod().getAnnotation(DistributedLock.class);
		String key = evaluateKey(joinPoint, distributedLock.key());
		RLock lock = redissonClient.getLock(key);
		boolean acquired = false;
		try {
			acquired = lock.tryLock(
				distributedLock.waitTime(),
				distributedLock.leaseTime(),
				distributedLock.timeUnit()
			);
			if (!acquired) {
				throw new BusinessException(ErrorCode.AUCTION_BID_BUSY);
			}
			return joinPoint.proceed();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new BusinessException(ErrorCode.AUCTION_BID_BUSY);
		} finally {
			if (acquired && lock.isHeldByCurrentThread()) {
				lock.unlock();
			}
		}
	}

	private String evaluateKey(ProceedingJoinPoint joinPoint, String keyExpression) {
		MethodSignature signature = (MethodSignature) joinPoint.getSignature();
		Method method = signature.getMethod();
		String[] paramNames = PARAM_DISCOVERER.getParameterNames(method);
		Object[] args = joinPoint.getArgs();

		StandardEvaluationContext context = new StandardEvaluationContext();
		if (paramNames != null) {
			for (int i = 0; i < paramNames.length; i++) {
				context.setVariable(paramNames[i], args[i]);
			}
		}
		return PARSER.parseExpression(keyExpression).getValue(context, String.class);
	}
}
