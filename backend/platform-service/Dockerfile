FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY backend backend
COPY database database
RUN mvn -f backend/pom.xml -pl platform-service -am -DskipTests package

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S -G app -u 10001 app
WORKDIR /app
COPY --from=build /workspace/backend/platform-service/target/platform-service-*.jar app.jar
USER 10001
EXPOSE 8082
HEALTHCHECK --interval=30s --timeout=5s --retries=5 CMD wget -q -O - http://127.0.0.1:8082/actuator/health/liveness || exit 1
ENTRYPOINT ["java","-XX:MaxRAMPercentage=75","-jar","/app/app.jar"]
