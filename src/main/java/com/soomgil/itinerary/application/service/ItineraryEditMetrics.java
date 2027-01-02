package com.soomgil.itinerary.application.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.Objects;
import org.springframework.stereotype.Component;

/**
 * 일정 수정 요청의 version 검사 결과를 세는 지표.
 *
 * <p>요청 하나는 {@code success}와 {@code conflict} 중 하나로만 기록하므로 둘의 합이 전체 시도 횟수다.
 * 권한 부족이나 입력값 오류처럼 version 검사 전에 끝난 요청은 세지 않는다.
 *
 * <p>{@code success}는 version 검사를 통과했다는 뜻이다. 이후 다른 이유로 transaction이 rollback되어도 줄어들지 않는다.
 */
@Component
public class ItineraryEditMetrics {

	static final String METRIC_NAME = "soomgil.itinerary.edits";

	private final Counter success;
	private final Counter conflict;

	public ItineraryEditMetrics(MeterRegistry registry) {
		Objects.requireNonNull(registry, "registry must not be null");
		// 충돌이 한 번도 없어도 0으로 보이도록 시작할 때 둘 다 등록한다.
		this.success = counter(registry, "success");
		this.conflict = counter(registry, "conflict");
	}

	/**
	 * version이 일치해 수정이 받아들여진 요청을 기록한다.
	 */
	public void recordSuccess() {
		success.increment();
	}

	/**
	 * 다른 수정이 먼저 반영되어 version 불일치로 거절된 요청을 기록한다.
	 */
	public void recordConflict() {
		conflict.increment();
	}

	private static Counter counter(MeterRegistry registry, String result) {
		return Counter.builder(METRIC_NAME)
			.description("Itinerary edit requests by version check result")
			.tag("result", result)
			.register(registry);
	}
}
