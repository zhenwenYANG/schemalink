# Multi-stage Dockerfile for Chat2DB Full Stack Deployment
# Stage 1: Build Frontend
FROM node:20-alpine AS frontend-builder

WORKDIR /frontend

# Copy frontend source code
COPY chat2db-client/ ./

# Install dependencies and build frontend for production
RUN yarn install --frozen-lockfile && \
    UMI_ENV=prod yarn build:web:prod --app_port=10821

# Stage 2: Final Runtime Image
FROM eclipse-temurin:17-alpine

WORKDIR /app

# Install curl for health checks
RUN apk add --no-cache curl

# Copy existing backend JAR file (already built)
COPY chat2db-server/chat2db-server-start/target/chat2db-server-start.jar app.jar

# Copy frontend build to backend static resources
COPY --from=frontend-builder /frontend/dist /app/static/front/

# Create thymeleaf template directory
RUN mkdir -p /app/thymeleaf

# Create a proper index.html template
# Copy the generated index.html as template
COPY --from=frontend-builder /frontend/dist/index.html /app/thymeleaf/index.html

# Expose port 10821
EXPOSE 10821

# Add health check
HEALTHCHECK --interval=30s --timeout=3s --start-period=60s --retries=3 \
  CMD curl -f http://localhost:10821/schemalink/api/system || exit 1

# Run the application
ENTRYPOINT ["java", \
    "-Dspring.profiles.active=release", \
    "-Dspring.web.resources.static-locations=file:/app/static/", \
    "-Dspring.thymeleaf.prefix=file:/app/thymeleaf/", \
    "-Djava.net.preferIPv4Stack=true", \
    "-Dfile.encoding=UTF-8", \
    "-Dserver.compression.enabled=false", \
    "-Dserver.servlet.context-path=/schemalink", \
    "-jar", "app.jar"]
