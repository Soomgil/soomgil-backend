package com.soomgil.global.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * 로컬 Prometheus가 로그인 없이 {@code GET /actuator/prometheus}를 읽도록 허용한다.
 *
 * <p>{@code soomgil.monitoring.prometheus-public=true}일 때만 적용된다. 설정하지 않으면
 * {@link SecurityConfig}의 기본 규칙에 따라 인증이 필요하므로, 외부에 공개된 서버에서는 켜지 않는다.
 */
@Configuration
@ConditionalOnProperty(name = "soomgil.monitoring.prometheus-public", havingValue = "true")
public class PrometheusEndpointSecurityConfig {

	@Bean
	@Order(Ordered.HIGHEST_PRECEDENCE)
	SecurityFilterChain prometheusEndpointSecurityFilterChain(HttpSecurity http) throws Exception {
		return http
			.securityMatcher("/actuator/prometheus")
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(auth -> auth
				.requestMatchers(HttpMethod.GET, "/actuator/prometheus").permitAll()
				.anyRequest().denyAll()
			)
			.build();
	}
}
