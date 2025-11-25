# Distributed Coupon Redemption Service

A distributed coupon redemption service for e-commerce platforms, built with Spring Boot 3, Java 17, and following Domain-Driven Design (DDD) principles.

## Features

- **Coupon Redemption**: Process coupon redemption requests with multi-layer validation
- **Inventory Management**: Real-time inventory deduction with pre-occupation mechanism
- **Distributed Lock**: Redis-based distributed lock to prevent duplicate redemption and overselling
- **Asynchronous Processing**: RabbitMQ-based message queue for decoupled post-redemption operations
- **Transaction Management**: Spring @Transactional for local transaction consistency
- **RESTful API**:对外提供 RESTful API 接口

## Tech Stack

- **Spring Boot 3**: Main framework
- **Java 17**: Programming language
- **MySQL**: Database for coupon, order, and inventory data
- **Redis**: Distributed lock and caching
- **RabbitMQ**: Message queue for asynchronous processing
- **Spring Data JPA**: ORM for database operations
- **Lombok**: Code simplification
- **JUnit 5 + Mockito**: Unit testing

## Project Structure

```
├── src
│   ├── main
│   │   ├── java
│   │   │   └── com
│   │   │       └── example
│   │   │           └── coupon
│   │   │               ├── application
│   │   │               │   └── service
│   │   │               │       ├── CouponRedemptionServiceImpl.java
│   │   │               │       └── InventoryServiceImpl.java
│   │   │               ├── domain
│   │   │               │   ├── entity
│   │   │               │   │   ├── Coupon.java
│   │   │               │   │   ├── Order.java
│   │   │               │   │   ├── OrderItem.java
│   │   │               │   │   ├── Inventory.java
│   │   │               │   │   └── User.java
│   │   │               │   ├── exception
│   │   │               │   │   └── CouponRedemptionException.java
│   │   │               │   ├── dto
│   │   │               │   │   ├── RedeemCouponRequest.java
│   │   │               │   │   ├── RedeemCouponResponse.java
│   │   │               │   │   └── InventoryDeductionRequest.java
│   │   │               │   └── service
│   │   │               │       ├── CouponRedemptionService.java
│   │   │               │       └── InventoryService.java
│   │   │               ├── infrastructure
│   │   │               │   ├── lock
│   │   │               │   │   └── RedisDistributedLock.java
│   │   │               │   ├── mq
│   │   │               │   │   ├── RabbitMQConfig.java
│   │   │               │   │   ├── CouponRedemptionProducer.java
│   │   │               │   │   └── RedemptionSuccessMessage.java
│   │   │               │   └── repository
│   │   │               │       ├── CouponRepository.java
│   │   │               │       ├── OrderRepository.java
│   │   │               │       ├── InventoryRepository.java
│   │   │               │       └── UserRepository.java
│   │   │               ├── interface
│   │   │               │   └── rest
│   │   │               │       └── CouponRedemptionController.java
│   │   │               └── DistributedCouponServiceApplication.java
│   │   └── resources
│   │       └── application.yml
│   └── test
│       └── java
│           └── com
│               └── example
│                   └── coupon
│                       ├── application
│                       │   └── service
│                       │       ├── CouponRedemptionServiceImplTest.java
│                       │       └── InventoryServiceImplTest.java
│                       └── interface
│                           └── rest
│                               └── CouponRedemptionControllerTest.java
├── pom.xml
└── README.md
```

## Installation

1. **Clone the repository**
   ```bash
   git clone https://github.com/yourusername/distributed-coupon-service.git
   cd distributed-coupon-service
   ```

2. **Install dependencies**
   ```bash
   mvn install
   ```

3. **Configure the application**
   - Update `src/main/resources/application.yml` with your database, Redis, and RabbitMQ configurations

4. **Start the service**
   ```bash
   mvn spring-boot:run
   ```

## API Documentation

### Redeem Coupon

**Endpoint**: `POST /api/coupon/redeem`

**Request Body**:
```json
{
  "userId": 1,
  "couponCode": "TEST_COUPON_001",
  "orderNo": "ORDER_001",
  "totalAmount": 100.00,
  "orderItems": [
    {
      "productId": 1,
      "categoryId": 1,
      "quantity": 1,
      "unitPrice": 100.00
    }
  ]
}
```

**Response**:
```json
{
  "success": true,
  "message": "Coupon redemption successful",
  "errorCode": null,
  "couponId": 1,
  "discountAmount": 10.00,
  "finalAmount": 90.00,
  "orderNo": "ORDER_001"
}
```

## Testing

### Run unit tests

```bash
mvn test
```

### Run integration tests

```bash
mvn verify
```

## License

MIT
