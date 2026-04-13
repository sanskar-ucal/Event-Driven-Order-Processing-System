FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /app

COPY common /app/common
RUN cd /app/common && mvn clean install -DskipTests

COPY payment-service/pom.xml /app/payment-service/pom.xml
WORKDIR /app/payment-service
RUN mvn dependency:go-offline -B

COPY payment-service/src /app/payment-service/src
RUN mvn clean package -DskipTests

FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

COPY --from=build /app/payment-service/target/*.jar app.jar

EXPOSE 8082

ENTRYPOINT ["java", "-jar", "app.jar"]
