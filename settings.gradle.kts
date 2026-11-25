plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "deuce"

include(":libs:test-support")

listOf(
    "gateway",
    "booking-service",
    "player-service",
    "payment-service",
    "saga-orchestrator",
    "notification-service",
    "weather-service",
    "lab-service",
).forEach { include(":services:$it") }
