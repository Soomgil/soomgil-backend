package com.soomgil.trip.infrastructure.cache;

import com.soomgil.trip.application.port.TripCursorAccess;
import com.soomgil.trip.application.query.handler.TripAccessGuard;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 인가된 커서 발행 권한을 Redis에 짧게 저장한다.
 *
 * <p>단일 WebSocket 서버의 수명에 맞춰 키를 구분한다. 무효화에 실패하면 키 공간을
 * 교체해 이전 권한을 재사용하지 않고, Redis를 읽을 수 없으면 DB에서 확인한다.
 */
@Component
public class RedisTripCursorAccess implements TripCursorAccess {

	private static final Logger log = LoggerFactory.getLogger(RedisTripCursorAccess.class);
	private static final String ACTIVE = "active";
	// 커밋 후 무효화가 선행됐거나 로드 토큰이 만료된 경우 기존 DB 판정을 적재하지 않는다.
	private static final DefaultRedisScript<Long> COMPLETE_LOAD = new DefaultRedisScript<>("""
		if redis.call('GET', KEYS[1]) == ARGV[1] and redis.call('EXISTS', KEYS[2]) == 0 then
			redis.call('SET', KEYS[1], ARGV[2], 'KEEPTTL')
			return 1
		end
		return 0
		""", Long.class);

	private final TripAccessGuard tripAccessGuard;
	private final StringRedisTemplate redis;
	private final Duration ttl;
	private final AtomicReference<UUID> namespace = new AtomicReference<>(UUID.randomUUID());

	public RedisTripCursorAccess(
		TripAccessGuard tripAccessGuard,
		StringRedisTemplate redis,
		@Value("${soomgil.collaboration.cursor-membership-cache-ttl-seconds:15}") long ttlSeconds
	) {
		this.tripAccessGuard = tripAccessGuard;
		this.redis = redis;
		this.ttl = Duration.ofSeconds(Math.max(1, ttlSeconds));
	}

	@Override
	public void requireActiveMember(UUID tripId, UUID userId) {
		UUID currentNamespace = namespace.get();
		String memberKey = memberKey(currentNamespace, tripId, userId);
		String deletedKey = deletedKey(currentNamespace, tripId);
		String loadToken = reserveLoad(memberKey, deletedKey);
		if (ACTIVE.equals(loadToken) && currentNamespace.equals(namespace.get())) {
			return;
		}

		tripAccessGuard.requireActiveMember(tripId, userId);
		if (loadToken != null && !ACTIVE.equals(loadToken)
			&& !completeLoad(currentNamespace, memberKey, deletedKey, loadToken)) {
			// 조회 중 무효화된 경우 이전 DB 판정으로 발행하지 않는다.
			tripAccessGuard.requireActiveMember(tripId, userId);
		}
	}

	/** 멤버십 변경이 커밋되면 해당 여행방·사용자의 판정과 진행 중인 캐시 적재를 폐기한다. */
	public void invalidateMemberAfterCommit(UUID tripId, UUID userId) {
		afterCommit(() -> redis.delete(memberKey(namespace.get(), tripId, userId)));
	}

	/** 여행방 삭제가 커밋되면 해당 여행방의 모든 멤버 판정을 TTL 동안 사용하지 않는다. */
	public void invalidateTripAfterCommit(UUID tripId) {
		afterCommit(() -> redis.opsForValue().set(deletedKey(namespace.get(), tripId), "1", ttl));
	}

	private String reserveLoad(String memberKey, String deletedKey) {
		try {
			var values = redis.opsForValue();
			List<String> result = values.multiGet(List.of(memberKey, deletedKey));
			if (result == null || result.get(1) != null) {
				return null;
			}
			String cached = result.get(0);
			if (ACTIVE.equals(cached)) {
				return ACTIVE;
			}
			if (cached != null) {
				return null;
			}
			String token = UUID.randomUUID().toString();
			return Boolean.TRUE.equals(values.setIfAbsent(memberKey, token, ttl)) ? token : null;
		}
		catch (DataAccessException exception) {
			log.debug("Cursor membership cache read unavailable", exception);
			return null;
		}
	}

	private boolean completeLoad(UUID currentNamespace, String memberKey, String deletedKey, String loadToken) {
		try {
			return currentNamespace.equals(namespace.get())
				&& Long.valueOf(1).equals(redis.execute(COMPLETE_LOAD, List.of(memberKey, deletedKey), loadToken, ACTIVE))
				&& currentNamespace.equals(namespace.get());
		}
		catch (DataAccessException exception) {
			log.debug("Cursor membership cache write unavailable", exception);
			return false;
		}
	}

	private void afterCommit(Runnable action) {
		if (!TransactionSynchronizationManager.isSynchronizationActive()) {
			invalidate(action);
			return;
		}
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCommit() {
				invalidate(action);
			}
		});
	}

	private void invalidate(Runnable action) {
		try {
			action.run();
		}
		catch (DataAccessException exception) {
			namespace.set(UUID.randomUUID());
			log.warn("Cursor membership cache invalidation failed; switched cache namespace", exception);
		}
	}

	private String memberKey(UUID currentNamespace, UUID tripId, UUID userId) {
		return tripPrefix(currentNamespace, tripId) + "member:" + userId;
	}

	private String deletedKey(UUID currentNamespace, UUID tripId) {
		return tripPrefix(currentNamespace, tripId) + "deleted";
	}

	private String tripPrefix(UUID currentNamespace, UUID tripId) {
		return "soomgil:cursor-membership:v1:" + currentNamespace + ":{" + tripId + "}:";
	}
}
