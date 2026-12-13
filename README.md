# lost-gifts-server (Java Spring Boot)

Backend API for Lost Gifts rewritten from Node.js/Express to Java 21 + Spring Boot 3.4 + Gradle.

## Requirements

- Java 21+ (verified on JDK 24)
- Firebase service account credentials for Firestore (`registeredUsers` collection)
- Gmail SMTP app password for OTP emails

## Configuration

Copy `.env.example` values into your environment before running:

| Variable | Description | Default |
| --- | --- | --- |
| `PORT` | HTTP server port | `4000` |
| `CRYPTO_KEY` | AES passphrase shared with `lost-gifts-web` | — |
| `JWT_PVT_KEY` | Secret key used to sign HS256 JWT tokens | — |
| `USER_MAIL` | Gmail sender address | — |
| `AUTH_PASS` | Gmail SMTP app password | — |
| `FIREBASE_PROJECT_ID` | Firebase project ID | `lost-gifts-2024` |
| `FIREBASE_API_KEY` | Firebase Web API key (uses Firestore REST API when no service account is configured) | — |
| `FIREBASE_CREDENTIALS_PATH` | Path to Firebase service account JSON file (Admin SDK) | — |
| `FIREBASE_CREDENTIALS_JSON` | Raw Firebase service account JSON string (optional alternative to path) | — |

If `FIREBASE_API_KEY` is set without service account credentials, the server uses the Firestore v1 REST API. If neither `FIREBASE_API_KEY` nor service account credentials are set (and `FIREBASE_ENABLED=true`), it falls back to Google Application Default Credentials (`GOOGLE_APPLICATION_CREDENTIALS`). Set `FIREBASE_ENABLED=false` for local in-memory mode.

## API Endpoints

- `POST /check_unique_username`
- `POST /register`
- `POST /otp_verification`
- `POST /login_user`

## Build & Run

```bash
./gradlew test
./gradlew bootRun
```

On Windows PowerShell:

```powershell
.\gradlew.bat test
.\gradlew.bat bootRun
```
