# Home Repair Service Hub

Spring Boot Lab 02. A REST API with two persisted modules: customer profiles and the repair requests that belong to them.

Built with Java 17, Spring Boot 4.1.2, Spring Data JPA and PostgreSQL. All sample data is fictional.

## Setup

You need JDK 17 or later and a running PostgreSQL server. Maven is not required, because the project includes the Maven wrapper.

1. Create the database:

   ```bash
   createdb home_repair_service_hub
   ```

2. Set the connection details if the defaults do not fit your machine:

   | Variable | Default |
   |---|---|
   | `DB_URL` | `jdbc:postgresql://localhost:5432/home_repair_service_hub` |
   | `DB_USERNAME` | your operating system user name |
   | `DB_PASSWORD` | empty |
   | `PORT` | `8080` |

   ```bash
   export DB_USERNAME=postgres
   export DB_PASSWORD=your-password
   ```

3. Start the application:

   ```bash
   ./mvnw spring-boot:run
   ```

Hibernate creates the tables on first start and keeps the data on later starts (`ddl-auto=update`).

Run the tests with `./mvnw test`. They use an in-memory H2 database, so they do not need PostgreSQL.

## Endpoints

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/profiles` | Create a profile |
| GET | `/api/profiles` | List profiles |
| GET | `/api/profiles/{id}` | Get one profile |
| PUT | `/api/profiles/{id}` | Replace a profile |
| PATCH | `/api/profiles/{id}` | Change some fields |
| GET | `/api/profiles/search?tag=` | Find profiles by tag |
| POST | `/api/listings` | Create a repair request |
| GET | `/api/listings` | List repair requests |
| GET | `/api/listings/{id}` | Get one repair request |
| PUT | `/api/listings/{id}` | Replace a repair request |
| PATCH | `/api/listings/{id}` | Change some fields |
| GET | `/api/listings/search?tag=` | Find repair requests by tag |
| GET | `/api/listings/by-owner/{ownerId}` | List one customer's repair requests |

| Status | Meaning |
|---|---|
| 200 | Successful read or update. No matches gives `[]`. |
| 201 | Record created |
| 400 | Invalid or missing input |
| 404 | The record or owner does not exist |
| 409 | Another profile uses the contact email |

### Example

```bash
curl -X POST localhost:8080/api/profiles -H 'Content-Type: application/json' -d '{
  "name": "Sam Patel",
  "email": "sam@example.test",
  "description": "Customer in North District",
  "tags": ["north-district"]
}'

# Use the id from the first response as ownerId.
curl -X POST localhost:8080/api/listings -H 'Content-Type: application/json' -d '{
  "title": "Leaking kitchen tap",
  "description": "Kitchen tap leaks at the base",
  "tags": ["plumbing"],
  "ownerId": 1
}'

curl 'localhost:8080/api/profiles/search?tag=North-District'
curl 'localhost:8080/api/listings/search?tag=PLUMBING'
curl localhost:8080/api/listings/by-owner/1

curl -X PATCH localhost:8080/api/listings/1 -H 'Content-Type: application/json' \
  -d '{"title": "Leaking tap"}'
```

## DTO decisions

- **Separate DTOs.** Each resource has its own create, replace, patch and response record. Controllers never accept or return entities.
- **IDs.** Request DTOs have no `id` field. The database generates it, and an `id` sent in a body is ignored.
- **Owner.** Requests and responses use `ownerId`, not a nested profile. PUT and PATCH can move a repair request to another existing profile.
- **PUT** requires every editable field. A missing field gives 400.
- **PATCH** changes only the supplied fields. An explicit `null` is treated the same as a missing field, so the stored value stays. No field may be empty in this model, so `null` is never needed to clear one. Blank text and an empty tag list give 400.
- **Emails** are stored in lower case. The unique constraint therefore ignores case, even when two requests arrive together.
- **Tags** are trimmed, and repeats that differ only by case are stored once. At least one tag is required. Search ignores case and matches the complete tag, so `plumb` does not find `plumbing`.

## Verification

Results from 24 December 2026:

| Check | Result |
|---|---|
| `./mvnw test` (H2) | 18 tests passed |
| Postman collection against PostgreSQL | 24 requests, 42 assertions, all passed |
| Restart | Both list endpoints returned identical data before and after |
| 10 simultaneous creates with one email | One 201, nine 409 |

The tests cover the sample walkthrough, exact response fields, PUT, PATCH with one field and with `null`, mixed-case search, empty results, invalid input, missing records, unknown owners and duplicate emails.

To repeat the API checks, import [the Postman collection](postman/home-repair-service-hub.postman_collection.json) and run it from top to bottom. It creates a new email on each run, so it can be run again.

## Scope

Provider accounts, quotes, booking, private addresses, job tracking, authentication, pagination and a global error handler are outside Lab 02.
