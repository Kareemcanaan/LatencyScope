# LatencyScope

An Android library for measuring end-to-end latency of user actions with comprehensive tracing and visualization.

## Project Structure

```
LatencyScope/
├── latency-scope/          # Core library module
│   ├── src/
│   │   ├── main/
│   │   │   └── java/com/latencyscope/
│   │   │       ├── LatencyScope.kt           # Main entry point
│   │   │       ├── LatencyTrace.kt           # Core trace interface
│   │   │       ├── ClockProvider.kt          # Time abstraction for testing
│   │   │       ├── TraceRepository.kt        # Persistence interface
│   │   │       ├── LatencyScopeConfig.kt     # Configuration
│   │   │       └── TraceMetadata.kt          # Metadata model
│   │   └── test/
│   │       └── java/com/latencyscope/
│   │           ├── LatencyScopeConfigTest.kt # Config validation tests
│   │           ├── FakeClockProviderTest.kt  # Clock provider tests
│   │           ├── LatencyScopeTest.kt       # Main API tests
│   │           └── KotestSetupTest.kt        # Kotest setup verification
│   └── build.gradle.kts
│
├── demo-app/               # Demo application
│   ├── src/
│   │   └── main/
│   │       ├── java/com/latencyscope/demo/
│   │       │   ├── MainActivity.kt
│   │       │   └── ui/theme/
│   │       └── res/
│   └── build.gradle.kts
│
├── .kiro/specs/latency-scope/  # Specification documents
│   ├── requirements.md
│   ├── design.md
│   └── tasks.md
│
├── settings.gradle.kts
├── build.gradle.kts
└── gradle.properties
```

## Core Interfaces

### LatencyTrace
The main interface for tracing user actions. Provides methods to:
- Record timestamped spans with `mark()`
- Complete traces with `finish()`
- Access trace metadata

### ClockProvider
Abstraction for time measurement to enable deterministic testing:
- `SystemClockProvider` - Production implementation using Android system clocks
- `FakeClockProvider` - Test implementation with controllable time

### TraceRepository
Interface for persisting and retrieving trace data:
- Save completed traces
- Query traces by various criteria
- Manage retention policies

## Configuration

LatencyScope is configured via `LatencyScopeConfig`:
- `enabled` - Enable/disable tracing
- `samplingRate` - Proportion of traces to record (0.0-1.0)
- `environment` - Environment label (e.g., "debug", "staging")
- `maxStoredTraces` - Maximum traces to store
- `slowTraceThresholdMs` - Threshold for slow trace highlighting
- `clockProvider` - Clock implementation for testing

## Testing

The project uses Kotest for property-based testing:
- Property tests verify universal properties across all inputs
- Unit tests verify specific examples and edge cases
- Tests are configured to run at least 100 iterations per property

## Requirements

- Android SDK 34
- Minimum SDK 24
- Kotlin 1.9.20
- Gradle 8.2
- JVM 17 or later

## Building

```bash
./gradlew :latency-scope:build
./gradlew :demo-app:build
```

## Running Tests

```bash
./gradlew :latency-scope:test
```

## Next Steps

This is the initial project setup (Task 1). The following tasks will implement:
- Core tracing engine with sampling
- Coroutine integration
- Network interceptor
- Data persistence with Room
- Dashboard UI
- Testing utilities

See `.kiro/specs/latency-scope/tasks.md` for the complete implementation plan.