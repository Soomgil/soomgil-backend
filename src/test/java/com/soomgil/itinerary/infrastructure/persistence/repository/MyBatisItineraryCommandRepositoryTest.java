package com.soomgil.itinerary.infrastructure.persistence.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.soomgil.itinerary.application.service.ItineraryEditMetrics;
import com.soomgil.itinerary.infrastructure.persistence.mapper.ItineraryCommandMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MyBatisItineraryCommandRepositoryTest {

	private static final UUID TRIP_ID = UUID.fromString("10000000-0000-0000-0000-000000000001");
	private static final Instant NOW = Instant.parse("2026-06-17T00:00:00Z");

	private final ItineraryCommandMapper mapper = mock(ItineraryCommandMapper.class);
	private final SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
	private final MyBatisItineraryCommandRepository repository =
		new MyBatisItineraryCommandRepository(mapper, new ItineraryEditMetrics(meterRegistry));

	@Test
	void countersStartAtZeroBeforeAnyEdit() {
		assertThat(editCount("success")).isZero();
		assertThat(editCount("conflict")).isZero();
	}

	@Test
	void countsSuccessWhenVersionMatches() {
		when(mapper.incrementItineraryVersion(TRIP_ID, 3, NOW)).thenReturn(4L);

		assertThat(repository.incrementItineraryVersion(TRIP_ID, 3, NOW)).hasValue(4);
		assertThat(editCount("success")).isEqualTo(1);
		assertThat(editCount("conflict")).isZero();
	}

	@Test
	void countsConflictWhenVersionDoesNotMatch() {
		when(mapper.incrementItineraryVersion(TRIP_ID, 3, NOW)).thenReturn(null);

		assertThat(repository.incrementItineraryVersion(TRIP_ID, 3, NOW)).isEmpty();
		assertThat(editCount("success")).isZero();
		assertThat(editCount("conflict")).isEqualTo(1);
	}

	private double editCount(String result) {
		return meterRegistry.get("soomgil.itinerary.edits").tag("result", result).counter().count();
	}
}
