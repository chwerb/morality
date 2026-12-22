
# Stage 1: Build Spring Boot
FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /app

COPY pom.xml .

RUN mvn dependency:go-offline -B

COPY src ./src

RUN mvn clean package -DskipTests

# Stage 2: Run Spring Boot
FROM eclipse-temurin:21-jre

WORKDIR /app

COPY --from=build /app/target/backend-0.0.1-SNAPSHOT.jar app.jar

EXPOSE 8080

# Ephemeral local key unless a persistent key is supplied.
ENTRYPOINT ["sh", "-ec", "export JWT_SECRET=${JWT_SECRET:-$(head -c 32 /dev/urandom | base64)}; exec java -jar app.jar"]
