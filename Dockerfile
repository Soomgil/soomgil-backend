FROM eclipse-temurin:21-jdk

WORKDIR /workspace

COPY gradle ./gradle
COPY gradlew build.gradle settings.gradle gradle.properties ./
# BuildKit mounts disappear at runtime. Keep the wrapper and a read-only
# dependency cache in the image for developers starting with empty volumes.
RUN --mount=type=cache,id=soomgil-gradle-jdk21,target=/root/.gradle/caches,sharing=locked \
    chmod +x gradlew && ./gradlew resolveDockerDependencies --no-daemon && \
    mkdir -p /opt/gradle-deps && cp -a /root/.gradle/caches/modules-2 /opt/gradle-deps/ && \
    rm -f /opt/gradle-deps/modules-2/modules-2.lock /opt/gradle-deps/modules-2/gc.properties
ENV GRADLE_RO_DEP_CACHE=/opt/gradle-deps

COPY src ./src
COPY docker ./docker
COPY compose.yaml ./

EXPOSE 8080

CMD ["./gradlew", "bootRun", "--no-daemon"]
