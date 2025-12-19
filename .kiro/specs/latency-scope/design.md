# LatencyScope Design Document

## Overview

LatencyScope is an Android performance monitoring library that provides end-to-end latency tracing with minimal overhead. The system consists of three main layers:

1. **Core Tracing Layer** - Thread-safe trace and span management with configurable sampling
2. **Integration Layer** - Automatic instrumentation for coroutines and network calls
3. **Presentation Layer** - Dashboard UI and data persistence using Room

The library is designed to be lightweight, testable, and production-ready with proper configuration management and privacy safeguards. LatencyScope is intended for use within a single process; cross-process tracing is out of scope for this version.

## Architecture

### High-Level Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                        Application                          │
└─────────────────────────────────────────────────────────────┘
                            │
                            ▼
┌─────────────────────────────────────────────────────────────┐
│                    LatencyScope API                         │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐     │
│  │   Tracing    │  │  Coroutine   │  │   Network    │     │
│  │     API      │  │  Integration │  │  Interceptor │     │
│  └──────────────┘  └──────────────┘  └──────────────┘     │
└─────────────────────────────────────────────────────────────┘
                            │
                            ▼
┌─────────────────────────────────────────────────────────────┐
│                      Core Engine                            │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐     │
│  │    Trace     │  │   Sampling   │  │    Clock     │     │
│  │   Manager    │  │   Strategy   │  │   Provider   │     │
│  └──────────────┘  └──────────────┘  └──────────────┘     │
└─────────────────────────────────────────────────────────────┘
                            │
                            ▼
┌─────────────────────────────────────────────────────────────┐
│                   Persistence Layer                         │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐     │
│  │     Room     │  │   Retention  │  │    Export    │     │
│  │   Database   │  │    Policy    │  │   Service    │     │
│  └──────────────┘  └──────────────┘  └──────────────┘     │
└─────────────────────────────────────────────────────────────┘
                            │
                            ▼
┌─────────────────────────────────────────────────────────────┐
│                    Dashboard UI                             │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐     │
│  │  Trace List  │  │    Detail    │  │  Statistics  │     │
│  │    Screen    │  │    Screen    │  │    Screen    │     │
│  └──────────────┘  └──────────────┘  └──────────────┘     │
└─────────────────────────────────────────────────────────────┘
```

### Threading Model

- **Trace Creation**: Can occur on any thread
- **Span Recording**: Thread-safe using atomic operations and concurrent data structures
- **Persistence**: Background thread using coroutines with Dispatchers.IO
- **Dashboard**: Main thread for UI, background for data loading

## Components and Interfaces

### 1. Core Tracing API

```kotlin
// Main entry point
object LatencyScope {
    fun initialize(config: LatencyScopeConfig)
    fun startTrace(actionName: String, metadata: TraceMetadata = TraceMetadata()): LatencyTrace?
    fun isEnabled(): Boolean
    fun clearAllData()
}

// Configuration
data class LatencyScopeConfig(
    val enabled: Boolean = true,
    val samplingRate: Float = 1.0f, // 0.0 to 1.0
    val environment: String = "debug",
    val maxStoredTraces: Int = 5000,
    val slowTraceThresholdMs: Long = 1000,
    val unfinishedTraceTimeoutMs: Long = 30000,
    val clockProvider: ClockProvider = SystemClockProvider()
)

// Trace interface
interface LatencyTrace {
    val traceId: String
    val actionName: String
    fun mark(label: String, metadata: Map<String, String> = emptyMap())
    fun finish()
    fun wrapSuspend(label: String, block: suspend () -> Unit)
}

// Metadata
data class TraceMetadata(
    val feature: String? = null,
    val actionType: String? = null,
    val customTags: Map<String, String> = emptyMap()
)
```

### 2. Clock Provider (for testability)

```kotlin
interface ClockProvider {
    fun currentTimeMillis(): Long
    fun elapsedRealtime(): Long
}

class SystemClockProvider : ClockProvider {
    override fun currentTimeMillis() = System.currentTimeMillis()
    override fun elapsedRealtime() = SystemClock.elapsedRealtime()
}

