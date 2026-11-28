# syntax=docker/dockerfile:1

FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace

ARG SERVICE
RUN test -n "$SERVICE" || (echo "ERROR: Docker build arg SERVICE is required. Example: --build-arg SERVICE=api-gateway" && exit 1)

COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY config-server/pom.xml config-server/pom.xml
COPY discovery-server/pom.xml discovery-server/pom.xml
COPY api-gateway/pom.xml api-gateway/pom.xml
COPY user-service/pom.xml user-service/pom.xml
COPY catalog-service/pom.xml catalog-service/pom.xml
COPY library-service/pom.xml library-service/pom.xml
COPY review-service/pom.xml review-service/pom.xml
COPY frontend/pom.xml frontend/pom.xml

RUN chmod +x mvnw && ./mvnw -B -q -pl ${SERVICE} -am dependency:go-offline

COPY config-server/src config-server/src
COPY discovery-server/src discovery-server/src
COPY api-gateway/src api-gateway/src
COPY user-service/src user-service/src
COPY catalog-service/src catalog-service/src
COPY library-service/src library-service/src
COPY review-service/src review-service/src
COPY frontend/src frontend/src

RUN ./mvnw -B -DskipTests -pl ${SERVICE} -am package \
    && mkdir -p /out \
    && JAR="$(ls /workspace/${SERVICE}/target/*.jar | grep -v '\.original$' | head -n 1)" \
    && cp "$JAR" /out/app.jar

FROM eclipse-temurin:17-jre
WORKDIR /app

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system app \
    && useradd --system --gid app --home-dir /app --no-create-home app \
    && mkdir -p /app/data/posters

COPY --from=build /out/app.jar /app/app.jar
RUN chown -R app:app /app

USER app

ENV JAVA_OPTS=""

EXPOSE 8080

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
