package com.ssafy.nanum.payment.pg;

import com.ssafy.nanum.global.config.properties.PgProperties;
import com.ssafy.nanum.payment.application.command.PaymentApproveCommand;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
@ConditionalOnProperty(name = "app.pg.provider", havingValue = "toss")
public class TossPgClient implements PgClient {

	private static final Logger log = LoggerFactory.getLogger(TossPgClient.class);

	private final PgProperties properties;
	private final RestClient restClient;

	public TossPgClient(PgProperties properties) {
		this.properties = properties;
		this.properties.validateTossKeys();
		this.restClient = RestClient.builder().baseUrl(properties.resolvedBaseUrl()).build();
	}

	@Override
	public PgApprove approve(PaymentApproveCommand command) {
		try {
			RestClient.RequestBodySpec request = restClient.post()
				.uri("/v1/payments/confirm")
				.header("Authorization", basicAuth(properties.secretKey()));
			if (StringUtils.hasText(command.idempotencyKey())) {
				request.header("Idempotency-Key", command.idempotencyKey());
			}
			TossPaymentResponse response = request.body(new TossConfirmRequest(command.paymentKey(), command.orderId(), command.amount()))
				.retrieve()
				.body(TossPaymentResponse.class);
			if (response == null) {
				return failed(command);
			}
			return new PgApprove(
				true,
				"TOSS",
				response.paymentKey(),
				response.orderId(),
				response.totalAmount()
			);
		} catch (RestClientResponseException exception) {
			log.warn("Toss payment approve failed. orderId={}", command.orderId(), exception);
			if (exception.getStatusCode().is5xxServerError()) {
				return PgApprove.unknown("TOSS", command.paymentKey(), command.orderId(), command.amount());
			}
			return failed(command);
		} catch (RestClientException exception) {
			log.warn("Toss payment approve result unknown. orderId={}", command.orderId(), exception);
			return PgApprove.unknown("TOSS", command.paymentKey(), command.orderId(), command.amount());
		}
	}

	@Override
	public PgRefund refund(PaymentRefundCommand command) {
		try {
			TossCancelResponse response = restClient.post()
				.uri("/v1/payments/{paymentKey}/cancel", command.paymentKey())
				.header("Authorization", basicAuth(properties.secretKey()))
				.body(new TossCancelRequest(command.reason()))
				.retrieve()
				.body(TossCancelResponse.class);
			return new PgRefund(response != null, response == null ? null : response.paymentKey());
		} catch (RestClientResponseException exception) {
			log.warn("Toss payment refund failed. paymentKey={}", command.paymentKey(), exception);
			return new PgRefund(false, null);
		}
	}

	@Override
	public Optional<PgPayment> findByOrderId(String orderId) {
		try {
			TossPaymentResponse response = restClient.get()
				.uri("/v1/payments/orders/{orderId}", orderId)
				.header("Authorization", basicAuth(properties.secretKey()))
				.retrieve()
				.body(TossPaymentResponse.class);
			if (response == null) {
				return Optional.empty();
			}
			return Optional.of(new PgPayment(
				"TOSS",
				response.paymentKey(),
				response.orderId(),
				response.totalAmount(),
				response.status()
			));
		} catch (RestClientResponseException exception) {
			if (exception.getStatusCode().value() == 404) {
				log.debug("Toss payment not found. orderId={}", orderId);
				return Optional.empty();
			}
			log.warn("Toss payment lookup failed. orderId={}", orderId, exception);
			return Optional.empty();
		}
	}

	private PgApprove failed(PaymentApproveCommand command) {
		return new PgApprove(false, "TOSS", command.paymentKey(), command.orderId(), command.amount());
	}

	private String basicAuth(String secretKey) {
		String token = (secretKey == null ? "" : secretKey) + ":";
		return "Basic " + Base64.getEncoder().encodeToString(token.getBytes(StandardCharsets.UTF_8));
	}

	private record TossConfirmRequest(String paymentKey, String orderId, Long amount) {
	}

	private record TossPaymentResponse(String paymentKey, String orderId, Long totalAmount, String status) {
	}

	private record TossCancelRequest(String cancelReason) {
	}

	private record TossCancelResponse(String paymentKey) {
	}
}
