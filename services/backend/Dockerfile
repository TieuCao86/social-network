# ---------- Stage 1: build bằng JDK + Maven wrapper ----------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# Copy file cấu hình trước để Docker cache lớp tải thư viện (chỉ tải lại khi pom.xml đổi)
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw -q -B dependency:go-offline

COPY src src
RUN ./mvnw -q -B package -DskipTests && cp target/*.jar app.jar

# ---------- Stage 2: chỉ JRE để chạy (image nhẹ hơn nhiều) ----------
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Chạy bằng user thường, không phải root
RUN addgroup -S app && adduser -S app -G app \
    && mkdir -p /app/uploads && chown -R app:app /app

COPY --from=build /app/app.jar app.jar
USER app

EXPOSE 8080
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]