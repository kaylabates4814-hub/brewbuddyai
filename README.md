# ☕ BrewBuddy AI – Your Personal Coffee Assistant

**BrewBuddy AI** is a full-stack Spring Boot web application powered by **Spring AI (Google GenAI / Vertex AI Gemini)** and **Google Cloud Datastore**, protected by **Spring Security** (form login, BCrypt password hashing, and CSRF protection), and designed to run locally or as a serverless container on **Google Cloud Run**.

**Live demo:** https://travel-agent-demo-4d4gxkpqha-uc.a.run.app

<img src="images/recommendation.png" width="700">

---

## 🌐 Deployed URL

* 🔗 **Live Application:** https://travel-agent-demo-4d4gxkpqha-uc.a.run.app

---

## ✨ Features & Endpoints

### 1. ☕ Personalized Coffee Recommendations & Follow-Up Chat (`/` — `index.html`)
* 🎯 **`POST /ai/coffee`** (`AiController.generateCoffeeOrder` $\rightarrow$ `BackendService.generateCoffeeRecommendation`):
  * Accepts structured drink preferences (`temperature`, `coffeeBase`, `cupSize`, `milkPreference`, `sweetnessLevel`, `flavorPreference`, `caffeinePreference`, `budget`, optional `additionalPreferences`, and `excludedDrinks`).
  * Uses **Spring AI `BeanOutputConverter`** with Gemini (`gemini-3.8-flash`) to return structured JSON (`CoffeeRecommendationResponse`) including drink name, description, ingredients breakdown, approximate calorie/caffeine/price estimates, match explanation, and a ready-to-read `baristaOrderSentence`.
  * Includes a **Save to my drinks** button to persist the recommendation to Cloud Datastore.
* 💬 **`POST /ai/chat`** (`AiController.chat` $\rightarrow$ `BackendService.chat`):
  * Supports multi-turn follow-up questions using explicit `USER` and `ASSISTANT` message roles, rendering Markdown responses safely to HTML via CommonMark.

### 2. 🔐 Authentication & Registration (`/login.html`, `/register.html`)
* 🛡️ Protected by Spring Security (`SecurityConfig`) with session-based form login (`POST /login`), logout (`POST /logout`), BCrypt password hashing (`AuthService`), and `CookieCsrfTokenRepository` (`XSRF-TOKEN` cookie / `X-XSRF-TOKEN` header).
* 📝 **`POST /api/auth/register`**: Creates a `UserAccount` entity in Cloud Datastore (keyed by normalized username).
* 🔑 **`GET /api/auth/me`**: Returns the currently authenticated user's username.
* 🎟️ **`GET /api/auth/csrf`**: Exposes the active CSRF token for static pages.

### 3. 👤 User Profile (`/profile.html` / `/profile`)
* 📋 **`GET /api/profile`** & **`PUT` / `POST /api/profile`** (`ProfileController` $\rightarrow$ `ProfileService`):
  * Reads and saves `UserProfile` entities (`firstName`, `lastName`, `email`) in Cloud Datastore, keyed by the logged-in user's normalized username.
  * Pre-fills the form from saved data, validates non-empty fields and email format, and shows success/error feedback.
  * 🔄 **Post-Login Redirect:** Users without a saved profile are automatically redirected to `/profile.html` after signing in.

### 4. 🥤 Saved Drinks & "Surprise me" (`/mydrinks.html` / `/mydrinks`)
* 📑 **`GET /api/drinks`**: Lists the logged-in user's saved `SavedDrink` entities from Cloud Datastore, ordered newest first.
* 💾 **`POST /api/drinks`**: Saves a recommended drink, its barista order sentence, key preferences, and timestamp for the authenticated user.
* ⭐ **`PATCH /api/drinks/{id}/favorite`**: Toggles the favorite flag on a saved drink owned by the logged-in user.
* 🗑️ **`DELETE /api/drinks/{id}`**: Deletes a saved drink owned by the logged-in user.
* 🎲 **`POST /api/drinks/surprise`** (`SavedDrinkController.surpriseMe` $\rightarrow$ `BackendService.generateSurpriseRecommendation`):
  * Sends the user's saved and favorited drinks (giving extra weight to favorited items and excluding already-saved drink names) to Gemini via `BackendService` with structured output and `@Retryable` resilience, returning a new personalized `CoffeeRecommendationResponse`.

---

## 📸 Screenshots

* **Login Page:**
  <br>
  <img src="images/login.png" width="700" alt="Login Page">
  <br>
  *Secure authentication with Spring Security, form login, and CSRF protection.*

