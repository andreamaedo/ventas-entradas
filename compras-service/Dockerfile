# Etapa 1: compila el proyecto con Maven
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -q -B clean package -DskipTests

# Etapa 2: imagen liviana solo con el .jar
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/compras-service.jar app.jar
EXPOSE 8082
# 20% de la memoria: en la misma EC2 corren 3 servicios Java y RabbitMQ
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=20", "-jar", "app.jar"]
