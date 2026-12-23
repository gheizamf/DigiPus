FROM maven:3.9.11-eclipse-temurin-21 AS build
WORKDIR /build

COPY pom.xml ./
COPY src ./src
RUN mvn -B -ntp -DskipTests package \
    && cp target/digipus-backend-*.jar /build/digipus.jar

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN apk add --no-cache curl fontconfig font-dejavu \
    && addgroup -S -g 10001 digipus \
    && adduser -S -D -H -u 10001 -G digipus digipus \
    && mkdir -p /app/private-data/pdfs \
    && chown -R 10001:10001 /app/private-data

COPY --from=build /build/digipus.jar /app/digipus.jar

USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-Djava.awt.headless=true", "-jar", "/app/digipus.jar"]
