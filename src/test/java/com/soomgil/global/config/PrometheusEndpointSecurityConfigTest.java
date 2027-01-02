package com.soomgil.global.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.soomgil.global.error.ProblemDetailsFactory;
import com.soomgil.global.security.JwtToCurrentUserAuthenticationConverter;
import com.soomgil.global.security.ProblemDetailsAccessDeniedHandler;
import com.soomgil.global.security.ProblemDetailsAuthenticationEntryPoint;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

class PrometheusEndpointSecurityConfigTest {

	@Nested
	@WebMvcTest(controllers = MetricsStubController.class)
	@Import({
		SecurityConfig.class,
		PrometheusEndpointSecurityConfig.class,
		ProblemDetailsAuthenticationEntryPoint.class,
		ProblemDetailsAccessDeniedHandler.class,
		ProblemDetailsFactory.class,
		MetricsStubController.class
	})
	class Default {

		@Autowired
		private MockMvc mockMvc;

		@MockitoBean
		private JwtDecoder jwtDecoder;

		@MockitoBean
		private JwtToCurrentUserAuthenticationConverter jwtAuthenticationConverter;

		@Test
		void requiresAuthentication() throws Exception {
			mockMvc.perform(get("/actuator/prometheus")).andExpect(status().isUnauthorized());
		}
	}

	@Nested
	@WebMvcTest(controllers = MetricsStubController.class)
	@Import({
		SecurityConfig.class,
		PrometheusEndpointSecurityConfig.class,
		ProblemDetailsAuthenticationEntryPoint.class,
		ProblemDetailsAccessDeniedHandler.class,
		ProblemDetailsFactory.class,
		MetricsStubController.class
	})
	@TestPropertySource(properties = "soomgil.monitoring.prometheus-public=true")
	class PublicForLocalMonitoring {

		@Autowired
		private MockMvc mockMvc;

		@MockitoBean
		private JwtDecoder jwtDecoder;

		@MockitoBean
		private JwtToCurrentUserAuthenticationConverter jwtAuthenticationConverter;

		@Test
		void allowsOnlyPrometheusWithoutAuthentication() throws Exception {
			mockMvc.perform(get("/actuator/prometheus")).andExpect(status().isOk());
			mockMvc.perform(get("/actuator/metrics")).andExpect(status().isUnauthorized());
		}
	}

	@RestController
	static class MetricsStubController {

		@GetMapping({"/actuator/prometheus", "/actuator/metrics"})
		String metrics() {
			return "ok";
		}
	}
}
