FROM gradle:8.6.0-jdk21 AS cache-deps
WORKDIR /home/gradle/app

COPY gradlew .
COPY gradle gradle
COPY build.gradle.kts settings.gradle.kts gradle.properties ./

RUN chmod +x ./gradlew
RUN ./gradlew dependencies --no-daemon || true

FROM gradle:8.6.0-jdk21 AS build
WORKDIR /home/gradle/app

COPY --from=cache-deps /home/gradle/.gradle /home/gradle/.gradle

COPY . .

RUN chmod +x ./gradlew
RUN ./gradlew buildFatJar --no-daemon

FROM amazoncorretto:21 AS runtime
WORKDIR /app

COPY --from=build /home/gradle/app/build/libs/*.jar app.jar

EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]
