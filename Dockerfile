FROM eclipse-temurin:25-jdk AS build
WORKDIR /build
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY backend backend
RUN ./mvnw -B -ntp -pl backend/lab-api -am verify

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /build/backend/lab-api/target/thread-lab-api.jar api.jar
USER 10001
ENV SERVER_ADDRESS=0.0.0.0
ENTRYPOINT ["java", "-Xmx220m", "-XX:ActiveProcessorCount=2", "-XX:+ExitOnOutOfMemoryError", "-jar", "api.jar"]
