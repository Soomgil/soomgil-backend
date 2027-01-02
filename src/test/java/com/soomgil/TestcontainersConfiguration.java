package com.soomgil;

import com.soomgil.support.SoomgilMySqlContainer;
import com.soomgil.support.UuidJdbcTemplate;
import javax.sql.DataSource;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

	@Bean
	@ServiceConnection
	SoomgilMySqlContainer mysqlContainer() {
		return new SoomgilMySqlContainer();
	}

	@Bean
	JdbcTemplate jdbcTemplate(DataSource dataSource) {
		return new UuidJdbcTemplate(dataSource);
	}

	@Bean
	@ServiceConnection(name = "redis")
	GenericContainer<?> redisContainer() {
		return new GenericContainer<>(DockerImageName.parse("redis:7-alpine")).withExposedPorts(6379);
	}

}
