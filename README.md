# GIGA Coverage Library

An Android library designed to periodically gather mobile network coverage data and send it to a remote server. This library collects real-world mobile network performance metrics from users' devices to help understand network coverage gaps and areas for signal improvement.

## Features

### Data Collection Capabilities
- **Location Data**: GPS coordinates (latitude/longitude) and accuracy when location permissions are granted
- **Cellular Signal Strength**: Signal strength measurements in dBm and ASU (Arbitrary Strength Unit) for different network types (LTE, GSM, WCDMA)
- **Network Information**: Mobile country code (MCC), mobile network code (MNC), and cell tower identification
- **Device Information**: Android ID, app name, app version, and library version
- **Network Type Detection**: Current network technology identification (GPRS, EDGE, UMTS, LTE, 5G NR, etc.)
- **Download Speed Measurement**: Configurable test image download with speed calculation in Kbps
- **Offline Storage**: Local data persistence when network is unavailable

## Architecture

The library consists of four main components:

### 1. CoverageMeasurements.kt
**Location:** `GIGA-coverage/src/main/java/com/example/giga_coverage/CoverageMeasurements.kt`

Handles the collection of various mobile network and device metrics including location data, signal strength, network information, and download speed testing.

### 2. GatherAndSendData.kt
**Location:** `GIGA-coverage/src/main/java/com/example/giga_coverage/GatherAndSendData.kt`

Orchestrates the data collection process and handles communication with the remote server. Manages API key fetching/caching and data transmission with comprehensive error handling.

### 3. GigaCoverageConfig.kt
**Location:** `GIGA-coverage/src/main/java/com/example/giga_coverage/GigaCoverageConfig.kt`

Configuration object allowing users to customize server endpoints and test image URLs with a fluent API and sensible defaults.

### 4. OfflineMeasurementStorage.kt
**Location:** `GIGA-coverage/src/main/java/com/example/giga_coverage/OfflineMeasurementStorage.kt`

Handles local data persistence using Room database for storing measurements when network connectivity is unavailable.

## Installation & Requirements

### Android Requirements
- **Minimum SDK**: 21 (Android 5.0)
- **Compile SDK**: 36
- **Java Version**: 11 (compilation), 17 (testing)

### Required Permissions
Add these permissions to your `AndroidManifest.xml`:

```xml
<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />
<uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />
<uses-permission android:name="android.permission.READ_PHONE_STATE" />
<uses-permission android:name="android.permission.INTERNET" />
```

## Configuration

### Server Setup
Before using the library, configure the server endpoint:

```kotlin
// In your Application class or before using the library
GigaCoverageConfig.configure {
    baseUrl = "https://your-actual-server.com"
    imageUrl = "https://your-cdn.com/path/to/test-image.jpg" // Optional
}
```

### Default Configuration
- **Base URL**: `"https://your.server.domain.com"` (placeholder - must be updated)
- **Image URL**: Google identity image (can be customized)
- **API Endpoints**:
  - `/api/get-key` - API key retrieval
  - `/api/send-data` - measurement data submission

## Usage

The GIGA Coverage Library gives you complete control over **when** to collect network measurements. You can trigger data collection at any time - whether it's after a button click, on a timer, during app lifecycle events, or any other scenario that fits your app's needs.

### Basic Integration

```kotlin
// 1. Configure the library (do this once, preferably in Application class)
GigaCoverageConfig.configure {
    baseUrl = "https://your-coverage-server.com"
    imageUrl = "https://your-cdn.com/test-image.png" // Optional
}

// 2. Create a data gatherer instance
val dataGatherer = GatherAndSendData(context)

// 3. Call measurements when YOU decide - this is completely under your control
CoroutineScope(Dispatchers.IO).launch {
    dataGatherer.processAndSendData()
}
```

### Integration Scenarios

The library is designed to be called discretely whenever your app needs network measurements. Here are common integration patterns:

#### 1. Button-Triggered Measurements
Perfect for testing apps or user-initiated diagnostics:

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

#### 2. Timer-Based Collection
For periodic measurements every X minutes:

```kotlin
class MainActivity : AppCompatActivity() {
    private lateinit var dataGatherer: GatherAndSendData
    private val measurementTimer = Timer()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        dataGatherer = GatherAndSendData(this)
        
        // Measure every 15 minutes
        measurementTimer.scheduleAtFixedRate(object : TimerTask() {
            override fun run() {
                CoroutineScope(Dispatchers.IO).launch {
                    dataGatherer.processAndSendData()
                }
            }
        }, 0, 15 * 60 * 1000) // 15 minutes
    }

    override fun onDestroy() {
        super.onDestroy()
        measurementTimer.cancel()
    }
}
```

#### 3. WorkManager Integration
For reliable background measurements:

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

#### 4. Activity Lifecycle Integration
Measure when app comes to foreground:

```kotlin
override fun onResume() {
    super.onResume()
    
    // Measure coverage when user returns to app
    CoroutineScope(Dispatchers.IO).launch {
        dataGatherer.processAndSendData()
    }
}
```

