# syntax=docker/dockerfile:1

# --- Build : les tests (Testcontainers) se lancent hors de l'image, avec ./mvnw verify ---
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp package -DskipTests

# --- Exécution ---
FROM eclipse-temurin:25-jre-alpine
WORKDIR /app
RUN addgroup -S macompta && adduser -S macompta -G macompta
COPY --from=build /build/target/macompta-backend.jar app.jar
USER macompta
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=3s --start-period=60s --retries=5 \
  CMD wget -qO- http://localhost:8080/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
