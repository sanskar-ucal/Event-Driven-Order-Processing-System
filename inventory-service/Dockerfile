FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /app

COPY common /app/common
RUN cd /app/common && mvn clean install -DskipTests

COPY inventory-service/pom.xml /app/inventory-service/pom.xml
WORKDIR /app/inventory-service
RUN mvn dependency:go-offline -B

COPY inventory-service/src /app/inventory-service/src
RUN mvn clean package -DskipTests

FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

COPY --from=build /app/inventory-service/target/*.jar app.jar

EXPOSE 8083

ENTRYPOINT ["java", "-jar", "app.jar"]
