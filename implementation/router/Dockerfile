# Multi-Stage-Build, läuft für linux/amd64 und linux/arm64:
#   docker buildx build --platform linux/amd64,linux/arm64 --build-arg SWAGGER_UI=false -t llm-router:0.1.0 .
FROM maven:3.9-eclipse-temurin-25 AS build
# Swagger UI ins Image aufnehmen (/q/swagger-ui). Für lokale Tests true,
# für die DGX Spark bzw. den Betrieb false.
ARG SWAGGER_UI=false
WORKDIR /src
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests -Dquarkus.swagger-ui.always-include=${SWAGGER_UI}

FROM eclipse-temurin:25-jre
WORKDIR /app
RUN useradd --system --uid 1001 router
COPY --from=build --chown=1001 /src/target/quarkus-app/lib/ ./lib/
COPY --from=build --chown=1001 /src/target/quarkus-app/*.jar ./
COPY --from=build --chown=1001 /src/target/quarkus-app/app/ ./app/
COPY --from=build --chown=1001 /src/target/quarkus-app/quarkus/ ./quarkus/
USER 1001
EXPOSE 8080
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -Djava.util.logging.manager=org.jboss.logmanager.LogManager"
HEALTHCHECK --interval=30s --timeout=3s CMD bash -c 'exec 3<>/dev/tcp/127.0.0.1/8080 && printf "GET /q/health HTTP/1.0\r\n\r\n" >&3 && grep -q "UP" <&3'
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/quarkus-run.jar"]
