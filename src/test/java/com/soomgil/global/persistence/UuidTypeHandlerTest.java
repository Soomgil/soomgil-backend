package com.soomgil.global.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HexFormat;
import java.util.UUID;
import org.apache.ibatis.type.JdbcType;
import org.junit.jupiter.api.Test;

class UuidTypeHandlerTest {

	private final UuidTypeHandler handler = new UuidTypeHandler();

	@Test
	void writesUuidAsSixteenBytesInTextOrder() throws Exception {
		PreparedStatement statement = mock(PreparedStatement.class);
		UUID value = UUID.fromString("10000000-0000-0000-0000-000000000001");

		handler.setNonNullParameter(statement, 1, value, JdbcType.BINARY);

		verify(statement).setBytes(1, HexFormat.of().parseHex("10000000000000000000000000000001"));
	}

	@Test
	void readsUuidWithoutStringConversion() throws Exception {
		ResultSet resultSet = mock(ResultSet.class);
		UUID value = UUID.fromString("10000000-0000-0000-0000-000000000001");
		when(resultSet.getBytes("id")).thenReturn(HexFormat.of().parseHex("10000000000000000000000000000001"));

		assertThat(handler.getNullableResult(resultSet, "id")).isEqualTo(value);
	}
}
