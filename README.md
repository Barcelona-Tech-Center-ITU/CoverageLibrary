# GIGA Coverage Library

An Android library designed to periodically gather mobile network coverage data and send it to a remote server. This library collects real-world mobile network performance metrics from users' devices to help understand network coverage gaps and areas for signal improvement.

## Features

### Data Collection Capabilities
- **Location Data**: GPS coordinates (latitude/longitude) and accuracy when location permissions are granted
- **Cellular Signal Strength**: Signal strength measurements in dBm and ASU (Arbitrary Strength Unit) for different network types (LTE, GSM, WCDMA)
- **Network Information**: Mobile country code (MCC), mobile network code (MNC), and cell tower identification
- **Device Information**: Android ID, app name, app version, and library version
- **Network Type Detection**: Current network technology identification (GPRS, EDGE, UMTS, LTE, 5G NR, etc.)
- **Download/Upload Speed Measurement**: Configurable test image download and file upload with speed calculation in Kbps
- **Offline Storage**: Local data persistence using Room database when network is unavailable, with automatic retry on reconnection

## Installation

> **Note:** Publishing to Maven Central is planned but not yet available. For now, the library must be integrated using one of the methods below.

### Android Requirements
- **Minimum SDK**: 21 (Android 5.0)
- **Compile SDK**: 36
- **Java Version**: 11 (compilation), 17 (testing)

### Option 1: Local Module (Recommended for Development)

1. Copy the `GIGA-coverage` folder into the root of your Android project, next to your `app` folder:

```
MyApp/
├── app/
├── GIGA-coverage/    <-- place it here
├── build.gradle.kts
├── settings.gradle.kts
└── ...
```

2. Add the module to your `settings.gradle.kts`:

```kotlin
include(":app")
include(":GIGA-coverage")
```

3. Add the dependency in your app's `build.gradle.kts`:

```kotlin
dependencies {
    implementation(project(":GIGA-coverage"))
}
```

4. Sync Gradle.

### Option 2: AAR File

Use this option if you want to distribute the library as a prebuilt binary.

#### Building the AAR

From the root of this repository, run:

```bash
./gradlew :GIGA-coverage:assembleRelease
```

The AAR file will be generated at:

```
GIGA-coverage/build/outputs/aar/GIGA-coverage-release.aar
```

#### Using the AAR in Your App

1. Copy `GIGA-coverage-release.aar` into your app's `app/libs/` directory:

```
MyApp/
├── app/
│   ├── libs/
│   │   └── GIGA-coverage-release.aar    <-- place it here
│   ├── src/
│   └── build.gradle.kts
└── ...
```

2. Add the AAR and its transitive dependencies in your app's `build.gradle.kts`:

```kotlin
dependencies {
    implementation(files("libs/GIGA-coverage-release.aar"))

    // Required transitive dependencies (the AAR does not bundle these)
    implementation("com.squareup.okhttp3:okhttp:4.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    kapt("androidx.room:room-compiler:2.6.1")
}
```

3. Sync Gradle.

### Required Permissions

Add these permissions to your app's `AndroidManifest.xml`:

```xml
<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />
<uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />
<uses-permission android:name="android.permission.READ_PHONE_STATE" />
<uses-permission android:name="android.permission.INTERNET" />
```

Your app **must** request these permissions at runtime before calling `processAndSendData()`. Without location and phone state permissions, the collected measurements will contain default values (0 for numeric fields) instead of real data.

## Configuration

### Server Setup

Before using the library, configure the server endpoint:

```kotlin
GigaCoverageConfig.configure {
    baseUrl = "https://your-actual-server.com"
    imageUrl = "https://your-cdn.com/path/to/test-image.jpg" // Optional
}
```

### Default Configuration
- **Base URL**: `"https://your.server.domain.com"` (placeholder - must be updated)
- **Image URL**: Google identity image (can be customized for download speed testing)
- **API Endpoints**:
  - `POST /api/generate-key` - API key retrieval using Android ID
  - `POST /api/send-data` - measurement data submission
  - `POST /api/test-data-upload` - upload speed test endpoint

## Usage

The library gives you complete control over **when** to collect network measurements. You trigger data collection by calling `processAndSendData()` — whether on a button click, a timer, a lifecycle event, or any other trigger.

### Basic Integration

```kotlin
// 1. Configure the library once (e.g., in your Application class)
GigaCoverageConfig.configure {
    baseUrl = "https://your-coverage-server.com"
    imageUrl = "https://your-cdn.com/test-image.png" // Optional
}

// 2. Create a data gatherer instance
val dataGatherer = GatherAndSendData(context)

// 3. Collect and send measurements from a coroutine
CoroutineScope(Dispatchers.IO).launch {
    dataGatherer.processAndSendData()
}
```

### Integration Examples

#### Button-Triggered Measurement

```kotlin
measureButton.setOnClickListener {
    CoroutineScope(Dispatchers.IO).launch {
        try {
            dataGatherer.processAndSendData()
            withContext(Dispatchers.Main) {
                Toast.makeText(this@MainActivity, "Measurement completed", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            withContext(Dispatchers.Main) {
                Toast.makeText(this@MainActivity, "Measurement failed: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
```

