FROM eclipse-temurin:21-jdk-jammy AS build
WORKDIR /app

COPY . .
RUN --mount=type=cache,id=nom-nom-gradle,target=/root/.gradle,sharing=locked \
    sh ./gradlew bootJar --no-daemon --parallel --max-workers=4

FROM eclipse-temurin:21-jre-jammy
WORKDIR /app

ARG MODULE_NAME
COPY --from=build /app/${MODULE_NAME}/build/libs/*.jar /app/app.jar
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
