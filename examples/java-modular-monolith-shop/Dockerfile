# syntax=docker/dockerfile:1

# Build stage: compiles the application with the Maven wrapper and splits the jar into layers.
FROM eclipse-temurin:25.0.5.1_2-jdk-alpine AS build
WORKDIR /workspace
# Maven itself: in a layer of its own, not in the cache that simultaneous builds share.
ENV MAVEN_USER_HOME=/opt/maven
COPY mvnw ./
COPY .mvn/ .mvn/
RUN ./mvnw -B -q --version
COPY pom.xml ./
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q dependency:go-offline
COPY src/ src/
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q package -DskipTests \
    && java -Djarmode=tools -jar target/*.jar extract --layers --launcher --destination target/extracted

# Runtime stage: a JRE, the layers from the least to the most often changed, and a non-root user.
FROM eclipse-temurin:25.0.5.1_2-jre-alpine
RUN addgroup -S app && adduser -S app -G app
USER app
WORKDIR /app
COPY --from=build /workspace/target/extracted/dependencies/ ./
COPY --from=build /workspace/target/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/target/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/target/extracted/application/ ./
EXPOSE 8080
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
