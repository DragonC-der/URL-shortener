# URL Shortener

A backend-focused URL shortener built with **Java 21, Spring Boot 3, PostgreSQL, and Docker**. The project goes beyond storing `{shortCode -> URL}` in a basic map by implementing Base62 code generation, a custom LRU cache, token-bucket rate limiting, URL expiry, click analytics, and a small browser UI.

![Java 21](https://img.shields.io/badge/Java-21-orange?logo=openjdk)
![Spring Boot 3](https://img.shields.io/badge/Spring%20Boot-3.3-brightgreen?logo=springboot)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-supported-blue?logo=postgresql)
![Docker](https://img.shields.io/badge/Docker-supported-2496ED?logo=docker)
![License](https://img.shields.io/badge/license-MIT-lightgrey)


The project goes beyond a basic `shortCode -> URL` map by implementing:

- Custom **Base62** short-code generation from database IDs
- Optional **custom aliases** with collision checking
- A hand-built **O(1) LRU cache** using `HashMap + doubly linked list`
- **Token-bucket rate limiting** per client IP
- URL **expiry** with `410 Gone` for expired links
- **Click analytics** with timestamp, referrer, client IP, and total clicks
- Scheduled cleanup of expired URLs
- Reuse of released auto-generated short codes
- PostgreSQL persistence with an H2 configuration for local testing
- Docker packaging
- A small browser UI for trying the service

> This is a portfolio-scale backend project. The cache and rate limiter are local to one application instance, and analytics writes are currently synchronous on the redirect path.

## Live Demo

[![Live Demo](https://img.shields.io/badge/Live%20Demo-Open%20App-blue?style=for-the-badge&logo=render)](https://url-shortener-43x2.onrender.com/)

[**💻 View Source on GitHub**](https://github.com/DragonC-der/URL-shortener)

## Architecture

```text
Client / Browser
       |
       +-------------------+--------------------+
       |                                        |
POST /api/shorten                         GET /{shortCode}
       |                                        |
       +--------------------+-------------------+
                            |
                  UrlShortenerController
                            |
           +----------------+----------------+
           |                |                |
   RateLimiterService  UrlShortenerService  AnalyticsService
           |                |                |
      TokenBucket       LRU Cache        ClickEventRepository
                            |
                       PostgreSQL
```

### Redirect path

```text
GET /{shortCode}
       |
       v
    LRU cache
     /     \
   hit     miss
   |         |
   |      PostgreSQL
   |         |
   +---------+
         |
    check expiry
         |
    record click
         |
      HTTP 302
```

The redirect lookup uses a cache-aside strategy: the application checks the in-memory LRU cache first, queries the database on a miss, and then caches the result.

## Short-Code Generation

For an automatically generated URL:

```text
Database ID -> Base62 -> short code

125 -> cb -> /cb
```

Because the code is derived from a unique database ID, auto-generated codes are collision-free by construction. Custom aliases are checked explicitly and protected by the database uniqueness constraint.

## LRU Cache

The cache is implemented manually with:

```text
HashMap<String, Node>
        +
Doubly Linked List
```

This provides average:

| Operation | Complexity |
|---|---:|
| Lookup | O(1) |
| Insert / Update | O(1) |
| Move to MRU | O(1) |
| Evict LRU | O(1) |

The current implementation is synchronized and local to one JVM instance. A distributed deployment would typically use Redis or another shared cache.

## Rate Limiting

Short-URL creation is protected using a **token bucket** per client IP.

Default configuration:

```text
Capacity:             10 tokens
Refill rate:          10 tokens / minute
```

When a bucket is empty, the API returns:

```text
429 Too Many Requests
```

The limiter state is stored in memory, so the limit is per application instance rather than globally distributed.

## URL Expiry and Code Reuse

Each mapping stores an optional expiry time. The redirect path checks expiry and returns `410 Gone` for an expired link.

A scheduled cleanup job removes expired mappings. Auto-generated codes released by cleanup are placed into a small reuse pool so they can be assigned again before creating a new database-ID-based code.

## Analytics

For each redirect, the application records:

- short-code / URL mapping
- click timestamp
- referrer
- client IP
- click count

Analytics are available through:

```text
GET /api/analytics/{shortCode}
```

Analytics writes currently happen synchronously during the redirect request. A higher-volume architecture could move click events to Kafka/RabbitMQ and process them asynchronously.

## REST API

### Create a short URL

```http
POST /api/shorten
Content-Type: application/json
```

Example:

```json
{
  "originalUrl": "https://example.com/a/very/long/path",
  "customAlias": "example",
  "expiresInDays": 30
}
```

Response:

```json
{
  "shortCode": "example",
  "shortUrl": "http://localhost:8080/example",
  "originalUrl": "https://example.com/a/very/long/path",
  "expiresAt": "..."
}
```

### Redirect

```http
GET /{shortCode}
```

Returns `302 Found` with the original URL in the `Location` header.

### Analytics

```http
GET /api/analytics/{shortCode}
```

Returns the URL metadata, total clicks, and recent click information.

## Validation and Error Handling

The API handles common failure cases explicitly:

| Case | Response |
|---|---|
| Unknown short code | `404 Not Found` |
| Expired URL | `410 Gone` |
| Duplicate custom alias | `409 Conflict` |
| Rate limit exceeded | `429 Too Many Requests` |
| Invalid request / malformed JSON | `400 Bad Request` |

## Automated Tests

The repository includes a focused JUnit 5 + Mockito test suite covering the main utilities, services, cache, rate limiter, token bucket, analytics, and expiry-cleanup behavior.

The current test suite contains **25 test cases with 0 failures**.

| Test Class | Test Method | What it checks |
|---|---|---|
| `LruCacheTest` | `get_returnsNull_whenKeyNotPresent` | Cache miss returns null |
| | `put_thenGet_returnsStoredValue` | Basic put/get works |
| | `eviction_removesLeastRecentlyUsed` | LRU entry is evicted when capacity is full |
| | `put_existingKey_updatesValueWithoutGrowingCache` | Re-inserting same key updates value, size stays same |
| | `invalidate_removesKey` | Invalidated key is gone from cache |
| `Base62EncoderTest` | `encode_zero_returnsFirstAlphabetChar` | `encode(0)` returns `"0"` |
| | `encode_62_returnsTwoDigitCode` | `encode(62)` returns `"10"` |
| | `roundTrip_decodeOfEncode_returnsOriginalId` | `decode(encode(id)) == id` |
| | `decode_throwsOnInvalidCharacter` | Invalid char throws exception |
| `TokenBucketTest` | `fullBucket_allowsUpToCapacityRequests` | Full bucket permits exactly capacity requests |
| | `emptyBucket_rejectsNextRequest` | Drained bucket rejects next request |
| | `afterWaiting_tokensRefill_andRequestAllowed` | Bucket refills over time |
| `UrlShortenerServiceTest` | `resolveOriginalUrl_cacheHit_neverCallsRepository` | Cache hit skips DB entirely |
| | `resolveOriginalUrl_unknownCode_throwsEntityNotFoundException` | Unknown code throws 404 |
| | `resolveOriginalUrl_expiredMapping_throwsGone` | Expired URL throws 410 Gone |
| | `createShortUrl_duplicateAlias_throwsConflict` | Duplicate alias throws 409, DB not written |
| `AnalyticsServiceTest` | `recordClick_savesOneClickEvent` | One click event saved per redirect |
| | `getAnalytics_returnsCorrectTotalClicks` | Returns correct total click count |
| | `getAnalytics_unknownCode_throwsEntityNotFoundException` | Unknown code throws 404 |
| `ExpiryCleanupServiceTest` | `purge_noExpiredUrls_doesNothing` | No-op when nothing expired |
| | `purge_autoGeneratedExpired_poolsCodeAndDeletesRow` | Auto code evicted from cache, added to pool, row deleted |
| | `purge_customAliasExpired_deletesButDoesNotPool` | Custom alias deleted but not pooled |
| `RateLimiterServiceTest` | `withinCapacity_requestsAllowed` | Requests within limit are allowed |
| | `beyondCapacity_requestRejected` | 4th request rejected on capacity-3 bucket |
| | `differentIps_haveIndependentBuckets` | One IP's usage doesn't affect another |

### Test database

`src/test/resources/application.yml` configures an **in-memory H2 database** so tests do not require a running PostgreSQL server.

Hibernate uses `create-drop`, keeping test data isolated from real application data.

### Run tests

From the repository root:

```bash
mvn test
```

## Running Locally

### Requirements

- Java 21
- Maven
- PostgreSQL, or the H2 profile

### H2 profile

The easiest local setup is the H2 profile:

```bash
git clone https://github.com/DragonC-der/URL-shortener.git
cd URL-shortener
mvn spring-boot:run -Dspring-boot.run.profiles=h2
```

Then open:

```text
http://localhost:8080
```

### PostgreSQL

Create a database named `urlshortener`, configure your credentials, and run:

```bash
mvn spring-boot:run
```

The application supports environment variables such as:

```text
DATABASE_URL
DB_USERNAME
DB_PASSWORD
APP_BASE_URL
PORT
```

Do not commit real credentials to GitHub.

## Docker

The repository includes a multi-stage Dockerfile.

```bash
docker build -t url-shortener .
```

Run with a reachable PostgreSQL instance:

```bash
docker run -p 8080:8080 \
  -e DATABASE_URL=jdbc:postgresql://host.docker.internal:5432/urlshortener \
  -e DB_USERNAME=postgres \
  -e DB_PASSWORD=postgres \
  -e APP_BASE_URL=http://localhost:8080 \
  url-shortener
```

## Project Structure

```text
url-shortener/
├── src/
│   ├── main/
│   │   ├── java/com/urlshortener/
│   │   │   ├── cache/
│   │   │   │   └── LruCache.java
│   │   │   ├── config/
│   │   │   │   └── CacheConfig.java
│   │   │   ├── controller/
│   │   │   │   └── UrlShortenerController.java
│   │   │   ├── dto/
│   │   │   │   ├── AnalyticsResponse.java
│   │   │   │   ├── ShortenRequest.java
│   │   │   │   └── ShortenResponse.java
│   │   │   ├── model/
│   │   │   │   ├── ClickEvent.java
│   │   │   │   ├── FreedCode.java
│   │   │   │   └── UrlMapping.java
│   │   │   ├── repository/
│   │   │   │   ├── ClickEventRepository.java
│   │   │   │   ├── FreedCodeRepository.java
│   │   │   │   └── UrlMappingRepository.java
│   │   │   ├── service/
│   │   │   │   ├── AnalyticsService.java
│   │   │   │   ├── ExpiryCleanupService.java
│   │   │   │   ├── RateLimiterService.java
│   │   │   │   └── UrlShortenerService.java
│   │   │   ├── util/
│   │   │   │   ├── Base62Encoder.java
│   │   │   │   └── TokenBucket.java
│   │   │   └── UrlShortenerApplication.java
│   │   └── resources/
│   │       ├── application.yml
│   │       ├── application-h2.yml
│   │       └── static/
│   │           └── index.html
│   └── test/
│       ├── java/com/urlshortener/
│       │   ├── cache/
│       │   ├── service/
│       │   └── util/
│       └── resources/
│           └── application.yml
├── Dockerfile
├── .dockerignore
├── pom.xml
└── README.md
```

## Limitations

This project is intentionally compact and is **not a distributed production URL-shortening service yet**.

Current limitations include:

- LRU cache is in-memory and per application instance
- Rate-limiter state is in-memory and per application instance
- Rate-limiter buckets are not currently evicted after inactivity
- Analytics persistence is synchronous on the redirect path
- No authentication or per-user URL ownership
- Client IPs are stored as received; real deployment would need a privacy/retention policy
- Database schema changes currently rely on JPA `ddl-auto: update` rather than migrations

## Possible Extensions

- Redis for distributed caching
- Redis/shared storage for distributed rate limiting
- Kafka/RabbitMQ for asynchronous analytics processing
- Authentication and per-user URL ownership
- Flyway/Liquibase database migrations
- Metrics and observability with Micrometer/Prometheus
- QR-code generation
- Bulk URL creation
- More integration/end-to-end tests

## What This Project Demonstrates

This project demonstrates practical backend engineering concepts including:

- REST API design
- Spring Boot controller/service/repository architecture
- JPA and relational persistence
- Base62 encoding
- Cache-aside caching
- Manual LRU implementation
- Token-bucket rate limiting
- URL expiry and scheduled cleanup
- Analytics/event recording
- Docker packaging
- Automated unit and controller-level tests
- Awareness of the limitations of in-memory state when scaling to multiple instances

The goal is to keep the implementation small enough to understand while still providing meaningful backend and system-design discussion points.
