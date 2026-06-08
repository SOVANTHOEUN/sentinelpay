package com.sentinelpay.scoring.velocity;

import com.sentinelpay.common.event.TransactionEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
class VelocityEngineTest {

    @Container
    @SuppressWarnings("resource")
    static GenericContainer<?> redis =
            new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
                    .withExposedPorts(6379);

    private VelocityEngine engine;

    @BeforeEach
    void setUp() {
        RedisStandaloneConfiguration config = new RedisStandaloneConfiguration(
                redis.getHost(), redis.getMappedPort(6379));
        LettuceConnectionFactory factory = new LettuceConnectionFactory(config);
        factory.afterPropertiesSet();
        StringRedisTemplate template = new StringRedisTemplate(factory);
        template.afterPropertiesSet();
        engine = new VelocityEngine(template);
    }

    @Test
    void noRulesFire_forNormalTransaction() {
        TransactionEvent txn = normalTxn(UUID.randomUUID());
        VelocityResult result = engine.evaluate(txn);
        assertThat(result.firedRules()).isEmpty();
        assertThat(result.score()).isEqualTo(0.0);
    }

    @Test
    void burstFrequency_firesAfterThreeTxnsIn90s() {
        UUID accountId = UUID.randomUUID();
        Instant base = Instant.now();

        // First 3 txns — should not trigger burst
        for (int i = 0; i < 3; i++) {
            engine.evaluate(txnAt(accountId, base.plusSeconds(i * 10)));
        }

        // 4th txn within 90 s — burst rule fires
        VelocityResult result = engine.evaluate(txnAt(accountId, base.plusSeconds(50)));
        assertThat(result.firedRules())
                .extracting(FiredRule::name)
                .contains("BURST_FREQUENCY");
    }

    @Test
    void offHours_firesAt3am() {
        // 2026-01-01 03:00 Phnom Penh = 20:00 UTC previous day
        Instant threeAm = Instant.parse("2026-01-01T20:00:00Z");
        TransactionEvent txn = new TransactionEvent(
                UUID.randomUUID(), UUID.randomUUID(),
                BigDecimal.valueOf(100), "USD", "M1", "grocery",
                "qr", null, null, null, threeAm);
        VelocityResult result = engine.evaluate(txn);
        assertThat(result.firedRules())
                .extracting(FiredRule::name)
                .contains("OFF_HOURS");
    }

    @Test
    void highRiskCategory_firesForNewCryptoMerchant() {
        UUID accountId = UUID.randomUUID();
        TransactionEvent txn = new TransactionEvent(
                UUID.randomUUID(), accountId,
                BigDecimal.valueOf(50), "USD", "CRYPTO_MX", "crypto",
                "qr", null, null, null, Instant.now());
        VelocityResult result = engine.evaluate(txn);
        assertThat(result.firedRules())
                .extracting(FiredRule::name)
                .contains("HIGH_RISK_CATEGORY");
    }

    @Test
    void highRiskCategory_doesNotFireForKnownMerchant() {
        UUID accountId = UUID.randomUUID();
        // First visit — establish merchant
        engine.evaluate(new TransactionEvent(
                UUID.randomUUID(), accountId,
                BigDecimal.valueOf(50), "USD", "KNOWN_CRYPTO", "crypto",
                "qr", null, null, null, Instant.now()));
        // Second visit — merchant is already known
        VelocityResult result = engine.evaluate(new TransactionEvent(
                UUID.randomUUID(), accountId,
                BigDecimal.valueOf(50), "USD", "KNOWN_CRYPTO", "crypto",
                "qr", null, null, null, Instant.now()));
        assertThat(result.firedRules())
                .extracting(FiredRule::name)
                .doesNotContain("HIGH_RISK_CATEGORY");
    }

    // ── helpers ──────────────────────────────────────────────────────────

    private TransactionEvent normalTxn(UUID accountId) {
        return txnAt(accountId, Instant.now());
    }

    private TransactionEvent txnAt(UUID accountId, Instant at) {
        return new TransactionEvent(
                UUID.randomUUID(), accountId,
                BigDecimal.valueOf(100), "USD", "merchant-1", "grocery",
                "qr", null, null, null, at);
    }
}