#### WorkManager (Reliable Background Measurements)

```kotlin
class CoverageMeasurementWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        return try {
            val dataGatherer = GatherAndSendData(applicationContext)
            dataGatherer.processAndSendData()
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}

// Schedule periodic measurements
val workRequest = PeriodicWorkRequestBuilder<CoverageMeasurementWorker>(1, TimeUnit.HOURS)
    .setConstraints(Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build())
    .build()

WorkManager.getInstance(context).enqueueUniquePeriodicWork(
    "coverage_measurement",
    ExistingPeriodicWorkPolicy.KEEP,
    workRequest
)
```

#### Timer-Based Collection

```kotlin
class MainActivity : AppCompatActivity() {
    private lateinit var dataGatherer: GatherAndSendData
    private val measurementTimer = Timer()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dataGatherer = GatherAndSendData(this)

        measurementTimer.scheduleAtFixedRate(object : TimerTask() {
            override fun run() {
                CoroutineScope(Dispatchers.IO).launch {
                    dataGatherer.processAndSendData()
                }
            }
        }, 0, 15 * 60 * 1000) // Every 15 minutes
    }

    override fun onDestroy() {
        super.onDestroy()
        measurementTimer.cancel()
    }
}
```

### Important Notes

#### Permission Handling

Your app must request permissions at runtime before collecting measurements:

```kotlin
private fun checkPermissions(): Boolean {
    val permissions = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.READ_PHONE_STATE
    )
    return permissions.all {
        ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
    }
}

if (checkPermissions()) {
    CoroutineScope(Dispatchers.IO).launch {
        dataGatherer.processAndSendData()
    }
} else {
    ActivityCompat.requestPermissions(this, permissions, REQUEST_CODE)
}
```

#### Threading
- Always call `processAndSendData()` from a background thread (`Dispatchers.IO`)
- The method performs network I/O and must never run on the main thread
- Use `withContext(Dispatchers.Main)` to update the UI after completion

#### How It Works

When you call `processAndSendData()`, the library automatically:
1. Checks for a cached API key in SharedPreferences
2. If none exists, fetches a new one from the server using the device's Android ID
3. Collects coverage measurements (location, signal, speeds, etc.)
4. Sends the measurements to the server
5. If network is unavailable, stores data offline in a local Room database
6. On the next successful call, sends any stored offline measurements first

## Architecture

The library consists of four main components:

| Component | Description |
|-----------|-------------|
| `CoverageMeasurements.kt` | Collects location, signal strength, network info, and speed test data |
| `GatherAndSendData.kt` | Orchestrates collection, API key management, server communication, and offline retry |
| `GigaCoverageConfig.kt` | Configuration object for server endpoints and test image URL |
| `OfflineMeasurementStorage.kt` | Room-based local persistence for measurements when network is unavailable |

## Testing

### Prerequisites

**Java 17 Required** for running tests.

On macOS with Homebrew:
```bash
brew install openjdk@17
export PATH="/opt/homebrew/opt/openjdk@17/bin:$PATH"
```

### Running Tests

```bash
# Run all tests
./gradlew :GIGA-coverage:test

# Run debug unit tests only
./gradlew :GIGA-coverage:testDebugUnitTest
```

**View Test Reports:**
```
GIGA-coverage/build/reports/tests/testDebugUnitTest/index.html
```

### Current Test Status
- **CoverageMeasurementsTest**: 11/11 passing
- **GatherAndSendDataTest**: 15/15 passing
- **OfflineMeasurementStorageTest**: 13/13 passing
- **Overall**: 39/39 passing

## Dependencies

### Runtime
- **OkHttp3** (4.11.0): HTTP client
- **Kotlin Coroutines** (1.7.3): Async operations
- **Room Database** (2.6.1): Local offline storage
- **AndroidX Core KTX**: Android extensions
- **Material Components**: UI components

### Testing
- **MockK** (1.13.8): Mocking framework
- **Robolectric** (4.11.1): Android unit testing
- **MockWebServer** (4.11.0): HTTP server mocking
- **Coroutines Test** (1.7.3): Coroutine testing utilities

## Privacy Considerations

The library collects potentially sensitive information including:
- Precise location data (GPS coordinates)
- Device identifiers (Android ID)
- Network usage patterns
- Cell tower information
- Network performance metrics

Your app **must** implement proper user consent mechanisms, provide clear privacy disclosures, and follow applicable data protection regulations.

## Roadmap

- [ ] Publish to Maven Central for simple `implementation("com.example:giga-coverage:x.y.z")` dependency
- [ ] Version catalog integration

## Changelog

### v0.1 (2026-02-15)

**Bug Fixes**
- Fixed `timestamp` being sent as a number (Long) instead of a String, which caused the server to reject the payload with a Pydantic validation error.

**Improvements**
- All measurement fields now use default values (`0` / `0.0` / `""` / `false`) instead of `null` when data is unavailable (e.g., permissions not granted, no GPS fix, no cell info). This prevents server-side 422 validation errors.
- Offline stored measurements with legacy `null` values are now backfilled with defaults when read back from the Room database, so previously stored data can be sent successfully.
- Legacy stored measurements with `timestamp` as a number are automatically converted to String when read from offline storage.

## License

[License information to be added]
