package com.soomgil.support;

import java.nio.ByteBuffer;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.jdbc.core.ColumnMapRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementSetter;
import org.springframework.jdbc.core.RowMapper;

/**
 * 테스트 준비·검증 SQL에서 {@link UUID}를 그대로 쓰게 해주는 JdbcTemplate.
 *
 * <p>Connector/J는 UUID를 {@code BINARY(16)}로 바꿔주지 않는다. 운영 코드는 이 변환에 기대지 않아야 하므로
 * JdbcTemplate을 직접 쓰는 저장소는 일반 JdbcTemplate으로 따로 검증한다.
 */
public class UuidJdbcTemplate extends JdbcTemplate {

	public UuidJdbcTemplate(DataSource dataSource) {
		super(dataSource);
	}

	public static byte[] bytes(UUID value) {
		return ByteBuffer.allocate(16)
			.putLong(value.getMostSignificantBits())
			.putLong(value.getLeastSignificantBits())
			.array();
	}

	private static UUID uuid(byte[] value) {
		if (value == null) {
			return null;
		}
		ByteBuffer buffer = ByteBuffer.wrap(value);
		return new UUID(buffer.getLong(), buffer.getLong());
	}

	@Override
	protected PreparedStatementSetter newArgPreparedStatementSetter(Object[] args) {
		Object[] converted = args == null ? null : Arrays.stream(args)
			.map(value -> value instanceof UUID id ? bytes(id) : value)
			.toArray();
		return super.newArgPreparedStatementSetter(converted);
	}

	@Override
	protected <T> RowMapper<T> getSingleColumnRowMapper(Class<T> requiredType) {
		if (requiredType == UUID.class) {
			return (resultSet, rowNumber) -> requiredType.cast(uuid(resultSet.getBytes(1)));
		}
		return super.getSingleColumnRowMapper(requiredType);
	}

	@Override
	protected RowMapper<Map<String, Object>> getColumnMapRowMapper() {
		return new ColumnMapRowMapper() {
			@Override
			protected Object getColumnValue(ResultSet resultSet, int index) throws SQLException {
				ResultSetMetaData metadata = resultSet.getMetaData();
				boolean uuidColumn = "BINARY".equals(metadata.getColumnTypeName(index)) && metadata.getPrecision(index) == 16;
				return uuidColumn ? uuid(resultSet.getBytes(index)) : super.getColumnValue(resultSet, index);
			}
		};
	}
}
