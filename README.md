# MarketGrid Commerce Backend
Java 21 + Spring Boot + Eureka + API Gateway + JWT + PostgreSQL + OpenFeign.

Services:
- discovery-server: 8761
- api-gateway: 8080
- user-service: 8081
- vendor-service: 8082
- product-service: 8083
- order-service: 8084
- payment-service: 8085

PostgreSQL:
CREATE DATABASE marketgrid;
Default username: postgres
Default password used by project: postgres. If yours is different, edit each service application.properties or set POSTGRES_PASSWORD.

Import in STS as Existing Maven Project. Run Eureka first, then the business services, then gateway.

Main gateway APIs:
POST /api/users/register
POST /api/users/login
GET/POST /api/vendors
GET/POST /api/products
GET /api/products/vendor/{vendorId}
POST /api/orders
GET /api/orders/my
GET /api/orders/{id}
POST /api/payments
GET /api/payments/my
GET /api/payments/{id}

JWT is shared across services. Vendor/product access is scoped by vendorId where applicable. Order Service uses OpenFeign to Product Service to validate and reserve vendor-specific stock.

This is designed for an academic/demo environment; production would normally use database-per-service and a Saga/outbox pattern.
