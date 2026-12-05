# syntax=docker/dockerfile:1
# Build stage: compile the jar with the Maven wrapper.
FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -q -B dependency:go-offline
COPY src src
RUN ./mvnw -q -B -DskipTests package && cp target/gym-tracker-*.jar /app.jar

# Run stage: just a JRE and the jar.
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 10001 gym && mkdir -p /app/data && chown gym /app/data
COPY --from=build /app.jar /app/app.jar
USER gym
ENV PORT=8080 \
    SPRING_THYMELEAF_CACHE=true \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -Xss512k -XX:TieredStopAtLevel=1"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
