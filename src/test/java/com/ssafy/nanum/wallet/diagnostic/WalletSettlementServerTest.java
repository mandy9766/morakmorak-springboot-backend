package com.ssafy.nanum.wallet.diagnostic;

import static org.assertj.core.api.Assertions.assertThatCode;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** 별도로 실행한 로컬 재현 서버를 HTTP로 호출한다. 실제 정산 트랜잭션은 서버에서 실행된다. */
@EnabledIfEnvironmentVariable(named = "MORAK_WALLET_SERVER_TEST", matches = "true")
class WalletSettlementServerTest {
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final LegacyWalletClient walletService = new LegacyWalletClient();
    private long lowId;
    private long highId;

    @BeforeEach void setUp() throws Exception {
        String[] members = post("/fixtures/reset").split(",");
        lowId = Long.parseLong(members[0]);
        highId = Long.parseLong(members[1]);
    }

    @Test
    void 반대_방향의_동시_정산이_모두_성공한다() {
        prepareHeld(lowId, 1_000L);
        prepareHeld(highId, 1_000L);

        assertThatCode(() -> runSimultaneously(
            // 트랜잭션 ①: lowId → highId 정산
            () -> walletService.settleTrade(lowId, highId, 1_000L, null),

            // 트랜잭션 ②: highId → lowId 정산
            () -> walletService.settleTrade(highId, lowId, 1_000L, null)
        )).doesNotThrowAnyException();
    }

    // 이 클래스는 HTTP 클라이언트다. 같은 이름의 서버 메서드가 트랜잭션을 실행한다.
    private class LegacyWalletClient {
        void settleTrade(long buyer, long seller, long amount, Long tradeId) {
            send("/wallet/settle?buyer=" + buyer + "&seller=" + seller + "&amount=" + amount);
        }
    }

    private void prepareHeld(long member, long amount) {
        send("/wallet/hold?member=" + member + "&amount=" + amount);
    }

    private String send(String path) {
        try { return post(path); }
        catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(error);
        } catch (java.io.IOException error) { throw new IllegalStateException(error); }
    }

    private String post(String path) throws java.io.IOException, InterruptedException {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:18082" + path))
            .timeout(Duration.ofSeconds(20)).POST(HttpRequest.BodyPublishers.noBody()).build();
        var response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IllegalStateException("HTTP " + response.statusCode() + ": " + response.body());
        return response.body();
    }

    private void runSimultaneously(Runnable firstTask, Runnable secondTask) throws Exception {
        var executor = Executors.newFixedThreadPool(2);
        var start = new CountDownLatch(1);
        try {
            var first = executor.submit(() -> { await(start); firstTask.run(); });
            var second = executor.submit(() -> { await(start); secondTask.run(); });
            start.countDown();
            ExecutionException failure = null;
            for (var future : java.util.List.of(first, second)) {
                try { future.get(25, TimeUnit.SECONDS); }
                catch (ExecutionException error) { if (failure == null) failure = error; }
            }
            if (failure != null) throw failure;
        } finally { start.countDown(); executor.shutdownNow(); }
    }

    private void await(CountDownLatch latch) {
        try { latch.await(); }
        catch (InterruptedException error) { Thread.currentThread().interrupt(); throw new IllegalStateException(error); }
    }
}
