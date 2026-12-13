# Multi-stage: Java 21 para Spring Boot. Contexto de Docker: carpeta backend.
FROM maven:3.9.11-eclipse-temurin-21 AS build
# initdb de PostgreSQL embebido no puede ejecutarse como root durante las pruebas.
RUN groupadd --system --gid 10001 appkaiju \
    && useradd --system --uid 10001 --gid appkaiju --create-home --home-dir /home/appkaiju appkaiju \
    && mkdir -p /workspace \
    && chown appkaiju:appkaiju /workspace
WORKDIR /workspace
ENV MAVEN_CONFIG=/home/appkaiju/.m2
COPY --chown=10001:10001 pom.xml ./
COPY --chown=10001:10001 src ./src
USER 10001
RUN mvn -B -ntp verify

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 --home-dir /app appkaiju
WORKDIR /app
COPY --from=build /workspace/target/kaiju-inventory-api-0.1.0-SNAPSHOT.jar /app/app.jar
USER 10001
EXPOSE 8080
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0"
ENV SPRING_PROFILES_ACTIVE=cloud
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
