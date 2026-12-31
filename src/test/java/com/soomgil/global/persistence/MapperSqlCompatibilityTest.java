package com.soomgil.global.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.soomgil.TestcontainersConfiguration;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 모든 MyBatis 매퍼 메서드를 실제 MySQL에서 실행해 문법과 자료형이 맞는지 확인한다.
 *
 * <p>값은 형식만 맞춘 가짜라 외래 키 같은 제약 위반은 정상이다. 조회 결과가 옳은지는 도메인별 통합 테스트가 맡는다.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class MapperSqlCompatibilityTest {

	private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-00000000abcd");

	/** 가짜 값 때문에 생기는 제약 위반: NULL 금지, 중복, 외래 키(2종), CHECK, 길이 초과. */
	private static final Set<Integer> EXPECTED_CONSTRAINT_ERRORS = Set.of(1048, 1062, 1451, 1452, 3819, 1406);

	/** SQL도 호출하는 곳도 없이 선언만 남은 메서드. MySQL 전환 전부터 실행할 수 없었다. */
	private static final Set<String> DECLARED_WITHOUT_SQL = Set.of("TripQueryMapper.findTripMemberThumbnails");

	@Autowired
	private SqlSessionFactory sessionFactory;

	@Autowired
	private SqlSessionTemplate session;

	@Autowired
	private PlatformTransactionManager transactionManager;

	@ParameterizedTest(name = "선택 값을 채움={0}")
	@ValueSource(booleans = {true, false})
	void everyMapperMethodRunsOnMySql(boolean fillOptional) {
		List<String> problems = new ArrayList<>();
		int executed = 0;
		List<Class<?>> mappers = sessionFactory.getConfiguration().getMapperRegistry().getMappers().stream()
			.sorted(Comparator.comparing(Class::getName)).toList();
		for (Class<?> mapper : mappers) {
			for (Method method : mapper.getMethods()) {
				if (Modifier.isStatic(method.getModifiers())
					|| DECLARED_WITHOUT_SQL.contains(mapper.getSimpleName() + "." + method.getName())) {
					continue;
				}
				executed++;
				String problem = run(mapper, method, fillOptional);
				if (problem != null) {
					problems.add(mapper.getSimpleName() + "." + method.getName() + ": " + problem);
				}
			}
		}
		assertThat(executed).isGreaterThan(300);
		assertThat(problems).isEmpty();
	}

	private String run(Class<?> mapper, Method method, boolean fillOptional) {
		TransactionTemplate transaction = new TransactionTemplate(transactionManager);
		return transaction.execute(status -> {
			status.setRollbackOnly();
			try {
				Object[] arguments = new Object[method.getParameterCount()];
				for (int i = 0; i < arguments.length; i++) {
					arguments[i] = sample(method.getGenericParameterTypes()[i], method.getParameters()[i].getName(), fillOptional);
				}
				method.invoke(session.getMapper(mapper), arguments);
				return null;
			}
			catch (InvocationTargetException failure) {
				return describe(failure.getCause());
			}
			catch (ReflectiveOperationException failure) {
				return "가짜 인자를 만들지 못함: " + failure;
			}
		});
	}

	private static String describe(Throwable failure) {
		for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
			if (cause instanceof SQLException sql) {
				return EXPECTED_CONSTRAINT_ERRORS.contains(sql.getErrorCode())
					? null : sql.getErrorCode() + " " + sql.getMessage();
			}
		}
		return failure.toString();
	}

	private static Object sample(Type type, String name, boolean fillOptional)
		throws ReflectiveOperationException {
		if (type instanceof ParameterizedType generic) {
			Class<?> raw = (Class<?>) generic.getRawType();
			if (Collection.class.isAssignableFrom(raw)) {
				Object element = sample(generic.getActualTypeArguments()[0], name, true);
				return Set.class.isAssignableFrom(raw) ? Set.of(element) : List.of(element);
			}
			return Map.class.isAssignableFrom(raw) ? Map.of() : null;
		}
		Class<?> raw = (Class<?>) type;
		if (raw == int.class || raw == Integer.class) return 1;
		if (raw == long.class || raw == Long.class) return 1L;
		if (raw == short.class || raw == Short.class) return (short) 1;
		if (raw == double.class || raw == Double.class) return 1.0;
		if (raw == boolean.class || raw == Boolean.class) return fillOptional;
		if (!fillOptional && !isRecordLike(raw)) return null;
		if (raw == String.class) return text(name);
		if (raw == UUID.class) return ID;
		if (raw == BigDecimal.class) return BigDecimal.ONE;
		if (raw == Instant.class) return Instant.parse("2026-01-02T03:04:05.123456Z");
		if (raw == OffsetDateTime.class) return OffsetDateTime.parse("2026-01-02T03:04:05.123456Z");
		if (raw == LocalDateTime.class) return LocalDateTime.of(2026, 1, 2, 3, 4);
		if (raw == LocalDate.class) return LocalDate.of(2026, 1, 2);
		if (raw == LocalTime.class) return LocalTime.of(3, 4);
		if (raw.isEnum()) return raw.getEnumConstants()[0];
		if (raw == Object.class) return "1";
		Constructor<?> constructor = raw.getDeclaredConstructors()[0];
		constructor.setAccessible(true);
		Object[] arguments = new Object[constructor.getParameterCount()];
		for (int i = 0; i < arguments.length; i++) {
			arguments[i] = sample(constructor.getGenericParameterTypes()[i], constructor.getParameters()[i].getName(), fillOptional);
		}
		try {
			return constructor.newInstance(arguments);
		}
		catch (InvocationTargetException requiredValueMissing) {
			return withRequiredValues(constructor, arguments);
		}
	}

	/** 생성자가 null을 거부하면 필수 값만 남기고 나머지를 비운다. */
	private static Object withRequiredValues(Constructor<?> constructor, Object[] sparse)
		throws ReflectiveOperationException {
		Object[] arguments = new Object[sparse.length];
		for (int i = 0; i < arguments.length; i++) {
			arguments[i] = sample(constructor.getGenericParameterTypes()[i], constructor.getParameters()[i].getName(), true);
		}
		Object result = constructor.newInstance(arguments);
		for (int i = 0; i < arguments.length; i++) {
			Object filled = arguments[i];
			arguments[i] = sparse[i];
			try {
				result = constructor.newInstance(arguments);
			}
			catch (InvocationTargetException required) {
				arguments[i] = filled;
			}
		}
		return result;
	}

	private static boolean isRecordLike(Class<?> type) {
		return type.isRecord() || type.getName().startsWith("com.soomgil") && !type.isEnum();
	}

	private static String text(String name) {
		String lower = name.toLowerCase();
		if (lower.contains("json") || lower.contains("payload") || lower.contains("metadata") || lower.contains("snapshot")
			|| lower.contains("geometry") || lower.contains("style") || lower.contains("diff")) {
			return "{\"k\": \"v\"}";
		}
		return lower.endsWith("id") || lower.endsWith("ids") ? ID.toString() : "1";
	}
}
