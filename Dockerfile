# ============================================
# Stage 1: Build the application
# ============================================
FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /app

# Copy Maven config first (for better layer caching)
COPY pom.xml .

# Copy backend source code
COPY src ./src

# Copy frontend source (needed by frontend-maven-plugin)
COPY frontend ./frontend

# Build the full application (backend + frontend)
RUN mvn clean package -DskipTests

# ============================================
# Stage 2: Runtime image
# ============================================
FROM eclipse-temurin:17-jdk-jammy
WORKDIR /app

# Copy the built JAR from build stage
COPY --from=build /app/target/semantic-career-architect-0.0.1-SNAPSHOT.jar /app/app.jar

EXPOSE 8080

# Run with docker profile
ENTRYPOINT ["java", "-jar", "/app/app.jar", "--spring.profiles.active=docker"]
