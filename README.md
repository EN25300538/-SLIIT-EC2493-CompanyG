# Company G — Anonymous Student Feedback System

SLIIT Faculty of Engineering (`EC2493` Object Oriented Programming Project) — Java 17, Spring Boot 3.2.5, Thymeleaf, SQLite JDBC, OpenPDF, JFreeChart, Jakarta Mail, and JUnit 5 + JaCoCo.

## Default Staff Test Accounts (`seed.sql`)

Passwords are stored as salted, stretched SHA-256 hashes (10,000 iterations) in `users`. Students do **not** log in; they redeem single-use access codes.

| Role | Username | Password | Scope |
|---|---|---|---|
| `ADMIN` | `admin` | `Admin@2026` | Manage modules, LICs, semesters, sessions, questions, access codes |
| `DEAN` | `dean` | `Dean@2026` | Review pending reports, approve or reject with comments |
| `LIC` | `nimali` | `Lic@2026` | Read-only access to own approved reports (`Dr. Nimali Perera`) |

## Anonymity Design (Section 8)
- `access_codes` (`id, session_id, code, used`) and `responses` (`id` UUID, `session_id, submission_date` date-only) have **no** foreign key, shared ID, ordering correlation, or precise timestamp linking them.
- Minimum-response threshold (`feedback.analysis.min-responses=5` in `application.properties`) prevents report generation when fewer than 5 responses are recorded.

## Build & Test

```bash
mvn verify
```

`mvn verify` compiles the project with Java 17, executes all JUnit 5 unit and integration tests, generates the JaCoCo coverage report (`target/site/jacoco/index.html`), and enforces a minimum 60% line coverage threshold.
