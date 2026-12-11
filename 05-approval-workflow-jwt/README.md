# Approval Workflow REST API — HttpOnly Cookie + CSRF

Complete Spring Boot 3.5.7 (Java 21) REST API with MongoDB (`users` and `requests` collections), JWT stored in an `HttpOnly` cookie (`accessToken`), and CSRF protection via `XSRF-TOKEN` cookie + `X-XSRF-TOKEN` header.

## Quick Start
1. Start MongoDB (`docker compose up -d` or connect to MongoDB Atlas via `MONGODB_URI`).
2. Import sample data:
   ```bash
   mongoimport --uri="mongodb://localhost:27017/approval_flow_db" --collection=users    --jsonArray --file=sample-data/users.json
   mongoimport --uri="mongodb://localhost:27017/approval_flow_db" --collection=requests --jsonArray --file=sample-data/requests.json
   ```
3. Run the application:
   ```bash
   mvn spring-boot:run
   ```
4. Open Swagger UI at `http://localhost:8080/swagger-ui/index.html`.
   All 7 seeded users use password `Password@123`.
