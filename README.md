# MarketNest

Spring Boot 4 e-commerce backend, built as a modular monolith.

## Modules

Each module is a package under `src/main/java/com/marketnest/`:

| Module | Responsibility |
|---|---|
| `identity` | Users, accounts, roles |
| `catalog` | Products and categories |
| `inventory` | Stock levels and reservations |
| `cart` | Shopping carts |
| `order` | Orders and order items |
| `payment` | Payments |
| `shipping` | Shipments and tracking |
| `review` | Product reviews |
| `notification` | Emails and other notifications |

## Requirements

- **JDK 25 (LTS).** Maven uses `JAVA_HOME`, so it must point at JDK 25. Check with `./mvnw -v`.
  With Homebrew:
  ```bash
  brew install openjdk@25
  export JAVA_HOME=/opt/homebrew/opt/openjdk@25/libexec/openjdk.jdk/Contents/Home
  ```
- **Docker**, to run PostgreSQL and Redis.
- You don't need to install Maven; use the `./mvnw` wrapper.

## Running the app

1. Start PostgreSQL (port 5433) and Redis (port 6378):
   ```bash
   docker compose up -d
   ```
   If the containers fail to start, another program is probably using one of those ports.

2. Start the app:
   ```bash
   DB_PASSWORD=postgres ./mvnw spring-boot:run
   ```
   The app runs at http://localhost:8080. On startup, Liquibase applies any new changelogs in
   `src/main/resources/db/changelog/changes/`.

3. Stop the containers when you're done:
   ```bash
   docker compose down        # keeps the data
   docker compose down -v     # also deletes the database
   ```

## Database migrations

You write JPA entities, and Liquibase writes the migration files for you. You never write SQL or
changelog YAML by hand.

### Workflow

1. Write or change an entity, for example `catalog/Vendor.java`:
   ```java
   @Entity
   public class Vendor {
       @Id @GeneratedValue(strategy = GenerationType.UUID)
       private UUID id;
       private String name;
       private String contactEmail;
   }
   ```

2. With the database running, generate the migration:
   ```bash
   ./mvnw clean compile liquibase:diff -Dmigration.name=create_vendor
   ```
   This writes `src/main/resources/db/changelog/changes/<timestamp>_create_vendor.yaml`
   containing only what changed: a `createTable` for a new entity, an `addColumn` for a new field,
   and so on. If nothing changed, no file is created.

3. Look over the generated file.

4. Start the app. Liquibase applies the file and the database now matches your entities.

5. Commit the entity and the generated file together.

### Rules

- **Apply each migration before generating the next one.** The command compares your entities with
  the current database. If you generate twice without starting the app in between, the second file
  repeats the first one's changes.
- **Always include `clean`.** Without it, the compiled class of a deleted entity can stay in
  `target/` and still appear in the diff.
- **Check renames by hand.** Renaming a field shows up as "drop the old column, add a new column",
  which deletes that column's data. Replace those two changes with a `renameColumn` in the
  generated file.
- **Never edit a migration once it has been applied** to a shared or production database. Make a
  new one instead.
- Hibernate runs with `ddl-auto=validate`: it never changes the schema itself, and the app won't
  start if an entity doesn't match the database. If that happens, you probably forgot to generate
  a migration.

### Using a different database

The diff connects to `jdbc:postgresql://localhost:5433/marketnest_db` as `postgres`/`postgres` by
default. To use another database, override any of these:

```bash
./mvnw clean compile liquibase:diff \
  -Dmigration.name=create_vendor \
  -Dmigration.db.url=jdbc:postgresql://localhost:5433/marketnest_db \
  -Dmigration.db.username=postgres \
  -Dmigration.db.password=secret
```

## Configuration

These settings are read from environment variables (see `src/main/resources/application.properties`):

| Variable | Default | Purpose |
|---|---|---|
| `DB_USERNAME` | `postgres` | Database user |
| `DB_PASSWORD` | none, so it must be set | Database password |
| `ADMIN_EMAIL` | none | Email of the first admin, created on startup while there are no staff users |
| `ADMIN_PASSWORD` | none | Password of the first admin |

## Tests

```bash
./mvnw test
```

Tests that need a database start their own PostgreSQL with Testcontainers, so Docker must be
running, but you don't need `docker compose up`.
