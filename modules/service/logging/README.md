# Service Logging

Standard service lifecycle log messages. Provides `logServiceStarted()` and `logServiceStopped()` extension functions on `Loggable`, logging the conventional messages (`"--Service started--"` and `"--Service stopped--"`) followed by the service name and instance ID, for example `--Service started-- modulith-example-service instance node-1`. Requires `LoggingConventions` and the service's `ServiceInfo` in context; a service supplies both by delegation.
