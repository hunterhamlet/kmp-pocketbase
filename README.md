# kmp-pocketbase

A Kotlin Multiplatform SDK for [PocketBase](https://pocketbase.io) — the open-source backend in one file.

## Platforms

| Platform | Status |
|---|---|
| Android | ✅ |
| iOS (arm64 + simulatorArm64) | ✅ |
| JVM (Desktop) | ✅ |
| JavaScript (Browser) | ✅ |
| WebAssembly (WasmJS) | ✅ |

The same API works identically across all platforms. No platform-specific code required in your shared logic.

---

## Prerequisites

Your module must apply the **Kotlin Serialization Gradle plugin**. This is required because the SDK uses `@Serializable` generics — the compiler plugin generates serializers at compile time in *your* module, and cannot be bundled inside the library.

```kotlin
// build.gradle.kts
plugins {
    kotlin("multiplatform") // or kotlin("android"), kotlin("jvm"), etc.
    kotlin("plugin.serialization") version "2.1.21"
}
```

The runtime (`kotlinx-serialization-json`) is included transitively — no need to add it yourself.

---

## Installation

GitHub Packages requires authentication even for public packages.

**1. Crea `local.properties`** en la raíz de tu proyecto (ya está en `.gitignore` en proyectos Android/KMP, nunca se sube al repositorio):

```properties
gpr.user=YOUR_GITHUB_USERNAME
gpr.key=YOUR_GITHUB_TOKEN
```

El token necesita el scope `read:packages`. Puedes generarlo en **GitHub → Settings → Developer settings → Personal access tokens**.

**2. Agrega el repositorio en `settings.gradle.kts`:**

```kotlin
import java.util.Properties

val localProperties = Properties()
val localPropertiesFile = file("local.properties")
if (localPropertiesFile.exists()) {
    localPropertiesFile.inputStream().use { localProperties.load(it) }
}

dependencyResolutionManagement {
    repositories {
        // ... tus otros repositorios
        maven {
            url = uri("https://maven.pkg.github.com/hunterhamlet/kmp-pocketbase")
            credentials {
                username = localProperties.getProperty("gpr.user")
                password = localProperties.getProperty("gpr.key")
            }
        }
    }
}
```

**3. Agrega la dependencia en `build.gradle.kts`:**

```kotlin
dependencies {
    implementation("com.hamon:kmp-pocketbase:0.1.0-alpha04")         // core: HTTP, CRUD, realtime, password auth
    implementation("com.hamon:kmp-pocketbase-auth:0.1.0-alpha01")    // optional: OTP + OAuth2 (brings core transitively)
    implementation("com.hamon:kmp-pocketbase-auth-ui:0.1.0-alpha01") // optional: ready-made Compose sign-in UI (brings auth + core)
}
```

| Artifact | Contents | Depends on |
|---|---|---|
| `kmp-pocketbase` | Core SDK: client, CRUD, query DSL, realtime, files, `authWithPassword` / `authRefresh`, `AuthStore`, `PocketBaseException` | — |
| `kmp-pocketbase-auth` | OTP and OAuth2 (`collection("users").otp` / `.oauth2`), `listAuthMethods` | `kmp-pocketbase` |
| `kmp-pocketbase-auth-ui` | Compose Multiplatform sign-in UI: Google / Apple buttons, OTP flow, platform OAuth2 launchers | `kmp-pocketbase-auth` |

Each artifact has its own version.

### Android — one-time init

Call this before creating any `PocketBase` instance (e.g. in your `Application.onCreate`):

```kotlin
PocketBase.init(context)
```

Required only when using `TokenPersistence.Encrypted` on Android.

---

## Quick Start

```kotlin
@Serializable
data class Article(
    val title: String,
    val content: String,
    val published: Boolean,
)

val pb = PocketBase(baseUrl = "https://your-pocketbase.io")

val auth = pb.collection("users").authWithPassword<UserProfile>(
    identity = "user@example.com",
    password = "password123",
)

val articles = pb.collection("articles").getList<Article>()
```

---

## Creating the Client

```kotlin
val pb = PocketBase(
    baseUrl          = "https://your-pocketbase.io",
    tokenPersistence = TokenPersistence.None,       // default
    logLevel         = PocketBaseLogLevel.NONE,     // default
    logger           = PocketBaseLogger.Default,
)
```

### Token Persistence

| Value | Behavior |
|---|---|
| `TokenPersistence.None` | Token lives in memory — lost on restart |
| `TokenPersistence.Encrypted` | Persisted in Keystore (Android) / Keychain (iOS) |

```kotlin
val pb = PocketBase(
    baseUrl          = "https://your-pocketbase.io",
    tokenPersistence = TokenPersistence.Encrypted,
)
```

The token is restored automatically on the next app launch.

### Logging

```kotlin
val pb = PocketBase(
    baseUrl  = "https://your-pocketbase.io",
    logLevel = PocketBaseLogLevel.BASIC,    // URL, status, body
    // logLevel = PocketBaseLogLevel.HEADERS   // also request/response headers
)
```

Custom logger:

```kotlin
val pb = PocketBase(
    baseUrl  = "https://your-pocketbase.io",
    logLevel = PocketBaseLogLevel.BASIC,
    logger   = PocketBaseLogger { entry -> println(entry) },
)
```

---

## Collections

All operations are accessed through `pb.collection("name")`. Instances are cached internally.

```kotlin
val articles = pb.collection("articles")
val users    = pb.collection("users")
```

---

## Reading Records

### Get list (paginated)

```kotlin
val result: ResultList<Article> = pb.collection("articles").getList<Article>(
    page    = 1,
    perPage = 30,
)

result.items        // List<RecordModel<Article>>
result.totalItems   // Int
result.totalPages   // Int
```

### Get full list (auto-paginated)

```kotlin
val all: List<RecordModel<Article>> = pb.collection("articles").getFullList<Article>(
    perPage = 200,
)
```

### Get one record

```kotlin
val record: RecordModel<Article> = pb.collection("articles").getOne<Article>("RECORD_ID")

record.id
record.collectionName
record.created
record.updated
record.fields   // Article instance
```

---

## Writing Records

### Create

```kotlin
val record = pb.collection("articles").create<Article>(
    buildJsonObject {
        put("title", "Hello World")
        put("content", "My first article")
        put("published", true)
    }
)
```

### Update

```kotlin
val record = pb.collection("articles").update<Article>(
    id   = "RECORD_ID",
    body = buildJsonObject { put("published", false) },
)
```

### Delete

```kotlin
pb.collection("articles").delete("RECORD_ID")
```

---

## Query DSL

```kotlin
val result = pb.collection("articles").getList<Article>(
    query = pbQuery {
        filter {
            "published" eq true
            "views" gt 100
        }
        sort {
            add("created".desc())
            add("title".asc())
        }
        expand("author", "category")
        fields("id", "title", "published")
        skipTotal()
    }
)
```

### Filter operators

| Operator | Symbol | Example |
|---|---|---|
| `eq` | `=` | `"status" eq "active"` |
| `neq` | `!=` | `"role" neq "admin"` |
| `gt` | `>` | `"views" gt 100` |
| `gte` | `>=` | `"price" gte 10.0` |
| `lt` | `<` | `"stock" lt 5` |
| `lte` | `<=` | `"age" lte 18` |
| `like` | `~` | `"name" like "John"` |
| `notLike` | `!~` | `"email" notLike "spam"` |
| `anyEq` | `?=` | `"tags" anyEq "kotlin"` |
| `anyNeq` | `?!=` | `"tags" anyNeq "java"` |
| `anyGt` | `?>` | `"scores" anyGt 90` |
| `anyGte` | `?>=` | `"scores" anyGte 90` |
| `anyLt` | `?<` | `"scores" anyLt 50` |
| `anyLte` | `?<=` | `"scores" anyLte 50` |
| `inRange` | `>= && <=` | `"price" inRange (10..50)` |
| `notInRange` | `< \|\| >` | `"age" notInRange (18..65)` |

### Logical grouping

```kotlin
filter {
    "published" eq true
    or {
        "category" eq "news"
        "category" eq "sports"
    }
    not {
        "status" eq "archived"
    }
}
```

Top-level conditions are combined with `&&`. Use `or {}` and `not {}` for grouping.

### Sort

```kotlin
sort {
    add("created".desc())   // -created
    add("title".asc())      // +title
}
```

---

## Authentication

### Auth with password

```kotlin
@Serializable
data class UserProfile(val name: String, val email: String)

val auth: AuthResponse<UserProfile> = pb.collection("users")
    .authWithPassword<UserProfile>(
        identity = "user@example.com",
        password = "secret",
    )

auth.token          // JWT string
auth.record.fields  // UserProfile
```

### Auth Refresh

Fetches a new token and updates both the in-memory store and encrypted storage:

```kotlin
val auth = pb.collection("users").authRefresh<UserProfile>()

// with optional params
val auth = pb.collection("users").authRefresh<UserProfile>(
    expand = "profile",
    fields = "id,email,name",
)
```

### Auth with OTP

> Requires `kmp-pocketbase-auth`.

One-time password login by email. Enable it first in the PocketBase admin UI: **Collections → users → Options → OTP** (otherwise PocketBase returns `403`).

```kotlin
import com.hamon.kmp_pocketbase.api.auth.authWithOtp
import com.hamon.kmp_pocketbase.api.auth.otp

val users = pb.collection("users")

// 1. Send the code to the user's email
val request = users.otp.requestOtp("user@example.com")

// 2. Authenticate with the code the user received
val auth = users.otp.authWithOtp<UserProfile>(
    otpId = request.otpId,
    password = "123456",
)
```

- `requestOtp` returns an `otpId` even if the email does not exist (PocketBase enumeration protection); the failure surfaces on `authWithOtp`.
- On success the token and record are saved to the `AuthStore`, same as `authWithPassword`.
- Errors are thrown as `PocketBaseException` (see [Error Handling](#error-handling)) — e.g. `400` invalid/expired OTP, `403` OTP disabled, `429` too many attempts.

### Auth with OAuth2 (Google, Apple, …)

> Requires `kmp-pocketbase-auth`.

Uses the PocketBase **all-in-one flow**: the SDK listens on the realtime `@oauth2` topic, so the app never handles redirects or deep links.

**Server setup**

1. PocketBase admin → **Collections → users → Options → OAuth2** → enable and add the provider (client id / secret).
2. In the provider console (Google Cloud, Apple Developer…) register the redirect URL:
   `https://your-pocketbase-host/api/oauth2-redirect`

**Implement an `OAuth2Launcher`** — it shows the provider page in a system browser sheet (Custom Tabs, `ASWebAuthenticationSession`, browser window, popup…). Embedded WebViews are blocked by Google.

```kotlin
interface OAuth2Launcher {
    suspend fun open(url: String)    // show the provider login page
    suspend fun awaitDismissed()     // return when the user closes it
    fun close()                      // called by the SDK when the flow ends
}
```

**Sign in**

```kotlin
import com.hamon.kmp_pocketbase.api.auth.OAuth2Provider
import com.hamon.kmp_pocketbase.api.auth.oauth2
import com.hamon.kmp_pocketbase.api.auth.tryAuthWithOAuth2

pb.collection("users").oauth2
    .tryAuthWithOAuth2<UserProfile>(
        provider = OAuth2Provider.GOOGLE,    // APPLE, or OAuth2Provider("github") for any other
        launcher = launcher,
        scopes = listOf("email"),            // optional
        timeout = 5.minutes,                 // default
    )
    .onSuccess { auth ->
        auth.token
        auth.record.fields
        auth.meta.isNew          // first login with this provider
        auth.meta.avatarUrl
        auth.meta.accessToken    // provider access token
    }
    .onFailure { error ->
        val e = error as PocketBaseException
        when {
            e.isCancelled -> { /* user closed the sheet */ }
            else -> println(e.message)   // timeout, provider error, API error…
        }
    }
```

The flow always ends: whichever comes first between the redirect code, the user closing the launcher, or the timeout wins, and the SDK calls `launcher.close()` and closes the realtime connection.

**Other calls**

```kotlin
val methods = pb.collection("users").oauth2.listAuthMethods()   // enabled providers, password, otp, mfa
methods.oauth2.providers.map { it.displayName }

// Manual code exchange (if your app handles the redirect itself)
pb.collection("users").oauth2.authWithOAuth2Code<UserProfile>(
    provider = OAuth2Provider.GOOGLE,
    code = code,
    codeVerifier = provider.codeVerifier,
    redirectUrl = "https://your-pocketbase-host/api/oauth2-redirect",
)
```

### Auth Store

```kotlin
pb.authStore.isValid   // Boolean — true when token present
pb.authStore.token     // String? — current JWT
pb.authStore.model     // RecordModel<*>? — authenticated record

pb.authStore.clear()   // removes token from memory and storage
```

---

## Auth UI (Compose Multiplatform)

> Requires `kmp-pocketbase-auth-ui`. Works on Android, iOS, desktop (JVM) and web (JS / Wasm).

Drop-in components that run the whole flow and only report the result:

```kotlin
import com.hamon.kmp_pocketbase.authui.api.*

PocketBaseGoogleSignInButton<UserProfile>(
    pocketBase = pb,
    onSuccess = { auth -> /* OAuth2AuthResponse<UserProfile> */ },
    onError = { error -> if (!error.isCancelled) showError(error.message) },
    modifier = Modifier.fillMaxWidth(),
)

if (isApplePlatform) {   // iOS and macOS desktop
    PocketBaseAppleSignInButton<UserProfile>(pocketBase = pb, onSuccess = { }, onError = { })
}

PocketBaseOtpSignIn<UserProfile>(
    pocketBase = pb,
    onSuccess = { auth -> },
    onError = { },
    length = OtpLength.Eight,          // or OtpLength.Six
    texts = OtpSignInTexts(sendCode = "Enviar código" /* … */),
)
```

| Component | What it does |
|---|---|
| `PocketBaseGoogleSignInButton` / `PocketBaseAppleSignInButton` | Official-guideline buttons that open the provider in a system sheet (Partial Custom Tab on Android, `ASWebAuthenticationSession` on iOS, browser on desktop, popup on web), with loading state and double-click guard |
| `PocketBaseOtpSignIn` | Email step → code step with autofill, paste, show/hide, auto-submit, resend cooldown and inline API errors |
| `GoogleSignInButton`, `AppleSignInButton`, `OtpCodeInput` | Visual-only building blocks if you run the flow yourself |
| `rememberOAuth2Launcher()` | The platform launcher used by the buttons, for custom OAuth2 UIs |

Common options: `collection = "users"`, `style`, `scopes`, `timeout = 5.minutes`. Each component also has a `KSerializer<T>` overload.

---

## Safe Variants (`try*`)

Every operation has a `try*` variant returning `PocketBaseResult<T>` instead of throwing:

```kotlin
val result: PocketBaseResult<ResultList<Article>> =
    pb.collection("articles").tryGetList<Article>()

result
    .onSuccess { list -> println(list.totalItems) }
    .onFailure { error -> println(error.message) }

val list  = result.getOrNull()        // null on failure
val error = result.exceptionOrNull()  // null on success
val ids   = result.map { it.items.map { r -> r.id } }
```

| Method | Safe variant |
|---|---|
| `getList` | `tryGetList` |
| `getFullList` | `tryGetFullList` |
| `getOne` | `tryGetOne` |
| `create` | `tryCreate` |
| `update` | `tryUpdate` |
| `delete` | `tryDelete` |
| `authWithPassword` | `tryAuthWithPassword` |
| `authRefresh` | `tryAuthRefresh` |
| `otp.requestOtp` | `otp.tryRequestOtp` |
| `otp.authWithOtp` | `otp.tryAuthWithOtp` |
| `oauth2.listAuthMethods` | `oauth2.tryListAuthMethods` |
| `oauth2.authWithOAuth2` | `oauth2.tryAuthWithOAuth2` |
| `oauth2.authWithOAuth2Code` | `oauth2.tryAuthWithOAuth2Code` |
| `createWithFiles` | `tryCreateWithFiles` |
| `updateWithFiles` | `tryUpdateWithFiles` |

---

## Error Handling

Every SDK error is a `PocketBaseException` — HTTP errors, network failures and unexpected responses:

```kotlin
import com.hamon.kmp_pocketbase.common.error.PocketBaseException

class PocketBaseException(
    val status: Int,          // HTTP status, or 0 when there was no valid response
    val message: String,      // message returned by the PocketBase API
    val data: JsonObject?,    // per-field validation errors, when present
    val cause: Throwable?,    // original exception for network / parsing failures
    val isCancelled: Boolean, // true when the user dismissed the OAuth2 flow
)
```

| `status` | Meaning |
|---|---|
| `400` | Validation failed — check `data` for field errors |
| `401` / `403` | Missing or invalid auth / not allowed by collection rules |
| `404` | Record or collection not found |
| `429` | Rate limited |
| `0` | No valid response: network error, timeout or invalid JSON (see `cause`) |

`isCancelled` is `true` only when the user closes the OAuth2 launcher.

```kotlin
try {
    pb.collection("posts").create<Post>(body)
} catch (e: PocketBaseException) {
    println("${e.status}: ${e.message}")
    e.data?.get("title")   // {"code":"validation_required","message":"Missing required value."}
}

// try* variants return it inside Failure
pb.collection("posts").tryDelete(id)
    .onFailure { (it as PocketBaseException).message }
```

Realtime subscriptions emit `PocketBaseResult.Failure(PocketBaseException)` when the connection fails.

---

## Flow Variants

```kotlin
pb.collection("articles").getListAsFlow<Article>()
    .collect { list -> ... }

pb.collection("articles").tryGetListAsFlow<Article>()
    .collect { result -> result.onSuccess { ... }.onFailure { ... } }
```

Available flow variants: `getListAsFlow`, `tryGetListAsFlow`, `getFullListAsFlow`, `tryGetFullListAsFlow`, `getOneAsFlow`, `tryGetOneAsFlow`.

---

## File Uploads

```kotlin
val file = FileUpload(
    field    = "avatar",            // collection field name
    filename = "photo.jpg",
    data     = byteArrayOf(/*…*/),
    mimeType = "image/jpeg",        // default: "application/octet-stream"
)
```

### Create with files

```kotlin
val record = pb.collection("users").createWithFiles<UserProfile>(
    body       = buildJsonObject { put("name", "Alice") },
    files      = listOf(file),
    onProgress = { fraction -> println("${(fraction * 100).toInt()}%") },
)
```

### Update with files

```kotlin
val record = pb.collection("users").updateWithFiles<UserProfile>(
    id         = "RECORD_ID",
    body       = buildJsonObject {},
    files      = listOf(file),
    onProgress = { fraction -> updateProgressBar(fraction) },
)
```

`onProgress` is optional. Receives a `Float` in `0.0..1.0`.

### Multi-file field modifiers

```kotlin
// append without replacing existing files
FileUpload(field = "documents+", filename = "new.pdf", data = bytes)

// delete specific files
buildJsonObject {
    put("documents-", buildJsonArray { add("old_filename_abc123.pdf") })
}
```

### File URLs

```kotlin
val url = pb.collection("users").getFileUrl(
    recordId = record.id,
    filename  = record.fields.avatar,  // filename returned by PocketBase
)

// with thumbnail (jpg, png, gif, webp)
val thumb = pb.collection("users").getFileUrl(
    recordId = record.id,
    filename  = record.fields.avatar,
    thumb     = "100x100",
)
```

URL format: `{baseUrl}/api/files/{collection}/{recordId}/{filename}`

> PocketBase appends a 10-character random suffix to filenames (e.g. `photo_52iwbgds7l.jpg`). The final filename is returned in the record after upload.

---

## Realtime

```kotlin
pb.collection("articles").subscribe<Article>()
    .collect { result ->
        result.onSuccess { event ->
            when (event.action) {
                RealtimeAction.CREATE -> println("created ${event.record.id}")
                RealtimeAction.UPDATE -> println("updated ${event.record.id}")
                RealtimeAction.DELETE -> println("deleted ${event.record.id}")
            }
        }
        .onFailure { error -> println(error.message) }
    }

// subscribe to a specific record
pb.collection("articles").subscribe<Article>(recordId = "RECORD_ID")
    .collect { ... }

// auto-reconnect on connection loss (3s retry)
pb.collection("articles").subscribe<Article>(autoReconnect = true)
    .collect { ... }
```

---

## RecordModel

All records are wrapped in:

```kotlin
data class RecordModel<T>(
    val id             : String,
    val collectionId   : String,
    val collectionName : String,
    val created        : String,
    val updated        : String,
    val fields         : T,       // your @Serializable data class
)
```

---

## Codegen Plugin

`kmp-pocketbase-codegen` is a Gradle plugin that reads a PocketBase schema JSON and generates `@Serializable` Kotlin Multiplatform data classes, one per collection.

### What it generates

Given a collection named `posts` with fields `title`, `content`, and `author` (relation), the plugin produces:

```kotlin
// AUTO-GENERATED by kmp-pocketbase-codegen — do not edit manually
@Serializable
data class PostsRecord(
    val id: String,
    val title: String,
    val content: String,
    val author: String,
    val created: String? = null,
    val updated: String? = null,
)
```

`select` fields produce an accompanying `@Serializable enum class` in the same package. The `generateParcelize` flag can wrap every class with `@PbParcelize : PbParcelable` (real `@Parcelize`/`Parcelable` on Android, no-ops everywhere else).

### PocketbaseCollection — collection name constants

The plugin also generates a `PocketbaseCollection` object with a `const val` for every collection in your schema. This lets you reference collection names without raw strings anywhere in your code.

```kotlin
// AUTO-GENERATED by kmp-pocketbase-codegen — do not edit manually
object PocketbaseCollection {
    const val users: String = "users"
    const val posts: String = "posts"
    const val messages: String = "messages"
}
```

**Usage:**

```kotlin
// Before
pb.collection("posts").getFullList<PostsRecord>()

// After
pb.collection(PocketbaseCollection.posts).getFullList<PostsRecord>()
```

- Typos in collection names become compile-time errors instead of runtime 404s.
- Renaming a collection only requires updating the schema — all call sites follow automatically on the next codegen run.
- The object respects `excludeSystemCollections` — system collections (`_superusers`, `_authOrigins`, etc.) are omitted by default.

### Export the schema

In your PocketBase admin UI go to **Settings → Export collections** and save the JSON file. Keep it out of version control:

```
# .gitignore
pb_schema.json
```

### Apply the plugin

**Option A — same repo (includeBuild)**

The plugin lives in `/codegen/` and is already wired up via `pluginManagement { includeBuild("codegen") }` in `settings.gradle.kts`. No publishing step needed.

**Option B — GitHub Packages**

Add the plugin repository to `settings.gradle.kts` using the same `local.properties` credentials as the SDK:

```kotlin
pluginManagement {
    repositories {
        gradlePluginPortal()
        maven {
            url = uri("https://maven.pkg.github.com/hunterhamlet/kmp-pocketbase")
            credentials {
                username = localProperties.getProperty("gpr.user")
                password = localProperties.getProperty("gpr.key")
            }
        }
    }
}
```

### Configure

```kotlin
// build.gradle.kts (your KMP module)
plugins {
    id("com.hamon.kmp-pocketbase.codegen") version "0.1.0-alpha04"
}

pocketbaseCodegen {
    schemaFile = rootProject.file("pb_schema.json")   // path to your exported schema
    packageName.set("com.example.generated")          // package for generated classes
    generateParcelize.set(false)                      // true to add @PbParcelize (needs kotlin-parcelize)
    excludeSystemCollections.set(true)                // skip _superusers, _authOrigins, etc.
}
```

Generated sources land in `build/generated/pocketbase/` and are registered automatically as `commonMain` source roots.

### DSL options

| Property | Type | Default | Description |
|---|---|---|---|
| `schemaFile` | `RegularFileProperty` | — | Path to PocketBase schema JSON (**required**) |
| `packageName` | `Property<String>` | — | Package for all generated classes (**required**) |
| `outputDir` | `DirectoryProperty` | `build/generated/pocketbase` | Where files are written |
| `generateParcelize` | `Property<Boolean>` | `true` | Wrap classes with expect/actual `@PbParcelize : PbParcelable` |
| `excludeSystemCollections` | `Property<Boolean>` | `true` | Skip collections where `system = true` |

### PocketBase field → Kotlin type mapping

| PocketBase type | Kotlin type (single) | Kotlin type (multi) |
|---|---|---|
| `text`, `email`, `url` | `String` | — |
| `number` | `Double` / `Int` (onlyInt) | — |
| `bool` | `Boolean` | — |
| `date`, `autodate` | `String` | — |
| `select` | `Enum` | `List<Enum>` |
| `relation` | `String` (ID) | `List<String>` |
| `file` | `String` (filename) | `List<String>` |
| `json` | `JsonElement` | — |
| `password` | *(skipped)* | — |

Required fields are non-nullable; optional fields default to `null`.

### Publish a new version

Tag the codegen commit to trigger the GitHub Actions workflow:

```bash
git tag codegen-v0.1.0
git push origin codegen-v0.1.0
```

The workflow at `.github/workflows/publish-codegen.yml` runs the tests and publishes to GitHub Packages automatically using `GITHUB_TOKEN`.

---

## Tech Stack

| Component | Library | Version |
|---|---|---|
| Kotlin | — | 2.4.0 |
| Networking | Ktor Client | 3.5.0 |
| Serialization | kotlinx-serialization-json | 1.8.1 |
| Coroutines | kotlinx-coroutines-core | 1.11.0 |
| Encrypted Storage | KSafe | 2.1.1 |
| UI (demo) | Compose Multiplatform | 1.11.1 |
| Code generation | KotlinPoet | 2.1.0 |
| Android Gradle Plugin | AGP | 9.0.1 |
| Android minSdk / compileSdk | — | 24 / 36 |
| AndroidX Activity | activity-compose | 1.13.0 |
| AndroidX Lifecycle | lifecycle-viewmodel-compose | 2.11.0-beta01 |

---

## License

MIT