class FakeClockProvider : ClockProvider {
    private var currentTime = 0L
    fun advance(millis: Long) { currentTime += millis }
    override fun currentTimeMillis() = currentTime
    override fun elapsedRealtime() = currentTime
}
```

### 3. Trace Manager

```kotlin
internal class TraceManager(
    private val config: LatencyScopeConfig,
    private val repository: TraceRepository,
    private val samplingStrategy: SamplingStrategy
) {
    private val activeTraces = ConcurrentHashMap<String, ActiveTrace>()
    
    fun startTrace(actionName: String, metadata: TraceMetadata): LatencyTrace? {
        if (!config.enabled) return NoOpTrace
        if (!samplingStrategy.shouldSample()) return NoOpTrace
        
        val trace = ActiveTrace(
            traceId = UUID.randomUUID().toString(),
            actionName = actionName,
            metadata = metadata,
            startTime = config.clockProvider.elapsedRealtime()
        )
        activeTraces[trace.traceId] = trace
        return trace
    }
    
    fun finishTrace(traceId: String) {
        val trace = activeTraces.remove(traceId) ?: return
        repository.saveTrace(trace.toPersistedTrace())
    }
}
```

### 4. Sampling Strategy

```kotlin
interface SamplingStrategy {
    fun shouldSample(): Boolean
}

class RandomSamplingStrategy(private val rate: Float) : SamplingStrategy {
    override fun shouldSample(): Boolean {
        return Random.nextFloat() < rate
    }
}
```

### 5. Coroutine Integration

```kotlin
suspend fun <T> LatencyTrace.wrapSuspend(
    label: String,
    block: suspend () -> T
): T {
    mark("${label}_start")
    return try {
        block()
    } finally {
        mark("${label}_end")
    }
}

// Context element for propagating trace across coroutines
class TraceContext(val trace: LatencyTrace) : AbstractCoroutineContextElement(TraceContext) {
    companion object Key : CoroutineContext.Key<TraceContext>
}

fun CoroutineScope.withTrace(trace: LatencyTrace): CoroutineScope {
    return CoroutineScope(coroutineContext + TraceContext(trace))
}
```

### 6. OkHttp Interceptor

```kotlin
class LatencyScopeInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val trace = TraceContextHolder.getCurrentTrace() ?: return chain.proceed(chain.request())
        
        val url = chain.request().url.toString()
        trace.mark("network_request_start", mapOf("url" to url))
        
        val response = try {
            chain.proceed(chain.request())
        } catch (e: Exception) {
            trace.mark("network_request_error", mapOf("error" to e.message.orEmpty()))
            throw e
        }
        
        trace.mark("network_request_end", mapOf(
            "status_code" to response.code.toString(),
            "url" to url
        ))
        
        return response
    }
}

// Thread-local storage for current trace
object TraceContextHolder {
    private val threadLocal = ThreadLocal<LatencyTrace?>()
    
    fun setCurrentTrace(trace: LatencyTrace?) {
        threadLocal.set(trace)
    }
    
    fun getCurrentTrace(): LatencyTrace? = threadLocal.get()
}
```

### 7. Network Simulation

```kotlin
class NetworkSimulationInterceptor(
    private val config: SimulationConfig
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        if (!config.enabled) return chain.proceed(chain.request())
        
        // Apply delay before request
        Thread.sleep(config.delayMs)
        
        // Optionally fail requests
        if (config.failureRate > 0 && Random.nextFloat() < config.failureRate) {
            throw IOException("Simulated network failure")
        }
        
        return chain.proceed(chain.request())
    }
}

data class SimulationConfig(
    val enabled: Boolean = false,
    val delayMs: Long = 0,
    val failureRate: Float = 0f
)
```

## Data Models

### Database Schema

```kotlin
@Entity(tableName = "traces")
data class TraceEntity(
    @PrimaryKey val traceId: String,
    val actionName: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val durationMs: Long,
    val environment: String,
    val feature: String?,
    val actionType: String?,
    val isComplete: Boolean,
    val createdAt: Long
)

