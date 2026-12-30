# Builds the React pages and the Spring Boot server into one image.
# The two build steps make files that run on any processor, so they always use the builder's own. Only the last step
# differs between Intel/AMD and ARM, and it runs no commands, so both images can be built on one computer.

# "-source" steps are also used by docker-compose.dev.yml, for changing the code.
FROM --platform=$BUILDPLATFORM node:22-alpine AS web-source
WORKDIR /web
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/ ./

FROM web-source AS web
RUN npm run build

FROM --platform=$BUILDPLATFORM maven:3.9-eclipse-temurin-21 AS server-source
WORKDIR /server
COPY backend/pom.xml ./
RUN mvn -q -B dependency:go-offline
COPY backend/src ./src

FROM server-source AS server
COPY --from=web /web/dist ./src/main/resources/static
RUN mvn -q -B package -DskipTests

FROM eclipse-temurin:21-jre-alpine
LABEL org.opencontainers.image.source="https://github.com/pycharm0422/maitra-automobiles"
COPY --from=server /server/target/store.jar /store.jar
# An ordinary user, not root.
USER 1000:1000
# Sized for a server with 512 MB of memory.
ENV JAVA_TOOL_OPTIONS="-Xmx200m -XX:MaxMetaspaceSize=140m -XX:ReservedCodeCacheSize=48m -Xss512k -XX:+UseSerialGC"
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=5s --start-period=90s CMD wget -q -O /dev/null "http://127.0.0.1:${PORT:-8080}/api/health" || exit 1
CMD ["java", "-jar", "/store.jar"]
