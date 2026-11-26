# Online Course Certification System

A full-stack learning platform built with Spring Boot 3.5.7, Java 17+, JDBC, H2 (default) / MySQL (optional), HTML, CSS and JavaScript.

## Included features

- Student registration and login with BCrypt password hashing and server-side sessions.
- 10 preloaded courses: Java, Spring Boot, Full Stack Web Development, React, Python, MySQL, C, Data Structures & Algorithms, AWS Cloud and Machine Learning.
- Six ordered topics per course (60 seeded topics in total), with lesson text and a topic assessment.
- Course enrollment and topic-by-topic progression. A topic is locked until the previous topic is passed.
- Automatic assessment scoring, 70% pass requirement, retry support and best-score tracking.
- Student dashboard with course progress and certificates.
- Certificate issuance only after every topic assessment in that course is passed.
- Downloadable PDF certificates with unique IDs and a public verification page.
- Admin dashboard to create courses, add topics, add assessment questions and view registered users.
- H2 file database by default; optional MySQL profile.

## Requirements

- Java 17 or later (Java 21/25 should also work).
- Maven 3.6+ or import the project as an existing Maven project in Eclipse / Spring Tool Suite.
- Internet connection on the first Maven build to download dependencies. The frontend itself does not require a JavaScript framework.

## Run in Eclipse / Spring Tool Suite

1. Extract this ZIP.
2. Open Eclipse / STS.
3. Select **File → Import → Maven → Existing Maven Projects**.
4. Browse to the extracted `online-course-certification` folder and select `pom.xml`.
5. Finish and wait for Maven dependencies to download.
6. Right-click `OnlineCourseCertificationApplication.java` → **Run As → Spring Boot App**.
7. Open `http://localhost:8080/`.

Alternatively, from a terminal in the project folder run:

```bash
mvn spring-boot:run
```

Build a runnable JAR:

```bash
mvn clean package
java -jar target/online-course-certification-1.0.0.jar
```

## First login

The database initializer creates a demo administrator account:

- Email: `admin@example.com`
- Password: `Admin@123`

Register a normal student account from the website. Change the demo administrator password before using this application outside a local demo environment.

## Database

The default profile uses an H2 file database at `./data/occdb`. It is created automatically. The H2 console is at `http://localhost:8080/h2-console`:

- JDBC URL: `jdbc:h2:file:./data/occdb`
- User: `sa`
- Password: leave blank

For MySQL, create a database or allow the configured URL to create it, then set environment variables and activate the profile:

Windows PowerShell:

```powershell
$env:DB_URL="jdbc:mysql://localhost:3306/online_course_certification?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
$env:DB_USERNAME="root"
$env:DB_PASSWORD="your_mysql_password"
mvn spring-boot:run "-Dspring-boot.run.profiles=mysql"
```

Or configure the active profile in your IDE as `mysql`. The default H2 profile is easiest for the first run.

## Main pages

- Home and course catalogue: `http://localhost:8080/`
- Certificate verification: `http://localhost:8080/verify.html`
- H2 console (H2 profile only): `http://localhost:8080/h2-console`

## Main API routes

| Method | Route | Purpose |
|---|---|---|
| POST | `/api/auth/register` | Register student |
| POST | `/api/auth/login` | Login |
| POST | `/api/auth/logout` | Logout |
| GET | `/api/courses` | List courses |
| GET | `/api/courses/{id}` | Course overview |
| POST | `/api/courses/{id}/enroll` | Enroll |
| GET | `/api/courses/{id}/topics` | Ordered topic list and progress |
| GET | `/api/topics/{id}` | Topic lesson |
| GET | `/api/topics/{id}/assessment` | Topic questions |
| POST | `/api/topics/{id}/assessment/submit` | Submit answers and calculate score |
| GET | `/api/my/courses` | Student's enrolled courses |
| GET | `/api/my/progress` | Student progress |
| POST | `/api/courses/{id}/certificate` | Issue certificate when eligible |
| GET | `/api/my/certificates` | Student certificates |
| GET | `/api/certificates/{id}/pdf` | Download PDF certificate |
| GET | `/api/certificates/verify/{code}` | Verify certificate |
| POST | `/api/admin/courses` | Admin creates course |
| POST | `/api/admin/courses/{id}/topics` | Admin adds topic |
| POST | `/api/admin/topics/{id}/questions` | Admin adds assessment question |
| GET | `/api/admin/students` | Admin views users |

## Important notes

- The sample course lesson text and assessment questions are starter/demo learning material. An administrator should replace or expand them with reviewed, course-specific lessons and questions before a real public launch.
- This project is a functional educational/demo starter, not a production-hardened certification authority. For public deployment, use HTTPS, stronger admin credential management, CSRF protection, rate limiting, database backups, audit logging and a proper privacy policy.
- The certificate is a completion certificate issued by this application; it is not an accredited qualification unless the organization operating the platform has the appropriate authority.
