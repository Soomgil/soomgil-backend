package com.soomgil.global.persistence;

import java.nio.ByteBuffer;
import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;
import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;
import org.apache.ibatis.type.MappedJdbcTypes;
import org.apache.ibatis.type.MappedTypes;

/**
 * MySQL {@code BINARY(16)}와 Java {@link UUID} 간 변환을 담당한다.
 *
 * <p>바이트 순서는 SQL의 {@code UUID_TO_BIN(값)}, {@code BIN_TO_UUID(값)}과 같다.
 */
@MappedTypes(UUID.class)
@MappedJdbcTypes(value = JdbcType.BINARY, includeNullJdbcType = true)
public class UuidTypeHandler extends BaseTypeHandler<UUID> {

	@Override
	public void setNonNullParameter(PreparedStatement statement, int index, UUID parameter, JdbcType jdbcType)
		throws SQLException {
		statement.setBytes(index, toBytes(parameter));
	}

	@Override
	public UUID getNullableResult(ResultSet resultSet, String columnName) throws SQLException {
		return toUuid(resultSet.getBytes(columnName));
	}

	@Override
	public UUID getNullableResult(ResultSet resultSet, int columnIndex) throws SQLException {
		return toUuid(resultSet.getBytes(columnIndex));
	}

	@Override
	public UUID getNullableResult(CallableStatement statement, int columnIndex) throws SQLException {
		return toUuid(statement.getBytes(columnIndex));
	}

	static byte[] toBytes(UUID value) {
		return ByteBuffer.allocate(16)
			.putLong(value.getMostSignificantBits())
			.putLong(value.getLeastSignificantBits())
			.array();
	}

	static UUID toUuid(byte[] value) {
		if (value == null) {
			return null;
		}
		ByteBuffer buffer = ByteBuffer.wrap(value);
		return new UUID(buffer.getLong(), buffer.getLong());
	}
}
