FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /app

COPY common /app/common
RUN cd /app/common && mvn clean install -DskipTests

COPY order-service/pom.xml /app/order-service/pom.xml
WORKDIR /app/order-service
RUN mvn dependency:go-offline -B

COPY order-service/src /app/order-service/src
RUN mvn clean package -DskipTests

FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

COPY --from=build /app/order-service/target/*.jar app.jar

EXPOSE 8081

ENTRYPOINT ["java", "-jar", "app.jar"]
