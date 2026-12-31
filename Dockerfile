# syntax=docker/dockerfile:1.7
FROM --platform=$BUILDPLATFORM eclipse-temurin:21-jdk-alpine AS builder
WORKDIR /app

COPY .mvn/ .mvn
COPY mvnw pom.xml ./
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw -B dependency:go-offline

COPY src ./src
RUN ./mvnw -B package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Actualizar paquetes Alpine y crear usuario non-root sin home ni shell interactiva
RUN apk upgrade --no-cache \
  && addgroup -S -g 10001 spring \
  && adduser -S -u 10001 -G spring -H -s /sbin/nologin spring \
  && chown root:10001 /app \
  && chmod 550 /app

# JAR de solo lectura para el proceso Java (440 = r-- para root, r-- para grupo 10001)
COPY --from=builder --chown=root:10001 --chmod=440 /app/target/*.jar /app/app.jar

USER 10001:10001
EXPOSE 8081

HEALTHCHECK --interval=15s --timeout=5s --start-period=45s --retries=3 \
  CMD wget -qO- http://127.0.0.1:8081/actuator/health/readiness | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:InitialRAMPercentage=35.0", "-XX:MaxRAMPercentage=65.0", "-XX:+ExitOnOutOfMemoryError", "-Djava.security.egd=file:/dev/./urandom", "-Dpdfbox.fontcache=/tmp", "-jar", "/app/app.jar"]
