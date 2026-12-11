# Build stage
FROM eclipse-temurin:17-jdk-alpine AS build
WORKDIR /app
COPY src ./src
RUN mkdir -p out && find src/main/java -name "*.java" > sources.txt && javac -d out @sources.txt

# Runtime stage
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/out ./out
RUN mkdir -p /app/data

ENV PORT=8080
ENV DATA_DIR=/app/data

EXPOSE 8080
CMD ["java", "-cp", "out", "com.medivault.Main"]
