# Pillar

A collection of coarse company-specific libraries.

### Gateway verification

`GatewayHttpFilter.forRequests` defaults the expected JWT audience to the request authority. If your issuer uses application IDs, supply the `audienceForDomain` resolver explicitly. Map known authorities to issuers and audiences in trusted configuration and reject unknown authorities. Gateway user requests can target only the authenticated customer and tenant.

The standard backend filter consumes forwarded identity. Restrict it to trusted gateway traffic. Its schema check alone cannot authenticate the caller.

### Event delivery

An unsupported version of a handled event follows the fatal decode path and remains unacknowledged. A transient acknowledgement failure retries the acknowledgement alone. Broker redelivery after a restart can still invoke the handler again.

### Wiring a service

Use individual messaging, HTTP, locale or service conventions wherever one concern is sufficient. A starter can delegate `Conventions` to `ExampleConventions` or `AcmeConventions` from `acme-conventions`. Tenant and role data stay in `acme-business-domain`.

Applications declare `messaging-domain` for `EventHandler` and `byType`. Starters also declare `messaging-implementation` and import `withMessageConnector` or `withMessages` from `sollecitom.libs.pillar.messaging.implementation.event.processing`. This keeps retry, acknowledgement and shutdown policy in the running processor. Each factory takes `onFatalFailure`, with no default: a service passes the process's one halter, which its starter builds once with `ProcessHalter.fromEnvironment(environment)` and also passes to `EndpointHttpDrivingAdapter.create`, so halting waits as long as its configured shutdown grace period and the first halt in the process wins; the processor's `onFatalFailure` is a lambda calling `halter.halt(failure, circumstances)` with the processor's own description. Each factory also takes the `environment`, from which the processor reads how it retries in place a message whose processing or acknowledgement failed: `event.processing.retry.initial.delay` (default `1s`) is the first wait, and each later wait doubles up to `event.processing.retry.maximum.delay` (default `1m`, or the initial delay if that's longer). Both accept `1ms` to `Int.MAX_VALUE` milliseconds, a set maximum no less than the initial delay; the factory refuses anything else, and any key under `event.processing.retry` that names neither. It runs only when the message source fails; a message the processor can't process yet (no event type, a version it doesn't handle, a value it can't read) is code not yet deployed, so it's retried in place like a failing handler. Each factory also takes the `environment`, from which the processor reads how it retries in place a message whose processing or acknowledgement failed: `event.processing.retry.initial.delay` (default `1s`) is the first wait, and each later wait doubles up to `event.processing.retry.maximum.delay` (default `1m`, or the initial delay if that's longer). Both accept `1ms` to `Int.MAX_VALUE` milliseconds, a set maximum no less than the initial delay; the factory refuses anything else, and any key under `event.processing.retry` that names neither.

A web service delegates `OpenApiProvider` to `OpenApiProvider.WithStandardLocation` from `open-api-conventions`. It stops its meter registry inside `stopAll { }` with `MeterRegistry.shutdown()` from swissknife's `micrometer-utils`. Its bookends, `logServiceStarted()` and `logServiceStopped()` from `service-logging`, take the service's `ServiceInfo` from context, so each names the service and the instance.
