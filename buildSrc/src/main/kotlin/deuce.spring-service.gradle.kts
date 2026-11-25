plugins {
    id("deuce.java-conventions")
    id("org.springframework.boot")
}

dependencies {
    "implementation"("org.springframework.boot:spring-boot-starter-actuator")
    "implementation"("org.springframework.boot:spring-boot-starter-webmvc")
    "testImplementation"("org.springframework.boot:spring-boot-starter-test")
    "testImplementation"(project(":libs:test-support"))
}

springBoot {
    buildInfo()
}

// Fitness function: a service must never depend on another service's code.
// Services talk over REST, Kafka or Temporal only (see docs/adr/0002).
val serviceDependencies = provider {
    configurations.flatMap { c -> c.dependencies.withType<ProjectDependency>().map { it.path } }
        .filter { it.startsWith(":services:") && it != path }
        .distinct()
}

val verifyServiceIsolation = tasks.register("verifyServiceIsolation") {
    group = "verification"
    description = "Fails if this service depends on another service module."
    inputs.property("serviceDependencies", serviceDependencies)
    doLast {
        val deps = serviceDependencies.get()
        if (deps.isNotEmpty()) throw GradleException("Service must not depend on other services: $deps")
    }
}

tasks.named("check") { dependsOn(verifyServiceIsolation) }
