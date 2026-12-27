# Prometheus Micrometer Registry

Factory for creating a pre-configured `PrometheusMeterRegistry` with standard JVM and system meter binders (memory, GC, threads, disk space, CPU, uptime). Requires `MonitoringConventions` in context. Closing the registry also closes the binders that hold resources. A service stops the registry inside its `stopAll { }` with `MeterRegistry.shutdown()` from swissknife's `micrometer-utils`, which it depends on directly.
