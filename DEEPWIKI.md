# Library Demo Workspace - DeepWiki Documentation

[![CircleCI](https://circleci.com/gh/ddd-by-examples/library.svg?style=svg)](https://circleci.com/gh/ddd-by-examples/library)
[![Code Coverage](https://codecov.io/gh/ddd-by-examples/library/branch/master/graph/badge.svg)](https://codecov.io/gh/ddd-by-examples/library)

## Table of Contents

1. [Overview](#overview)
2. [Domain Description](#domain-description)
3. [Architecture](#architecture)
4. [Bounded Contexts](#bounded-contexts)
5. [Project Structure](#project-structure)
6. [Domain Model](#domain-model)
7. [Technical Implementation](#technical-implementation)
8. [Development Setup](#development-setup)
9. [Testing Strategy](#testing-strategy)
10. [Deployment](#deployment)
11. [References](#references)

## Overview

The Library Demo Workspace is a comprehensive Domain-Driven Design (DDD) example project that implements a library management system. This project demonstrates advanced software engineering practices including:

- **Domain-Driven Design (DDD)** with bounded contexts and aggregates
- **Hexagonal Architecture** for clean separation of concerns
- **Event-Driven Architecture** with domain events
- **Functional Programming** concepts using Vavr library
- **Behavior-Driven Development (BDD)** with comprehensive testing
- **Event Storming** for domain discovery and modeling

The system manages library operations including book cataloging, patron management, book holds, checkouts, and returns with complex business rules and policies.

## Domain Description

A public library allows patrons to place books on hold at its various library branches. The system handles two main business areas:

### Core Business Rules

- **Available books** can be placed on hold by only one patron at any given time
- **Books** are either circulating or restricted, and can have retrieval or usage fees
- **Restricted books** can only be held by researcher patrons
- **Regular patrons** are limited to five holds at any given moment
- **Researcher patrons** are allowed unlimited holds
- **Open-ended holds** are active until checkout (only for researcher patrons)
- **Closed-ended holds** expire after a fixed number of days if not completed
- **Patrons** with more than two overdue checkouts at a branch get rejections for new holds at that branch
- **Books** can be checked out for up to 60 days

### Business Processes

1. **Book Cataloging**: Adding books and instances to the library catalog
2. **Hold Management**: Placing, canceling, and expiring book holds
3. **Checkout Process**: Checking out held books to patrons
4. **Return Process**: Returning books and handling overdue items
5. **Daily Operations**: Processing expired holds and overdue checkouts

## Architecture

The system implements a **modular monolith** architecture with clear bounded context separation, designed to be easily extractable into microservices.

### Architectural Patterns

- **Hexagonal Architecture**: Clean separation between domain, application, and infrastructure layers
- **CQRS**: Separate read and write models for complex queries
- **Event-Driven Architecture**: Aggregates communicate through domain events
- **Functional Programming**: Immutable objects and pure functions where possible

### Architecture Diagram

```
┌─────────────────────────────────────────────────────────────┐
│                    Library Application                      │
├─────────────────────────────────────────────────────────────┤
│  ┌─────────────────┐           ┌─────────────────────────┐  │
│  │   Catalogue     │           │       Lending           │  │
│  │   Context       │           │       Context           │  │
│  │   (CRUD)        │           │   (Hexagonal Arch)     │  │
│  │                 │           │                         │  │
│  │ - Book          │           │ - Book (Aggregate)      │  │
│  │ - BookInstance  │           │ - Patron (Aggregate)    │  │
│  │ - ISBN          │           │ - LibraryBranch         │  │
│  └─────────────────┘           │ - DailySheet            │  │
│                                │ - PatronProfile         │  │
│                                └─────────────────────────┘  │
├─────────────────────────────────────────────────────────────┤
│                    Infrastructure Layer                     │
│  - Spring Boot                                             │
│  - Spring Data JDBC                                        │
│  - H2 Database                                             │
│  - Micrometer/Prometheus                                   │
└─────────────────────────────────────────────────────────────┘
```

## Bounded Contexts

### 1. Catalogue Context

**Responsibility**: Managing the library's book catalog and instances

**Architecture**: Simple CRUD operations
- **Entities**: Book, BookInstance, ISBN
- **Operations**: Add book, add book instance, catalog management
- **Complexity**: Low - straightforward data management

### 2. Lending Context

**Responsibility**: Core library lending operations

**Architecture**: Hexagonal with rich domain model
- **Aggregates**: Patron, Book (AvailableBook, BookOnHold, CheckedOutBook)
- **Value Objects**: PatronId, BookId, HoldDuration, LibraryBranch
- **Domain Services**: Hold policies, checkout policies
- **Read Models**: DailySheet, PatronProfile
- **Complexity**: High - complex business rules and workflows

## Project Structure

```
src/
├── main/java/io/pillopl/library/
│   ├── LibraryApplication.java              # Main Spring Boot application
│   ├── catalogue/                           # Catalogue bounded context
│   │   ├── Book.java                        # Book entity
│   │   ├── BookInstance.java                # Book instance entity
│   │   ├── Catalogue.java                   # Main catalogue service
│   │   └── CatalogueConfiguration.java      # Spring configuration
│   ├── lending/                             # Lending bounded context
│   │   ├── book/                            # Book aggregate
│   │   │   ├── model/                       # Domain model
│   │   │   │   ├── AvailableBook.java       # Available book state
│   │   │   │   ├── BookOnHold.java          # Book on hold state
│   │   │   │   └── CheckedOutBook.java      # Checked out book state
│   │   │   ├── application/                 # Application services
│   │   │   └── infrastructure/              # Infrastructure adapters
│   │   ├── patron/                          # Patron aggregate
│   │   │   ├── model/                       # Domain model
│   │   │   │   ├── Patron.java              # Patron aggregate root
│   │   │   │   ├── PatronType.java          # Regular/Researcher types
│   │   │   │   └── Hold.java                # Hold value object
│   │   │   ├── application/                 # Application services
│   │   │   └── infrastructure/              # Infrastructure adapters
│   │   ├── dailysheet/                      # Daily operations read model
│   │   ├── librarybranch/                   # Library branch context
│   │   └── patronprofile/                   # Patron profile read model
│   └── commons/                             # Shared components
│       ├── aggregates/                      # Base aggregate classes
│       ├── commands/                        # Command interfaces
│       └── events/                          # Domain events
├── test/groovy/                             # Unit tests (Spock)
└── integration-test/groovy/                 # Integration tests
```

## Domain Model

### Core Aggregates

#### Patron Aggregate
```java
public class Patron {
    // Core business methods
    Either<BookHoldFailed, BookPlacedOnHoldEvents> placeOnHold(AvailableBook book);
    Either<BookHoldCancelingFailed, BookHoldCanceled> cancelHold(BookOnHold book);
    Either<BookCheckoutFailed, BookCheckedOut> checkOut(BookOnHold book);
}
```

**Responsibilities**:
- Enforce patron-specific business rules (hold limits, patron type restrictions)
- Manage patron holds and checkouts
- Apply hold policies (overdue checkouts, maximum holds)

#### Book Aggregate
```java
// Type-safe state modeling
public abstract class Book {
    // State transitions handled by specific implementations
}

public class AvailableBook extends Book {
    BookPlacedOnHold handle(BookPlacedOnHold event);
}

public class BookOnHold extends Book {
    AvailableBook handle(BookHoldCanceled event);
    CheckedOutBook handle(BookCheckedOut event);
}
```

**Responsibilities**:
- Model book states and transitions
- React to patron-initiated events
- Maintain book availability and restrictions

### Domain Events

Key events that drive the system:
- `BookPlacedOnHold` - When a patron places a book on hold
- `BookHoldCanceled` - When a hold is canceled
- `BookCheckedOut` - When a book is checked out
- `BookReturned` - When a book is returned
- `BookHoldExpired` - When a hold expires
- `MaximumNumberOfHoldsReached` - When patron reaches hold limit

### Business Policies

The system implements business rules as composable policies:

```java
PlacingOnHoldPolicy onlyResearcherPatronsCanHoldRestrictedBooksPolicy = 
    (AvailableBook toHold, Patron patron, HoldDuration holdDuration) -> {
        if (toHold.isRestricted() && patron.isRegular()) {
            return left(Rejection.withReason("Regular patrons cannot hold restricted books"));
        }
        return right(new Allowance());
    };
```

## Technical Implementation

### Technology Stack

- **Java 11** - Programming language
- **Spring Boot 2.2** - Application framework
- **Spring Data JDBC** - Data access (no JPA/Hibernate)
- **Vavr** - Functional programming library
- **H2 Database** - In-memory database
- **Spock/Groovy** - Testing framework
- **ArchUnit** - Architecture testing
- **Micrometer/Prometheus** - Metrics and monitoring

### Key Technical Decisions

#### No ORM
The project deliberately avoids JPA/Hibernate in favor of:
- **Spring Data JDBC** for simple cases
- **Plain JDBC with JdbcTemplate** for complex queries
- **Better control** over SQL and object-relational mapping
- **Reduced complexity** for the domain model size

#### Functional Programming Approach
- **Immutable objects** using Lombok's `@Value`
- **Pure functions** for domain operations
- **Monads** (Option, Either, Try) for error handling
- **Pattern matching** for type-safe operations

#### Event-Driven Architecture
- **Domain events** for aggregate communication
- **Configurable consistency** (immediate vs eventual)
- **Event sourcing** capabilities for audit and replay

### Hexagonal Architecture Implementation

```
┌─────────────────────────────────────────────────────────┐
│                 Web/REST Layer                          │
├─────────────────────────────────────────────────────────┤
│                Application Layer                        │
│  - Command handlers                                     │
│  - Application services                                 │
│  - Event handlers                                       │
├─────────────────────────────────────────────────────────┤
│                  Domain Layer                           │
│  - Aggregates (Patron, Book)                          │
│  - Value Objects                                        │
│  - Domain Events                                        │
│  - Business Policies                                    │
├─────────────────────────────────────────────────────────┤
│               Infrastructure Layer                      │
│  - Database repositories                                │
│  - Event publishers                                     │
│  - External service adapters                           │
└─────────────────────────────────────────────────────────┘
```

## Development Setup

### Prerequisites
- Java 11
- Maven 3.6+
- Docker (optional)

### Quick Start

1. **Clone the repository**:
```bash
git clone https://github.com/ginawang1021/library_demo.git
cd library_demo
```

2. **Run the application**:
```bash
mvn spring-boot:run
```

3. **Access the application**:
- Application: http://localhost:8080
- Actuator endpoints: http://localhost:8080/actuator
- Prometheus metrics: http://localhost:8080/actuator/prometheus

### Build Options

**Build JAR package**:
```bash
mvn clean package
```

**Build with Docker**:
```bash
# Using pre-built JAR
docker build -t spring/library .

# Multi-stage build
docker build -t spring/library -f Dockerfile.build .

# Run container
docker run -ti --rm --name spring-library -p 8080:8080 spring/library
```

**Full monitoring stack**:
```bash
docker-compose up
```

This starts:
- Application (http://localhost:8080)
- Prometheus (http://localhost:9090)
- Grafana (http://localhost:3000)

### Development Configuration

The application supports multiple Spring profiles:
- `default` - Basic configuration
- `local` - Local development with sample data
- `test` - Test configuration

## Testing Strategy

### Testing Pyramid

1. **Unit Tests** (Spock/Groovy)
   - Domain model testing
   - Business rule validation
   - Policy testing

2. **Integration Tests**
   - Repository testing
   - Event handling
   - Cross-aggregate scenarios

3. **Architecture Tests** (ArchUnit)
   - Hexagonal architecture compliance
   - Dependency rules
   - Package structure validation

### BDD Testing Approach

Tests are written in a BDD style expressing domain stories:

```groovy
def 'should make book available when hold canceled'() {
    given:
        BookDSL bookOnHold = aCirculatingBook() with anyBookId() locatedIn anyBranch() placedOnHoldBy anyPatron()
    and:
        PatronEvent.BookHoldCanceled bookHoldCanceledEvent = the bookOnHold isCancelledBy anyPatron()

    when:
        AvailableBook availableBook = the bookOnHold reactsTo bookHoldCanceledEvent
    then:
        availableBook.bookId == bookOnHold.bookId
        availableBook.libraryBranch == bookOnHold.libraryBranchId
        availableBook.version == bookOnHold.version
}
```

### Domain-Specific Language (DSL)

The project includes a testing DSL that makes tests read like domain descriptions:
- `aCirculatingBook()` - Creates test book fixtures
- `placedOnHoldBy()` - Simulates hold placement
- `reactsTo()` - Tests event handling

## Deployment

### Production Monitoring

The application includes production-ready monitoring:

- **Micrometer metrics** exposed via Actuator
- **Prometheus integration** for metrics collection
- **Grafana dashboards** for visualization
- **Health checks** and application status

### Docker Deployment

Multiple deployment options:
- Single container deployment
- Docker Compose with monitoring stack
- Kubernetes-ready configuration

### Configuration Management

- **Spring profiles** for environment-specific configuration
- **Externalized configuration** via application.properties
- **Environment variables** support for containerized deployments

## Key Features Index

### Business Operations
- **Book Cataloging**: Add books and instances to catalog
- **Hold Management**: Place, cancel, and expire holds
- **Checkout Process**: Check out books to patrons
- **Return Handling**: Process returns and overdue items
- **Daily Operations**: Automated expiry and overdue processing

### Technical Features
- **Event-Driven Architecture**: Domain events for loose coupling
- **CQRS Implementation**: Separate read/write models
- **Functional Programming**: Immutable objects and pure functions
- **Type Safety**: Compile-time invariant checking
- **Monitoring**: Comprehensive metrics and health checks

### Quality Assurance
- **Architecture Testing**: ArchUnit rules for structure compliance
- **BDD Testing**: Behavior-driven test scenarios
- **Integration Testing**: End-to-end workflow validation
- **Code Coverage**: Comprehensive test coverage reporting

## References

### Documentation Files
- [README.md](README.md) - Main project documentation
- [Big Picture EventStorming](docs/big-picture.md) - Domain discovery process
- [Design Level EventStorming](docs/design-level.md) - Detailed domain modeling
- [Example Mapping](docs/example-mapping.md) - Business scenario examples
- [Local Development Setup](local-development-setup.md) - Development environment

### Key Source Files

#### Application Entry Point
- [LibraryApplication.java](src/main/java/io/pillopl/library/LibraryApplication.java) - Main Spring Boot application

#### Catalogue Context
- [Catalogue.java](src/main/java/io/pillopl/library/catalogue/Catalogue.java) - Catalogue service
- [Book.java](src/main/java/io/pillopl/library/catalogue/Book.java) - Catalogue book entity
- [CatalogueConfiguration.java](src/main/java/io/pillopl/library/catalogue/CatalogueConfiguration.java) - Spring configuration

#### Lending Context - Domain Model
- [Patron.java](src/main/java/io/pillopl/library/lending/patron/model/Patron.java) - Patron aggregate
- [AvailableBook.java](src/main/java/io/pillopl/library/lending/book/model/AvailableBook.java) - Available book state
- [BookOnHold.java](src/main/java/io/pillopl/library/lending/book/model/BookOnHold.java) - Book on hold state
- [CheckedOutBook.java](src/main/java/io/pillopl/library/lending/book/model/CheckedOutBook.java) - Checked out book state

#### Configuration Files
- [pom.xml](pom.xml) - Maven project configuration
- [docker-compose.yml](docker-compose.yml) - Multi-service deployment
- [Dockerfile](Dockerfile) - Container build configuration

### External References
1. [Introducing EventStorming](https://leanpub.com/introducing_eventstorming) by Alberto Brandolini
2. [Domain Modelling Made Functional](https://pragprog.com/book/swdddf/domain-modeling-made-functional) by Scott Wlaschin
3. [Software Architecture for Developers](https://softwarearchitecturefordevelopers.com) by Simon Brown
4. [Clean Architecture](https://www.amazon.com/Clean-Architecture-Craftsmans-Software-Structure/dp/0134494164) by Robert C. Martin
5. [Domain-Driven Design: Tackling Complexity in the Heart of Software](https://www.amazon.com/Domain-Driven-Design-Tackling-Complexity-Software/dp/0321125215) by Eric Evans

---

*This DeepWiki documentation provides a comprehensive overview of the Library Demo Workspace. For specific implementation details, refer to the source code and additional documentation files referenced throughout this document.*
