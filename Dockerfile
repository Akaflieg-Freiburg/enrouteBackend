# syntax=docker/dockerfile:1

# Packages the JAR from `./gradlew bootJar`; building it outside lets CI reuse its Gradle cache.
FROM --platform=$BUILDPLATFORM eclipse-temurin:25-jre-noble AS extract
WORKDIR /src
COPY build/libs/ libs/
# Splits the JAR into layers: a code change then only replaces the small application layer.
RUN cp "$(ls libs/*.jar | grep -v plain)" application.jar \
    && java -Djarmode=tools -jar application.jar extract --layers --destination extracted

FROM eclipse-temurin:25-jre-noble
# NetCDF-Java creates folders under ~/.unidata and logs a warning without a home directory.
RUN useradd --create-home --uid 10001 app
WORKDIR /app
COPY --from=extract /src/extracted/dependencies/ ./
COPY --from=extract /src/extracted/spring-boot-loader/ ./
COPY --from=extract /src/extracted/snapshot-dependencies/ ./
COPY --from=extract /src/extracted/application/ ./
USER app
EXPOSE 8080
# The JVM sizes its heap from the container's memory limit, not the host's.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "application.jar"]
