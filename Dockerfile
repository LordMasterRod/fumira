# 1. Interface Vue
FROM node:22-alpine AS front
WORKDIR /front
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# 2. API Spring Boot, qui embarque l'interface
FROM maven:3.9-eclipse-temurin-21 AS back
WORKDIR /app
COPY backend/pom.xml ./
RUN mvn -q -B dependency:go-offline
COPY backend/src ./src
COPY --from=front /front/dist ./src/main/resources/static
RUN mvn -q -B package -DskipTests

# 3. Image finale
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system fumira
COPY --from=back /app/target/fumira.jar app.jar
USER fumira
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=60 -XX:+UseSerialGC -Dfile.encoding=UTF-8"
EXPOSE 8080
CMD ["java", "-jar", "app.jar"]
