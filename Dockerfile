ARG BUILD_STAGE=builder-normal

# ЭТАП 1: Базовый образ для сборки
FROM eclipse-temurin:21-jdk-jammy AS build-base
WORKDIR /app
COPY gradlew .
COPY gradle ./gradle
COPY build.gradle.kts .
COPY settings.gradle.kts .

# ЭТАП 2а: Сборщик для обычных сервисов
FROM build-base AS builder-normal
ARG MODULE_NAME
COPY common-libs ./common-libs
COPY ${MODULE_NAME} ./${MODULE_NAME}
RUN ./gradlew :${MODULE_NAME}:bootJar -x test --no-daemon

# ЭТАП 2б: Сборщик для gRPC сервисов
FROM build-base AS builder-grpc
ARG MODULE_NAME

COPY common-libs ./common-libs
COPY ingredient-api ./ingredient-api
COPY recipe-api ./recipe-api
COPY ${MODULE_NAME} ./${MODULE_NAME}
RUN ./gradlew :${MODULE_NAME}:bootJar -x test --no-daemon

# Динамический выбор сборщика
FROM ${BUILD_STAGE} AS selected-builder

# ЭТАП 3: Финальный легковесный образ
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
ARG MODULE_NAME

# Забираю JAR-файл из тяжелого билдера в легкий контейнер
COPY --from=selected-builder /app/${MODULE_NAME}/build/libs/*.jar app.jar
CMD ["java", "-jar", "app.jar"]
