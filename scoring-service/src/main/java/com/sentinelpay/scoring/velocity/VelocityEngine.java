package com.sentinelpay.scoring.velocity;

import com.sentinelpay.common.event.TransactionEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Stateful velocity rule engine backed by Redis sorted sets.
 * All rules are evaluated against state BEFORE the current transaction is recorded,
 * then state is updated so the next transaction sees this one.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class VelocityEngine {

    private final StringRedisTemplate redis;

    private static final long BURST_WINDOW_MS       = 90_000L;         // 90 s
    private static final long MERCHANT_WINDOW_MS    = 300_000L;        // 5 min
    private static final long AMOUNT_WINDOW_MS      = 2_592_000_000L;  // 30 days
    private static final long POS_TTL_SEC           = 3_600L;          // 1 h
    private static final long VEL_TTL_SEC           = 600L;            // 10 min
    private static final long SEEN_MERCHANT_TTL_SEC = 7_776_000L;      // 90 days

    private static final ZoneId LOCAL_TZ = ZoneId.of("Asia/Phnom_Penh");

    // ── public API ───────────────────────────────────────────────────────────

    public VelocityResult evaluate(TransactionEvent txn) {
        List<FiredRule> fired = new ArrayList<>();
        long now = txn.createdAt().toEpochMilli();
        String aid = txn.accountId().toString();

        checkBurst(aid, now, fired);
        checkDistinctMerchants(aid, txn.merchantId(), now, fired);
        checkAmountSpike(aid, txn.amount().doubleValue(), now, fired);
        checkOffHours(txn, fired);
        checkImpossibleTravel(aid, txn.latitude(), txn.longitude(), now, fired);
        checkHighRiskCategory(aid, txn.merchantId(), txn.merchantCategory(), fired);

        // Record state AFTER evaluation so this txn is visible to the next one
        recordState(aid, txn, now);

        double score = Math.min(1.0,
                fired.stream().mapToDouble(FiredRule::weight).sum());
        return new VelocityResult(score, List.copyOf(fired));
    }

    // ── rules ─────────────────────────────────────────────────────────────

    /** > 3 transactions from same account in 90 seconds → +0.30 */
    private void checkBurst(String accountId, long now, List<FiredRule> fired) {
        String key = velKey(accountId, "txns");
        trimWindow(key, now, BURST_WINDOW_MS);
        Long count = redis.opsForZSet().count(key, now - BURST_WINDOW_MS, now);
        if (count != null && count >= 3) {
            fired.add(new FiredRule("BURST_FREQUENCY", 0.30,
                    count + " transactions in the last 90 seconds"));
        }
    }

    /** > 3 distinct merchants from same account in 5 minutes → +0.25 */
    private void checkDistinctMerchants(String accountId, String merchantId, long now,
                                         List<FiredRule> fired) {
        String key = velKey(accountId, "merchants");
        trimWindow(key, now, MERCHANT_WINDOW_MS);
        // Each merchant is a unique member; score = last-seen epoch millis
        Long distinctInWindow = redis.opsForZSet().count(key, now - MERCHANT_WINDOW_MS, now);
        if (distinctInWindow != null && distinctInWindow >= 3) {
            Double lastSeen = redis.opsForZSet().score(key, merchantId);
            boolean isNew = lastSeen == null || lastSeen < now - MERCHANT_WINDOW_MS;
            if (isNew) {
                fired.add(new FiredRule("DISTINCT_MERCHANTS", 0.25,
                        (distinctInWindow + 1) + " distinct merchants in the last 5 minutes"));
            }
        }
    }

    /** amount > 5× 30-day average → +0.25 */
    private void checkAmountSpike(String accountId, double amount, long now,
                                   List<FiredRule> fired) {
        String key = velKey(accountId, "amounts");
        trimWindow(key, now, AMOUNT_WINDOW_MS);
        Set<String> entries = redis.opsForZSet()
                .rangeByScore(key, now - AMOUNT_WINDOW_MS, now);
        if (entries == null || entries.isEmpty()) return;

        double avg = entries.stream()
                .map(e -> e.split("\\|")[1])
                .mapToDouble(Double::parseDouble)
                .average()
                .orElse(0);
        if (avg > 0 && amount > 5 * avg) {
            fired.add(new FiredRule("AMOUNT_SPIKE", 0.25,
                    String.format("Amount %.2f is %.1f× the 30-day average of %.2f",
                            amount, amount / avg, avg)));
        }
    }

    /** Transaction between 01:00–05:00 local time → +0.10 */
    private void checkOffHours(TransactionEvent txn, List<FiredRule> fired) {
        int hour = txn.createdAt().atZone(LOCAL_TZ).getHour();
        if (hour >= 1 && hour < 5) {
            fired.add(new FiredRule("OFF_HOURS", 0.10,
                    "Transaction at " + hour + ":xx local time (01:00–05:00 window)"));
        }
    }

    /** Location delta implies > 500 km/h travel speed → +0.30 */
    private void checkImpossibleTravel(String accountId, Double lat, Double lng, long now,
                                        List<FiredRule> fired) {
        if (lat == null || lng == null) return;

        String latKey = velKey(accountId, "lat");
        String lngKey = velKey(accountId, "lng");
        String tsKey  = velKey(accountId, "pos_ts");

        String prevLatStr = redis.opsForValue().get(latKey);
        String prevLngStr = redis.opsForValue().get(lngKey);
        String prevTsStr  = redis.opsForValue().get(tsKey);

        if (prevLatStr == null || prevLngStr == null || prevTsStr == null) return;

        double prevLat = Double.parseDouble(prevLatStr);
        double prevLng = Double.parseDouble(prevLngStr);
        long   prevTs  = Long.parseLong(prevTsStr);

        double hours = (now - prevTs) / 3_600_000.0;
        if (hours <= 0) return;

        double distKm = haversine(prevLat, prevLng, lat, lng);
        double speedKmh = distKm / hours;
        if (speedKmh > 500) {
            fired.add(new FiredRule("IMPOSSIBLE_TRAVEL", 0.30,
                    String.format("Implied travel speed %.0f km/h in %.1f min",
                            speedKmh, hours * 60)));
        }
    }

    /** Category is crypto/gaming AND merchant is new to this account → +0.20 */
    private void checkHighRiskCategory(String accountId, String merchantId, String category,
                                        List<FiredRule> fired) {
        if (!Set.of("crypto", "gaming").contains(category)) return;
        String key = velKey(accountId, "seen_merchants");
        Boolean seen = redis.opsForSet().isMember(key, merchantId);
        if (!Boolean.TRUE.equals(seen)) {
            fired.add(new FiredRule("HIGH_RISK_CATEGORY", 0.20,
                    "High-risk category '" + category + "' with a new merchant"));
        }
    }

    // ── state update ──────────────────────────────────────────────────────

    private void recordState(String accountId, TransactionEvent txn, long now) {
        String txnId = txn.id().toString();

        // Burst window
        String txnKey = velKey(accountId, "txns");
        redis.opsForZSet().add(txnKey, txnId, now);
        redis.expire(txnKey, Duration.ofSeconds(VEL_TTL_SEC));

        // Distinct-merchant window (member = merchantId, score = epoch millis)
        String merchantKey = velKey(accountId, "merchants");
        redis.opsForZSet().add(merchantKey, txn.merchantId(), now);
        redis.expire(merchantKey, Duration.ofSeconds(VEL_TTL_SEC));

        // Amount history ("txnId|amount" member, epoch millis score)
        String amountKey = velKey(accountId, "amounts");
        redis.opsForZSet().add(amountKey,
                txnId + "|" + txn.amount().toPlainString(), now);
        redis.expire(amountKey, Duration.ofDays(31));

        // Position (3 separate string keys so we avoid hash type-casting)
        if (txn.latitude() != null && txn.longitude() != null) {
            Duration posTtl = Duration.ofSeconds(POS_TTL_SEC);
            redis.opsForValue().set(velKey(accountId, "lat"),
                    String.valueOf(txn.latitude()), posTtl);
            redis.opsForValue().set(velKey(accountId, "lng"),
                    String.valueOf(txn.longitude()), posTtl);
            redis.opsForValue().set(velKey(accountId, "pos_ts"),
                    String.valueOf(now), posTtl);
        }

        // Seen-merchants set (for high-risk category check)
        String seenKey = velKey(accountId, "seen_merchants");
        redis.opsForSet().add(seenKey, txn.merchantId());
        redis.expire(seenKey, Duration.ofSeconds(SEEN_MERCHANT_TTL_SEC));
    }

    // ── helpers ───────────────────────────────────────────────────────────

    private String velKey(String accountId, String suffix) {
        return "vel:" + accountId + ":" + suffix;
    }

    private void trimWindow(String key, long now, long windowMs) {
        redis.opsForZSet().removeRangeByScore(key, 0, now - windowMs - 1);
    }

    /** Haversine great-circle distance in km. */
    private double haversine(double lat1, double lon1, double lat2, double lon2) {
        final double R = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
