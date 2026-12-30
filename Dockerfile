# Builds the React pages and the Spring Boot server into one image.
FROM node:22-alpine AS web
WORKDIR /web
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/ ./
RUN npm run build

FROM maven:3.9-eclipse-temurin-21 AS server
WORKDIR /server
COPY backend/pom.xml ./
RUN mvn -q -B dependency:go-offline
COPY backend/src ./src
COPY --from=web /web/dist ./src/main/resources/static
RUN mvn -q -B package -DskipTests

FROM eclipse-temurin:21-jre-alpine
RUN adduser -D store
USER store
COPY --from=server /server/target/store.jar /store.jar
# Sized for a server with 512 MB of memory.
ENV JAVA_TOOL_OPTIONS="-Xmx200m -XX:MaxMetaspaceSize=140m -XX:ReservedCodeCacheSize=48m -Xss512k -XX:+UseSerialGC"
EXPOSE 8080
CMD ["java", "-jar", "/store.jar"]