* **User Profile Page:**
  <br>
  <img src="images/profile.png" width="700" alt="User Profile Page">
  <br>
  *User profile management with first name, last name, and email saved in Cloud Datastore.*

* **Saved Drinks List:**
  <br>
  <img src="images/mydrinks.png" width="700" alt="Saved Drinks List">
  <br>
  *Collection of saved drinks displayed newest first, with preference tags, barista order, favorite toggle, and delete options.*

* **Surprise Me AI Suggestion:**
  <br>
  <img src="images/surprise.png" width="700" alt="Surprise Me AI Suggestion">
  <br>
  *AI-generated surprise drink crafted by Gemini based on the user's saved and favorited tastes.*

---

## 🤖 Vertex AI & Cloud Datastore Configuration

Configuration lives in [`src/main/resources/application.properties`](src/main/resources/application.properties):

* 🗄️ **Google Cloud & Datastore:**
  * `spring.cloud.gcp.project-id` & `spring.cloud.gcp.datastore.project-id` (configured via `GOOGLE_CLOUD_PROJECT`, `GCP_PROJECT`, `DEVSHELL_PROJECT_ID`, or `SPRING_AI_GOOGLE_GENAI_PROJECT_ID` with a fallback default).
  * Cloud Datastore `(default)` database must be in `DATASTORE_MODE`.
* 🧠 **Vertex AI / Google GenAI:**
  * `spring.ai.google.genai.project-id` (same environment variable chain).
  * `spring.ai.google.genai.location` (defaults to `global`, configurable via `SPRING_AI_GOOGLE_GENAI_LOCATION`).
  * `spring.ai.google.genai.chat.model` (defaults to `gemini-3.8-flash`, configurable via `SPRING_AI_GOOGLE_GENAI_MODEL`).

---

## 🔑 Required Google Cloud APIs & IAM Roles

`run.sh` automatically checks billing and enables the following Google Cloud APIs on your target project:

* ☁️ `run.googleapis.com` — Google Cloud Run
* 📦 `artifactregistry.googleapis.com` — Artifact Registry (Docker images)
* 🤖 `aiplatform.googleapis.com` — Vertex AI (Gemini inference)
* 🗄️ `datastore.googleapis.com` — Cloud Datastore
* 🔥 `firestore.googleapis.com` — Firestore Admin API (for verifying/creating the `(default)` database in `DATASTORE_MODE`)
* 🏗️ `cloudbuild.googleapis.com` — Cloud Build
* 🛡️ `iam.googleapis.com` — Identity and Access Management
* 📝 `logging.googleapis.com` — Cloud Logging

Runtime IAM roles granted to the Cloud Run service account:
* 🔐 `roles/aiplatform.user`
* 🗄️ `roles/datastore.user`
* 📋 `roles/logging.logWriter`

---

## ☁️ Running Locally & Deploying with `run.sh` and `mvnw`

### 📋 Prerequisites
* ☕ **Java 21**
* 🛠️ **Google Cloud SDK (`gcloud`)** authenticated with both CLI and Application Default Credentials:
  ```bash
  gcloud init
  gcloud auth application-default login
  ```

### 💻 Run Locally (`mvnw`)
1. Enable the required GCP APIs and ensure the Datastore-mode database exists:
   ```bash
   chmod +x run.sh mvnw
   ./run.sh --apis-only
   ```
2. Start the Spring Boot server on port `8080`:
   ```bash
   ./mvnw spring-boot:run
   # Or on Windows PowerShell / CMD:
   .\mvnw.cmd spring-boot:run
   ```
3. Run the unit/security test suite and SpotBugs analysis:
   ```bash
   ./mvnw test spotbugs:check
   ```

### 🚀 Build & Deploy to Google Cloud Run (`run.sh`)
`run.sh` runs `./mvnw clean test`, `./mvnw compile spotbugs:check`, and `./mvnw package -DskipTests`, generates a temporary `Dockerfile` (`eclipse-temurin:21-jre-alpine`, exposing port `8080`) in `/tmp`, submits the image to **Cloud Build** / **Artifact Registry**, and deploys the service to **Cloud Run**:

```bash
# Interactive project selection [1-N], test, scan, build, and deploy to Cloud Run:
./run.sh

# Target a specific GCP project directly:
./run.sh --project <your-gcp-project-id>

# Fast deploy skipping tests and SpotBugs scans:
./run.sh --skip-tests --skip-scans

# Force a full rebuild and redeploy (bypassing smart cache):
./run.sh --force
```

---

## 👥 Team

* 👤 Kayla Bates
* 👤 Syed Rian
* 👤 Raahin Mojumder
