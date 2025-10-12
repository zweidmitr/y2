# ---------- Stage 1: Build ----------
FROM maven:3.9.6-amazoncorretto-21 AS build
WORKDIR /app

COPY pom.xml ./
RUN mvn dependency:go-offline dependency:resolve-plugins

COPY src ./src
RUN mvn clean package -DskipTests

# ---------- Stage 2: Runtime ----------
FROM eclipse-temurin:21-jdk-alpine AS runtime
WORKDIR /app

# Устанавливаем зависимости
RUN apk add --no-cache \
      ffmpeg \
      python3 \
      py3-pip \
      yt-dlp \
      curl \
      bash

# Копируем jar
COPY --from=build /app/target/*.jar app.jar

# Исправляем PATH для java (Alpine ломает симлинк)
ENV JAVA_HOME=/opt/java/openjdk
ENV PATH="${JAVA_HOME}/bin:${PATH}"

# Проверка
RUN java -version && python3 --version && yt-dlp --version && ffmpeg -version | head -n 1

# Запуск
ENTRYPOINT ["java", "-jar", "app.jar"]
