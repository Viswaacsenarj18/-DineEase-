# DineEase – Restaurant Table Reservation & Booking Management System

Full-stack CRUD project.

| Layer     | Technology                                                  |
|-----------|-------------------------------------------------------------|
| Frontend  | HTML, CSS, JavaScript (fetch API) – no framework            |
| Backend   | Java 17+, Spring Boot 3.3, Spring Data JPA, Bean Validation |
| Database  | H2 for one-command local startup; MySQL 8 is also supported |

## Features
* **Tables** – create / view / edit / delete, capacity, location, in-service status
* **Customers** – create / view / edit / delete, search by name / email / phone
* **Reservations** – create / view / edit / delete, filter by date & status, quick status change
  (Pending → Confirmed → Seated → Completed / Cancelled)
* **Smart booking rules** – no double booking (time-overlap check), guests must fit the table,
  no past dates, opening hours 10:00 AM–10:00 PM IST, out-of-service tables blocked.
  The booking form only lists tables that are actually free for the chosen slot.
* Booking times are shown in Indian Standard Time (IST) using a 12-hour AM/PM format.
* **Dashboard** – today's bookings, upcoming bookings, status chart
* Safe deletes – a table / customer that has reservations cannot be deleted (clear message shown)

## How to run
1. Install **JDK 17+** and **Maven 3.8+**.
2. In this folder run:
   ```
   mvn spring-boot:run
   ```
3. Open **http://localhost:8081** – the frontend is served by Spring Boot itself.

The default H2 database is in memory, so its data is reset when the application stops.
To use persistent MySQL instead, install **MySQL 8** and create the database and an
application user. For example, run these statements
   while connected as a MySQL administrator, replacing the example password with your own:
   ```sql
   CREATE DATABASE IF NOT EXISTS dineease_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   CREATE USER IF NOT EXISTS 'dineease_app'@'localhost' IDENTIFIED BY 'choose-a-password';
   GRANT ALL PRIVILEGES ON dineease_db.* TO 'dineease_app'@'localhost';
   ```
   The application user needs access to `dineease_db` and permission to create/alter tables.
   The app creates and updates tables automatically. Alternatively, run `database/schema.sql`
   as a MySQL administrator first; it creates the database and tables. In PowerShell, set
   credentials and start with the MySQL profile:
   ```powershell
   $env:DB_USERNAME = "dineease_app"
   $env:DB_PASSWORD = "choose-a-password"
   mvn spring-boot:run -Dspring-boot.run.profiles=mysql
   ```
   Do not assume the MySQL `root` account has a blank password. Set both variables to match
   an account that can access the database.

Demo data (tables, customers, reservations) is inserted on the first run when the tables and
customers are empty. The SQL schema script intentionally creates only the schema, so the app
can insert the complete demo dataset consistently.
To disable it set `dineease.seed-demo-data=false`.

The default admin account is also created in the `users` table on the first run,
independently of demo data. Sign in with username `admin` and password `admin@123`
for a fresh database. Set `DINEEASE_ADMIN_USERNAME`, `DINEEASE_ADMIN_EMAIL`, and
`DINEEASE_ADMIN_PASSWORD` before starting the app to choose different initial credentials.
The password is stored in the database as a BCrypt hash. On startup, the seed process
updates the previous default password to the new default, but does not overwrite a
customized password.

The login is checked by `POST /api/auth/login` against the stored admin account.

### IDE users
Import as a Maven project (IntelliJ / Eclipse / VS Code) and run `DineEaseApplication`.

### Running the frontend separately (optional)
Open `src/main/resources/static/index.html` with VS Code Live Server. The JS automatically
calls the backend at `http://localhost:8081/api` (CORS is enabled).

## Project structure
```
DineEase
├── pom.xml
├── database/schema.sql                (optional manual schema)
└── src
    ├── main
    │   ├── java/com/dineease
    │   │   ├── DineEaseApplication.java
    │   │   ├── model/        User, DiningTable, Customer, Reservation (JPA entities)
    │   │   ├── repository/   Spring Data JPA repositories
    │   │   ├── service/      business rules (overlap check etc.)
    │   │   ├── controller/   REST controllers
    │   │   ├── dto/          ReservationRequest
    │   │   ├── exception/    custom exceptions + global handler
    │   │   └── config/       CORS, demo data seeder
    │   └── resources
    │       ├── application.properties
    │       └── static/       index.html, css/style.css, js/app.js
    └── test                           (integration test, uses in-memory H2)
```

## REST API
| Method | URL                                   | Purpose                         |
|--------|---------------------------------------|---------------------------------|
| POST   | /api/auth/login                       | Verify username and password   |
| GET    | /api/dashboard                        | Summary numbers                 |
| GET    | /api/tables?q=                        | List / search tables            |
| GET    | /api/tables/available?date=&time=&duration=&guests= | Free tables for a slot |
| GET    | /api/tables/{id}                      | One table                       |
| POST   | /api/tables                           | Create table                    |
| PUT    | /api/tables/{id}                      | Update table                    |
| DELETE | /api/tables/{id}                      | Delete table                    |
| GET    | /api/customers?q=                     | List / search customers         |
| GET / POST / PUT / DELETE | /api/customers[/{id}]  | Customer CRUD                   |
| GET    | /api/reservations?date=&status=       | List / filter reservations      |
| GET    | /api/reservations/{id}                | One reservation                 |
| POST   | /api/reservations                     | Create reservation              |
| PUT    | /api/reservations/{id}                | Update reservation              |
| PATCH  | /api/reservations/{id}/status?value=  | Change status only              |
| DELETE | /api/reservations/{id}                | Delete reservation              |

Sample reservation body:
```json
{
  "customerId": 1, "tableId": 2,
  "reservationDate": "2026-12-05", "startTime": "19:00",
  "durationMinutes": 90, "guests": 4,
  "status": "CONFIRMED", "specialRequest": "Birthday cake"
}
```
API time values use 24-hour `HH:mm`; `19:00` means 7:00 PM IST.

## Troubleshooting
* **Access denied for user 'root'** – check the `DB_USERNAME` and `DB_PASSWORD` environment variables.
* **Communications link failure** – MySQL service is not running / wrong port.
* **Port 8081 in use** – change `server.port` in `application.properties`.
