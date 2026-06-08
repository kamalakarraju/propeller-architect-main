FROM node:20-alpine AS frontend
WORKDIR /src
COPY frontend/package.json frontend/
RUN cd frontend && npm install
COPY frontend/ frontend/
COPY backend/src/main/resources/ backend/src/main/resources/
RUN cd frontend && npm run build

FROM maven:3.9-eclipse-temurin-11 AS build
WORKDIR /app
COPY backend/pom.xml .
COPY backend/src ./src
COPY --from=frontend /src/backend/src/main/resources/static ./src/main/resources/static
RUN mvn -q -DskipTests package

FROM eclipse-temurin:11-jre-alpine
WORKDIR /app
COPY --from=build /app/target/corporate-learning-tracker-0.1.0-SNAPSHOT.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java","-jar","app.jar","--spring.profiles.active=docker"]
