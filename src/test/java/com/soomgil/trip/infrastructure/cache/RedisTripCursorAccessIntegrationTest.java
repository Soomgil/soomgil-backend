package com.soomgil.trip.infrastructure.cache;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.soomgil.global.error.BusinessException;
import com.soomgil.global.error.ErrorCode;
import com.soomgil.trip.application.query.handler.TripAccessGuard;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionSynchronizationUtils;

@EnabledIfEnvironmentVariable(named = "REDIS_TEST_PORT", matches = "[0-9]+")
class RedisTripCursorAccessIntegrationTest {

	private final UUID tripId = UUID.randomUUID();
	private final UUID userId = UUID.randomUUID();
	private final TripAccessGuard database = mock(TripAccessGuard.class);
	private LettuceConnectionFactory connection;
	private StringRedisTemplate redis;
	private RedisTripCursorAccess access;

	@BeforeEach
	void setUp() {
		connection = new LettuceConnectionFactory("127.0.0.1", Integer.parseInt(System.getenv("REDIS_TEST_PORT")));
		connection.afterPropertiesSet();
		connection.start();
		redis = spy(new StringRedisTemplate(connection));
		access = new RedisTripCursorAccess(database, redis, 15);
	}

	@AfterEach
	void tearDown() {
		connection.destroy();
	}

	@Test
	void cachesPerTripAndMemberAndInvalidatesOnlyAfterCommit() {
		UUID otherUser = UUID.randomUUID();
		UUID otherTrip = UUID.randomUUID();
		access.requireActiveMember(tripId, userId);
		access.requireActiveMember(tripId, otherUser);
		access.requireActiveMember(otherTrip, userId);
		var keys = redis.keys("soomgil:cursor-membership:v1:*:{" + tripId + "}:member:" + userId);
		assertThat(keys).hasSize(1);
		assertThat(redis.getExpire(keys.iterator().next())).isBetween(1L, 15L);

		TransactionSynchronizationManager.initSynchronization();
		try {
			access.invalidateMemberAfterCommit(tripId, userId);
			access.requireActiveMember(tripId, userId);
			verify(database, times(1)).requireActiveMember(tripId, userId);
		}
		finally {
			TransactionSynchronizationManager.clearSynchronization();
		}

		access.requireActiveMember(tripId, userId);
		verify(database, times(1)).requireActiveMember(tripId, userId);
		TransactionSynchronizationManager.initSynchronization();
		try {
			access.invalidateMemberAfterCommit(tripId, userId);
			TransactionSynchronizationUtils.triggerAfterCommit();
		}
		finally {
			TransactionSynchronizationManager.clearSynchronization();
		}
		when(database.requireActiveMember(tripId, userId)).thenThrow(new BusinessException(ErrorCode.FORBIDDEN));
		assertThatThrownBy(() -> access.requireActiveMember(tripId, userId)).isInstanceOf(BusinessException.class);
		access.requireActiveMember(tripId, otherUser);
		access.requireActiveMember(otherTrip, userId);
		verify(database, times(1)).requireActiveMember(tripId, otherUser);
		verify(database, times(1)).requireActiveMember(otherTrip, userId);
	}

	@Test
	void doesNotRefillARevokedMembershipFromAnInFlightDatabaseCheck() {
		when(database.requireActiveMember(tripId, userId))
			.thenAnswer(invocation -> {
				access.invalidateMemberAfterCommit(tripId, userId);
				return null;
			})
			.thenThrow(new BusinessException(ErrorCode.FORBIDDEN));

		assertThatThrownBy(() -> access.requireActiveMember(tripId, userId)).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> access.requireActiveMember(tripId, userId)).isInstanceOf(BusinessException.class);
		verify(database, times(3)).requireActiveMember(tripId, userId);
	}

	@Test
	void invalidatesAllCachedMembersWhenTripIsDeleted() {
		UUID otherUser = UUID.randomUUID();
		access.requireActiveMember(tripId, userId);
		access.requireActiveMember(tripId, otherUser);
		access.invalidateTripAfterCommit(tripId);
		when(database.requireActiveMember(tripId, userId)).thenThrow(new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
		when(database.requireActiveMember(tripId, otherUser)).thenThrow(new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));

		assertThatThrownBy(() -> access.requireActiveMember(tripId, userId)).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> access.requireActiveMember(tripId, otherUser)).isInstanceOf(BusinessException.class);
	}

	@Test
	void discardsPriorGrantsIfRedisInvalidationFails() {
		access.requireActiveMember(tripId, userId);
		doThrow(new RedisConnectionFailureException("cache unavailable")).when(redis).delete(anyString());
		access.invalidateMemberAfterCommit(tripId, userId);
		when(database.requireActiveMember(tripId, userId)).thenThrow(new BusinessException(ErrorCode.FORBIDDEN));

		assertThatThrownBy(() -> access.requireActiveMember(tripId, userId)).isInstanceOf(BusinessException.class);
	}

	@Test
	void usesDatabaseWhenRedisCannotBeRead() {
		access.requireActiveMember(tripId, userId);
		var values = spy(redis.opsForValue());
		doThrow(new RedisConnectionFailureException("cache unavailable")).when(values).multiGet(anyList());
		doReturn(values).when(redis).opsForValue();

		access.requireActiveMember(tripId, userId);
		verify(database, times(2)).requireActiveMember(tripId, userId);
	}
}
