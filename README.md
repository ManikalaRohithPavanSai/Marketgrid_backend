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
POST /api/offers
GET /api/offers/my
GET /api/offers/vendor
PUT /api/offers/{offerId}/decision
POST /api/orders
GET /api/orders/my
GET /api/orders/{id}
POST /api/payments
GET /api/payments/my
GET /api/payments/{id}

## Account access

Public registration always creates a `CUSTOMER`. A trusted deployment operator must provision the first `ADMIN` account before exposing the gateway; public registration cannot create administrator accounts, and administrators cannot change their own role. Administrators can assign `CUSTOMER`, `VENDOR`, or `ADMIN` access to existing accounts. Vendor assignments require a store ID.

- Customers can browse the catalog and access only their own orders and payment records.
- Vendors can manage products assigned to their store; product ownership is checked by the backend.
- Administrators can manage stores, inventory, users, orders, and payment records.

The user service returns safe account details without password hashes. A role change is included in newly issued JWTs, so affected accounts must sign in again to receive their updated access. Existing JWTs remain valid until expiration.

Order and payment reads are owner-scoped. Payment records start as `PENDING` and must match an accessible order's total. No payment provider is integrated yet; payment status is not proof of an actual bank or card settlement.

Order Service uses OpenFeign to Product Service to validate and reserve vendor-specific stock.

## Bargain offers

Customers can submit one pending below-list-price offer per product. The product's vendor can accept or decline offers for their store. An accepted offer can be redeemed once by its customer; the order service validates it with Product Service and uses the accepted amount as the order price.

This is designed for an academic/demo environment; production would normally use database-per-service and a Saga/outbox pattern.
