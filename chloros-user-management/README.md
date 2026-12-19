# Chloros User Management (Java)

Java reimplementation of the Chloros user management Flask app. It keeps the original screens, roles, and workflows: login, registration, OTP password reset, dashboard KPIs, customers, employees, training, requirements, invoices, dispatch, logs, and user administration.

## Stack

- Java 21
- Spring Boot 3.3, Spring Security, Spring Data JPA, Thymeleaf
- H2 file database by default (MySQL optional)
- Local file storage for invoices and dispatch reports
- Apache POI and OpenPDF for log Excel/PDF reports

## Run locally

```bash
cd chloros-user-management
mvn spring-boot:run
```

Open [http://localhost:8080](http://localhost:8080).

### Seeded accounts

The original recovery script created an admin. This Java app seeds the same admin on startup, plus demo Employee and Client users so every role can be tried immediately.

| Role | Email | Password |
| --- | --- | --- |
| Admin | `admin@chloros.com` | `recovery2025` |
| Employee | `employee@chloros.com` | `Employee1!` |
| Client | `client@chloros.com` | `Client1!` |

Set `CHLOROS_SEED_DEMO_USERS=false` to seed only the admin account.

New self-registered accounts are always created as **Client**. An admin can promote them from User Management.

## Password reset / OTP

1. Open **Forgot your password?**
2. Enter a registered email.
3. An OTP is generated and expires after 5 minutes.
4. If SMTP is not configured, the OTP is written to the application log instead of being emailed.

Configure mail with:

```bash
export MAIL_SERVER=smtp.gmail.com
export MAIL_PORT=587
export MAIL_USERNAME=your_email@gmail.com
export MAIL_PASSWORD=your_app_password
export MAIL_DEFAULT_SENDER=noreplychloros@gmail.com
```

## Optional MySQL

The original app used MySQL. Point the Java app at MySQL with:

```bash
export SPRING_DATASOURCE_URL='jdbc:mysql://localhost:3306/chloros'
export SPRING_DATASOURCE_USERNAME=root
export SPRING_DATASOURCE_PASSWORD=secret
export SPRING_DATASOURCE_DRIVER=com.mysql.cj.jdbc.Driver
```

## Tests

```bash
cd chloros-user-management
mvn test
```

The tests cover registration, login, password rules, role access, requirements, customers, dispatch folders, and OTP reset.

## Roles

- **Admin**: dashboard, customers, employees, training, dispatch, logs, invoices, requirements, user management
- **Employee**: dashboard, training, dispatch, logs, invoices, requirements
- **Client**: dashboard, own invoices, requirement form

## Notes versus the original Flask app

- Invoice files are stored on disk under `data/uploads` instead of requiring S3. The original S3 upload path is replaced with local storage so the app runs without AWS credentials.
- The original `Requirement`, `Employee`, and `TrainingSession` models did not match the screens. The Java app follows the screens and route handlers: client requirements have a title, employees are users with the Employee role, and training rows include description and duration.
- Clients can open **My Invoices**, which the sidebar already showed even though the Flask invoice list route was limited to Admin/Employee.
