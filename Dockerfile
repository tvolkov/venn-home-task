FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace
COPY . .
RUN ./gradlew --no-daemon bootJar

FROM eclipse-temurin:25-jre
COPY --from=build /workspace/build/libs/venn-home-task-1.0.0.jar /app.jar
WORKDIR /data
USER 10001
ENTRYPOINT ["java", "-jar", "/app.jar"]
