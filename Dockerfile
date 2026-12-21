FROM maven:3.9-eclipse-temurin-21 AS api
WORKDIR /api
COPY pom.xml ./
RUN mvn -B -q dependency:go-offline
COPY src src
# Os testes usam Testcontainers e rodam fora da imagem (mvn test).
RUN mvn -B -q -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=api /api/target/*.jar app.jar
USER 1000
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
