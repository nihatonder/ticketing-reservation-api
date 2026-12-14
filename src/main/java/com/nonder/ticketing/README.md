# Ticketing Reservation API

## Introduction

This API provides REST endpoints to manage events and reservations. It uses java 21, Spring boot 4, and Maven.

## Setup

### Requirements
1. Java 21
2. Docker
3. Maven

### Running the App Locally
1. Start Docker for database
  ```bash
   docker compose up -d
   ```
2. Start the application with **local** profile

## Authentication & Authorization

1. The user calls the **Register** endpoint with email & password. Register endpoint can only create a user with CUSTOMER role. I assumed the ADMIN and ORGANIZER roles will be given manually.
2. The user calls **Login** endpoint with the email & password.
3. The **Login** returns accessToken and refreshToken as following.
  ```bash
{
"accessToken": "eyJraWQiOiIxZnR4dnRwZFYxV1ltUlRYVEdXOHZ4WmdEQWF5ajFPNTE3Vm16RmxGM3NFIiwidHlwIjoiSldUIiwiYWxnIjoiSFMyNTYifQ.eyJzdWIiOiIzIiwiZXhwIjoxNzk3MjcxNjM5LCJ0eXBlIjoiQUNDRVNTIiwiaWF0IjoxNzk3MjcwNzM5LCJyb2xlcyI6WyJDVVNUT01FUiJdfQ.5n8kamFnd92QbfcCvXIFvjxamDTVEQ0RJQTrsTfQ90g",
"refreshToken": "eyJraWQiOiIxZnR4dnRwZFYxV1ltUlRYVEdXOHZ4WmdEQWF5ajFPNTE3Vm16RmxGM3NFIiwidHlwIjoiSldUIiwiYWxnIjoiSFMyNTYifQ.eyJzdWIiOiIzIiwiZXhwIjoxNzk3ODc1NTM5LCJ0eXBlIjoiUkVGUkVTSCIsImlhdCI6MTc5NzI3MDczOX0.Tnl0D4SAFogyFmfnpkmsE1djge2RTgu7PaUt1X52MSQ"
}
   ```
4. The user calls Event or Reservation APIs with accessToken.
5. accessToken expires in 15 minutes.
6. The user calls **Refresh** endpoint with refreshToken to get new access and refresh tokens.

### Processing the JWT token

A JWT token has 3 parts header, payload, and signature. Each part is BASE64 encoded and separated by a '.' from each other. 
  ```bash
eyJraWQiOiIxZnR4dnRwZFYxV1ltUlRYVEdXOHZ4WmdEQWF5ajFPNTE3Vm16RmxGM3NFIiwidHlwIjoiSldUIiwiYWxnIjoiSFMyNTYifQ.eyJzdWIiOiIzIiwiZXhwIjoxNzk3MjcxNjM5LCJ0eXBlIjoiQUNDRVNTIiwiaWF0IjoxNzk3MjcwNzM5LCJyb2xlcyI6WyJDVVNUT01FUiJdfQ.5n8kamFnd92QbfcCvXIFvjxamDTVEQ0RJQTrsTfQ90g
   ```
Decoded version:
  ```bash
  Header: {"kid":"1ftxvtpdV1WYmRTXTGW8vxZgDAayj1O517VmzFlF3sE","typ":"JWT","alg":"HS256"}
  Payload: {"sub":"3","exp":1797271639,"type":"ACCESS","iat":1797270739,"roles":["CUSTOMER"]}
  Signature: $jagwݐmr<Z4 %7H
   ```
1. Spring reads the "alg" field from the header, and uses this algorithm to verify the signature. The app uses the default "HS256" algorithm so spring can recreate the signature by using secret_key, header and payload and compares it with the signature field. 
2. Spring also checks if the token expired from "exp" field.
3. The app checks "type" field in the payload. It can be Access or Refresh. "Access" type is required to call the Event or Reservation APIs.
4. The field "sub" includes the user id. The app finds the user by using this field.
5. If "roles" field in the payload has one of the roles that @PreAuthorize annotation at the target method, the authorization is granted.

## Architectural decisions

### Structure
1. The app uses layered architecture (controller, service and repository).
2. I divided the packages by feature such as auth, event, reservation, security... etc
3. The controllers use the default Singleton scope, and the CurrentUser is passed to the controller with RequestScope, so each request uses its own user. I preferred it over passing the user to the controller's method signature to make controller signatures look cleaner. 

### Overselling and concurrency
1. Two user can try to reserve the same seat -> pessimistic lock on event row prevents this
2. The organizer can update the capacity, while a user is reserving a seat -> pessimistic lock on event row prevents this
3. A canceled reservation can be confirmed or vice versa -> pessimistic lock on reservation row prevents this
4. Publishing an event can overwrite a concurrent update -> optimistic lock on event prevent this

I used optimistic lock for Publish, because it is fine to retry if publishing fails.

### Idempotency
1. I added "Idempotency-Key" to reserve operation. The client sends the request with this key, so if the same request comes more than one time, the app doesn't reserve the seat(s) again.
2. idempotency keys are stored in idempotency_key table. When their ttl are expired, they can be overwritten by the same key. But since it's a UUID, a properly implemented client should not send it again in the future.
3. The idempotency keys are not cleaned, so this can be a problem in the long run. A clean up job can be written.

### Rate limit
1. I just added rate limit to **Login** and **Register** endpoints. Since they are not protected by authentication, hackers can try random emails and easy passwords to hack the account by brute force attacks.
2. Rate limiting allows 10 request per IP in a minute. This can slow down the attackers.

### Audit log
1. I added audit log to register, login, event and reservation actions.
2. Each log is saved with user, action, resource, IP address, user agent and time.
3. Only successful actions are recorded, so the audit log shows that the action is successful.

### Error handling
1. I defined a GlobalExceptionHandler to handle the exceptions.
2. I used ProblemDetail object to make all errors to use the same format.

## Seed users

3 users are created as seed users.

| Email | Password | Role |
|---|---|---|
| admin@ticketing.com | Password123 | ADMIN |
| organizer@ticketing.com | Password123 | ORGANIZER |
| customer@ticketing.com | Password123 | CUSTOMER |

## OpenAPI spec

You can start the application and try the api via Swagger UI.

- Swagger UI: http://localhost:8080/swagger-ui.html
- JSON: http://localhost:8080/v3/api-docs
- YAML: http://localhost:8080/v3/api-docs.yaml