@Entity(
    tableName = "spans",
    foreignKeys = [ForeignKey(
        entity = TraceEntity::class,
        parentColumns = ["traceId"],
        childColumns = ["traceId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("traceId")]
)
data class SpanEntity(
    @PrimaryKey(autoGenerate = true) val spanId: Long = 0,
    val traceId: String,
    val label: String,
    val timestampMs: Long,
    val parentSpanId: Long?,
    val metadata: String // JSON-encoded map
)

@Dao
interface TraceDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrace(trace: TraceEntity)
    
    @Insert
    suspend fun insertSpans(spans: List<SpanEntity>)
    
    @Query("SELECT * FROM traces ORDER BY createdAt DESC LIMIT :limit")
    fun getRecentTraces(limit: Int): Flow<List<TraceEntity>>
    
    @Query("SELECT * FROM traces WHERE traceId = :traceId")
    suspend fun getTrace(traceId: String): TraceEntity?
    
    @Query("SELECT * FROM spans WHERE traceId = :traceId ORDER BY timestampMs")
    suspend fun getSpansForTrace(traceId: String): List<SpanEntity>
    
    @Query("DELETE FROM traces WHERE traceId IN (SELECT traceId FROM traces ORDER BY createdAt ASC LIMIT :count)")
    suspend fun deleteOldestTraces(count: Int)
    
    @Query("DELETE FROM traces")
    suspend fun deleteAllTraces()
    
    @Query("SELECT COUNT(*) FROM traces")
    suspend fun getTraceCount(): Int
}
```

### In-Memory Models

```kotlin
data class ActiveTrace(
    val traceId: String,
    val actionName: String,
    val metadata: TraceMetadata,
    val startTime: Long,
    val spans: MutableList<Span> = Collections.synchronizedList(mutableListOf())
) : LatencyTrace {
    override fun mark(label: String, metadata: Map<String, String>) {
        spans.add(Span(
            label = label,
            timestamp = SystemClock.elapsedRealtime(),
            metadata = metadata
        ))
    }
    
    override fun finish() {
        TraceManager.instance.finishTrace(traceId)
    }
}

data class Span(
    val label: String,
    val timestamp: Long,
    val parentSpanId: Long? = null,
    val metadata: Map<String, String> = emptyMap()
)
```

## Correctness Properties

*A property is a characteristic or behavior that should hold true across all valid executions of a system-essentially, a formal statement about what the system should do. Properties serve as the bridge between human-readable specifications and machine-verifiable correctness guarantees.*

### Property 1: Trace creation returns valid instance when enabled
*For any* action name and metadata, when tracing is enabled and sampling allows, calling LatencyScope.startTrace() should return a non-null LatencyTrace instance with a unique trace ID
**Validates: Requirements 1.1**

### Property 2: Marks are recorded in chronological order
*For any* sequence of mark() calls on a trace, the recorded spans should maintain chronological order based on their timestamps
**Validates: Requirements 1.2**

### Property 3: Finished traces calculate correct duration
*For any* trace that is started and finished, the calculated duration should equal the difference between finish time and start time using the configured clock provider
**Validates: Requirements 1.3, 1.4**

### Property 4: Concurrent traces maintain isolation
*For any* two traces running concurrently, marks on one trace should not appear in the other trace's span list
**Validates: Requirements 1.5**

### Property 5: Thread-safe marking preserves all spans
*For any* trace where mark() is called from multiple threads, all marks should be recorded without data loss or corruption
**Validates: Requirements 1.6**

### Property 6: Unfinished traces are marked incomplete
*For any* trace that is started but never finished, the system should mark it as incomplete and exclude it from aggregate statistics
**Validates: Requirements 1.7**

### Property 7: Disabled tracing performs no operations
*For any* sequence of tracing operations when disabled, no trace objects should be allocated and no data should be persisted
**Validates: Requirements 1.8, 7.3**

### Property 8: Sampling rate controls trace creation
*For any* sampling rate R between 0.0 and 1.0, over a large number of startTrace() calls, approximately R proportion should return active traces
**Validates: Requirements 7.2**

### Property 9: WrapSuspend measures execution time
*For any* suspend function wrapped with wrapSuspend(), the trace should contain start and end marks with timestamps reflecting the function's execution duration
**Validates: Requirements 2.1**

### Property 10: Network interceptor captures request timing
*For any* HTTP request made through OkHttp with the interceptor, the trace should contain network_request_start and network_request_end marks
**Validates: Requirements 2.2**

### Property 11: Failed network calls still record timing
*For any* HTTP request that fails or times out, the trace should contain timing data and an error marker
**Validates: Requirements 2.4**

### Property 12: Nested spans maintain parent-child relationships
*For any* nested async operations within a trace, child spans should reference their parent span IDs correctly and share the same trace identifier, based on the current trace context
**Validates: Requirements 2.5**

### Property 13: Inactive trace context skips recording
*For any* wrapSuspend() or network request executed without active trace context or when tracing is disabled, no spans should be recorded
**Validates: Requirements 2.6, 2.7**

### Property 14: Slow traces are highlighted correctly
*For any* trace with duration exceeding the configured threshold, the dashboard should mark it as slow
**Validates: Requirements 3.2**

### Property 15: Span categorization is consistent
*For any* span with a recognized label pattern (network_, ui_, disk_, bg_), it should be categorized correctly in the dashboard
**Validates: Requirements 3.4**

### Property 16: Aggregated statistics are accurate
*For any* set of traces with the same action type, the calculated average and percentiles should match the actual distribution of durations
**Validates: Requirements 3.5**

### Property 17: Trace persistence round trip
*For any* completed trace, storing it to the database and retrieving it should preserve all trace and span data
**Validates: Requirements 4.1, 4.2**

### Property 18: Retention policy maintains trace limit
*For any* sequence of trace completions that exceeds maxStoredTraces, the database should never contain more than maxStoredTraces entries
**Validates: Requirements 4.3**

### Property 19: Clear data removes all traces
*For any* database state, calling clearAllData() should result in zero traces and zero spans in the database
**Validates: Requirements 4.6**

### Property 20: Export includes safe structured data
*For any* set of traces, the exported data should include timing and structural information in a structured format, excluding custom tags by default unless explicitly configured
**Validates: Requirements 4.5, 6.5**

### Property 21: Network simulation adds deterministic delay
*For any* HTTP request with simulation enabled at delay D, the actual request time should be at least D milliseconds longer than without simulation, applied deterministically per request
**Validates: Requirements 5.1, 5.7**

### Property 22: Simulation state affects measurements
*For any* network request, traces should reflect simulated delays when simulation is active and real timing when simulation is disabled
**Validates: Requirements 5.2, 5.5**

### Property 23: Configuration and metadata handling
*For any* valid configuration with environment label and metadata, traces should be created with the correct environment association and metadata should be stored without PII, with warnings for detected sensitive patterns
**Validates: Requirements 7.1, 7.4, 6.1, 6.6, 8.1, 8.2, 8.5**

### Property 24: Metadata filtering returns correct subset
*For any* filter criteria (feature, action type, or custom tags), the dashboard should return only traces matching all specified criteria
**Validates: Requirements 6.4**

### Property 25: Runtime configuration updates
*For any* configuration change at runtime, subsequent traces should use the new configuration without requiring restart
**Validates: Requirements 7.5**

### Property 26: Test utilities provide predictable behavior
*For any* trace created with test utilities like FakeClockProvider, advancing the clock by N milliseconds should result in spans with exactly N milliseconds difference, and test APIs should return accurate in-memory data
**Validates: Requirements 8.1, 8.2, 8.5**

### Property 27: Platform independence for core functionality
*For any* JVM environment without Android APIs, the core tracing functionality should still create and manage traces using platform-independent mechanisms
**Validates: Requirements 8.3**

## Error Handling

### Trace Lifecycle Errors

1. **Unfinished Traces**: Implement timeout mechanism that automatically marks traces as incomplete after configurable duration
2. **Double Finish**: Ignore subsequent finish() calls on already-completed traces
3. **Invalid Trace IDs**: Return null or no-op for operations on non-existent traces

### Persistence Errors

1. **Database Full**: Implement aggressive retention policy, log warning, continue with in-memory traces
2. **Corruption**: Catch SQLite exceptions, clear corrupted data, reinitialize database
3. **Write Failures**: Queue failed writes for retry, drop oldest if queue exceeds limit

### Network Errors

1. **Interceptor Exceptions**: Catch all exceptions in interceptor, record error span, re-throw original exception
2. **Simulation Failures**: Ensure simulation errors are distinguishable from real network errors

### Configuration Errors

1. **Invalid Sampling Rate**: Clamp to [0.0, 1.0] range with warning log
2. **Invalid Thresholds**: Use sensible defaults, log warning
3. **Null Configuration**: Use default configuration

## Testing Strategy

### Unit Testing

The testing approach uses both unit tests and property-based tests:

- **Unit tests** verify specific examples, edge cases, and integration points
- **Property tests** verify universal properties across all inputs using a property-based testing library
- Together they provide comprehensive coverage

**Property-Based Testing Library**: We will use [Kotest Property Testing](https://kotest.io/docs/proptest/property-based-testing.html) for Kotlin, which provides:
- Generators for common types
- Configurable iteration counts (minimum 100 iterations per property)
- Shrinking to find minimal failing cases
- Integration with JUnit

**Test Configuration**:
- Each property test will run at least 100 iterations
- Each property test will include a comment tag: `**Feature: latency-scope, Property N: [property text]**`
- Tests will use FakeClockProvider for deterministic timing

### Unit Test Coverage

1. **TraceManager Tests**
   - Trace creation with various configurations
   - Concurrent trace management
   - Sampling behavior with fixed seeds

2. **Persistence Tests**
   - Room DAO operations
   - Retention policy execution
   - Data integrity after crashes

3. **Integration Tests**
   - End-to-end trace lifecycle
   - Dashboard data loading
   - Export functionality

### Property-Based Test Coverage

Each correctness property will be implemented as a property-based test:

1. **Property 1-7**: Core tracing behavior
2. **Property 8-11**: Coroutine and network integration
3. **Property 12-14**: Dashboard and statistics
4. **Property 15-16**: Persistence and retention
5. **Property 17**: Network simulation
6. **Property 18-19**: Metadata and privacy
7. **Property 20**: Test utilities

### Test Utilities

```kotlin
class LatencyScopeTestRule : TestWatcher() {
    val fakeClock = FakeClockProvider()
    lateinit var latencyScope: LatencyScope
    
    override fun starting(description: Description) {
        latencyScope = LatencyScope.initialize(
            LatencyScopeConfig(
                clockProvider = fakeClock,
                enabled = true
            )
        )
    }
    
    fun getInMemoryTraces(): List<LatencyTrace> {
        return latencyScope.testApi.getAllTraces()
    }
}
```

## Performance Considerations

### Overhead Targets

- **Trace Start**: < 0.1ms (object allocation + UUID generation)
- **Mark Call**: < 0.05ms (timestamp + list append)
- **Finish Call**: < 0.2ms (calculation + background persistence trigger)

### Optimization Strategies

1. **Lock-Free Span Recording**: Use `ConcurrentLinkedQueue` or `AtomicReference` for span lists
2. **Batch Persistence**: Collect multiple traces before database write
3. **Lazy Initialization**: Defer database and repository creation until first trace
4. **No-Op Fast Path**: When disabled, return singleton no-op instance

### Memory Management

- **Active Traces**: Limit concurrent active traces to prevent memory leaks
- **Span Limits**: Cap spans per trace (e.g., 1000 spans) to prevent unbounded growth - the implementation should avoid unbounded in-memory storage of spans by enforcing a reasonable maximum spans-per-trace limit
- **Database Size**: Enforce retention policy proactively

## Security and Privacy

### PII Protection

1. **Metadata Validation**: Regex patterns to detect and reject PII in metadata fields, with configurable warnings
2. **URL Sanitization**: Strip query parameters from URLs in network spans by default to prevent accidental PII exposure
3. **Custom Tag Safety**: Treat custom span tags as opaque key-value pairs with clear documentation warnings against including PII or secrets
4. **Export Privacy**: Include only timing and structural information in exports by default, requiring explicit configuration to include custom tags
5. **Documentation**: Clear guidelines on what data is safe to include and privacy-by-design principles

### Release Build Safety

1. **Simulation Disabled**: Network simulation requires explicit opt-in in release builds
2. **Debug-Only Dashboard**: Dashboard activity only registered in debug builds by default
3. **Obfuscation**: ProGuard rules to protect internal implementation

## Dependencies

### Core Library
- Kotlin stdlib
- Kotlin coroutines
- AndroidX annotations

### Persistence
- Room (runtime, compiler, ktx)
- SQLite

### Network
- OkHttp (provided dependency)

### Testing
- Kotest property testing
- JUnit 4
- MockK
- Robolectric (for Android framework tests)
- Turbine (for Flow testing)

### Demo App
- Jetpack Compose
- Material 3
- Navigation Compose
- Retrofit (for demo network calls)

## Build Configuration

```kotlin
// Library module
android {
    buildTypes {
        release {
            consumerProguardFiles("consumer-rules.pro")
        }
    }
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    kapt("androidx.room:room-compiler:2.6.1")
    
    compileOnly("com.squareup.okhttp3:okhttp:4.12.0")
    
    testImplementation("io.kotest:kotest-property:5.8.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("io.mockk:mockk:1.13.8")
    testImplementation("org.robolectric:robolectric:4.11.1")
}
```

## Future Enhancements

1. **Remote Export**: Upload traces to backend for team-wide analysis
2. **Flame Graphs**: Visual representation of nested span hierarchies
3. **ANR Detection**: Integrate with main thread monitoring
4. **Memory Profiling**: Track memory allocations alongside timing
5. **Custom Span Types**: Allow developers to define custom categorizations
6. **Trace Comparison**: Side-by-side comparison of similar traces