# syntax=docker/dockerfile:1.7
FROM maven:3.9.8-amazoncorretto-17 AS build
WORKDIR /app

COPY pom.xml ./
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -q -DskipTests package

FROM amazoncorretto:17-alpine
WORKDIR /app

RUN apk add --no-cache python3 py3-pip ffmpeg curl && \
    python3 -m pip install --break-system-packages yt-dlp

COPY --from=build /app/target/*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
