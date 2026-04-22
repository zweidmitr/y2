FROM maven:3.9.8-amazoncorretto-17 AS build
WORKDIR /app

COPY pom.xml ./

COPY src ./src
RUN mvn clean package -DskipTests

FROM amazoncorretto:17-alpine
WORKDIR /app

RUN apk add --no-cache python3 py3-pip ffmpeg curl && \
    python3 -m pip install --break-system-packages yt-dlp

COPY --from=build /app/target/*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