#### 5. Service-Based Continuous Collection
For apps that need ongoing measurements:

```kotlin
class CoverageService : Service() {
    private lateinit var dataGatherer: GatherAndSendData
    private val handler = Handler(Looper.getMainLooper())
    
    private val measurementRunnable = object : Runnable {
        override fun run() {
            CoroutineScope(Dispatchers.IO).launch {
                dataGatherer.processAndSendData()
            }
            // Schedule next measurement in 30 minutes
            handler.postDelayed(this, 30 * 60 * 1000)
        }
    }
    
    override fun onCreate() {
        super.onCreate()
        dataGatherer = GatherAndSendData(this)
        handler.post(measurementRunnable)
    }
    
    override fun onBind(intent: Intent?): IBinder? = null
}
```

### Important Integration Notes

#### Permission Handling
Your app must request the required permissions before calling `processAndSendData()`:

```kotlin
// Check and request permissions in your activity
private fun checkPermissions(): Boolean {
    val permissions = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.READ_PHONE_STATE
    )
    
    return permissions.all { 
        ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED 
    }
}

// Only call measurements if permissions are granted
if (checkPermissions()) {
    CoroutineScope(Dispatchers.IO).launch {
        dataGatherer.processAndSendData()
    }
} else {
    // Request permissions or show explanation
    ActivityCompat.requestPermissions(this, permissions, REQUEST_CODE)
}
```

#### Threading Considerations
- Always call `processAndSendData()` from a background thread (use `Dispatchers.IO`)
- The method performs network operations and should never be called on the main thread
- Use `withContext(Dispatchers.Main)` if you need to update UI after completion

#### Error Handling
The library handles most errors internally, but you may want to catch exceptions:

```kotlin
CoroutineScope(Dispatchers.IO).launch {
    try {
        dataGatherer.processAndSendData()
        Log.d("Coverage", "Measurement successful")
    } catch (e: Exception) {
        Log.e("Coverage", "Measurement failed", e)
        // Handle error (retry, notify user, etc.)
    }
}
```

### Workflow
When you call `processAndSendData()`, the library automatically:
1. Checks for cached API key in SharedPreferences
2. If no key exists, fetches new API key from server using Android ID
3. Collects coverage measurements (location, signal strength, speeds, etc.)
4. Sends measurements to server with API key
5. Stores data offline if network unavailable
6. Logs success/failure status

## Testing

### Prerequisites

**Java 17 Required**: The project requires Java 17 to run tests.

On macOS with Homebrew:
```bash
brew install openjdk@17
```

Set Java 17 path:
```bash
export PATH="/opt/homebrew/opt/openjdk@17/bin:$PATH"
```

### Running Tests

**Run All Tests:**
```bash
./gradlew :GIGA-coverage:test
```

**Run Specific Test Module:**
```bash
./gradlew :GIGA-coverage:testDebugUnitTest
```

**View Test Reports:**
After running tests, view detailed results at:
```
GIGA-coverage/build/reports/tests/testDebugUnitTest/index.html
```

### Current Test Status
- **CoverageMeasurementsTest**: ✅ 100% (11/11 tests passing)
- **GatherAndSendDataTest**: ✅ 100% (15/15 tests passing)
- **OfflineMeasurementStorageTest**: ✅ 100% (13/13 tests passing)

**Overall Test Suite**: ✅ 100% (39/39 tests passing)

## Dependencies

### Runtime Dependencies
- **OkHttp3** (4.11.0): HTTP client operations
- **Kotlin Coroutines** (1.7.3): Asynchronous operations
- **Room Database** (2.6.1): Local data persistence
- **AndroidX Core KTX**: Android extensions
- **Material Components**: UI components

### Testing Dependencies
- **MockK** (1.13.8): Mocking framework
- **Robolectric** (4.11.1): Android unit testing
- **MockWebServer** (4.11.0): HTTP server mocking
- **Coroutines Test** (1.7.3): Coroutine testing utilities

## Privacy Considerations

### Data Collected
The library collects potentially sensitive information including:
- **Precise location data** (GPS coordinates)
- **Device identifiers** (Android ID)
- **Network usage patterns**
- **Cell tower information**
- **Network performance metrics**

### Integration Requirements
- Implement proper user consent mechanisms
- Provide clear privacy disclosures
- Follow applicable data protection regulations
- Consider data retention and deletion policies

## Use Cases

- **Network Coverage Mapping**: Crowdsourced coverage visualization
- **Mobile Network Performance Analysis**: Real-world performance metrics
- **Network Quality Assessment**: Identifying service quality issues
- **Telecommunications Research**: Academic and industry research
- **Network Optimization**: Data-driven infrastructure improvements

## API Endpoints

The library expects the following server endpoints:

- `GET /api/get-key`: Obtain API key using Android ID
- `POST /api/send-data`: Submit measurement data with API key authentication

## Contributing

This project includes comprehensive testing setup with MockK, Robolectric, and MockWebServer for reliable development workflows.

## License

[License information to be added]