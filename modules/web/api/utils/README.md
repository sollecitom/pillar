# Web API Utils

HTTP filter chains and routing extensions for Acme services. Provides `GatewayHttpFilter` (for API gateways with JWT parsing), `StandardHttpFilter` (for internal services), invocation context serialization into HTTP headers, `EndpointHttpDrivingAdapter`, and routing extensions (`toAuthenticated`, `toUnauthenticated`, `toWithInvocationContext`) for type-safe access control in route handlers.

`StandardHttpFilter` decompresses a gzipped request body whole, within the adapter's `request.body.max.size` (413 past it, 400 unless it's exactly one well-formed gzip member), and every refusal from these filters, a lens failure included, gives a fixed reason as a plain-text body, logging any detail that could repeat the request, (`Response.plainTextRefusal`) rather than a reason phrase, which HTTP/2 drops and http4k refuses with a line break.

What the gateway must do, and the gaps in the current `GatewayHttpFilter` stub (module `web-api-gateway`): [GATEWAY.md](../gateway/GATEWAY.md).
