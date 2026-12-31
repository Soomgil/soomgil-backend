package com.soomgil.support;

import java.util.Map;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

/** 운영과 같은 계정 권한·접속 설정으로 띄우는 테스트용 MySQL. 데이터는 메모리에만 둔다. */
public class SoomgilMySqlContainer extends MySQLContainer<SoomgilMySqlContainer> {

	public SoomgilMySqlContainer() {
		super(DockerImageName.parse("mysql:8.4"));
		withDatabaseName("soomgil");
		withUsername("soomgil");
		withPassword("test-only");
		withCopyFileToContainer(MountableFile.forHostPath("docker/mysql/init"), "/docker-entrypoint-initdb.d");
		withTmpFs(Map.of("/var/lib/mysql", "rw"));
		// 버려도 되는 데이터라 장애 복구용 기록을 끄고 빠르게 띄운다.
		withCommand("--skip-log-bin", "--innodb-flush-log-at-trx-commit=0", "--innodb-doublewrite=OFF");
		withUrlParam("connectionTimeZone", "UTC");
		withUrlParam("forceConnectionTimeZoneToSession", "true");
		withUrlParam("characterEncoding", "UTF-8");
		withUrlParam("connectionCollation", "utf8mb4_0900_bin");
	}
}
