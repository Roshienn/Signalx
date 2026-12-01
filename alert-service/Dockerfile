FROM eclipse-temurin:25-jdk AS build

WORKDIR /workspace

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw

COPY src/ src/
RUN ./mvnw --batch-mode -DskipTests package

FROM eclipse-temurin:25-jre AS runtime

WORKDIR /app
COPY --from=build --chown=10001:10001 /workspace/target/alert-service-*.jar /app/alert-service.jar

USER 10001:10001
EXPOSE 8082

ENTRYPOINT ["java", "-jar", "/app/alert-service.jar"]
