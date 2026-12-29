# Web API Utils

HTTP filter chains and routing extensions for Acme services. Provides `GatewayHttpFilter` (for API gateways with JWT parsing), `StandardHttpFilter` (for internal services), invocation context serialization into HTTP headers, `EndpointHttpDrivingAdapter`, and routing extensions (`toAuthenticated`, `toUnauthenticated`, `toWithInvocationContext`) for type-safe access control in route handlers.

`StandardHttpFilter` decompresses a gzipped request body whole, within the adapter's `request.body.max.size` (413 past it, 400 unless it's exactly one well-formed gzip member). Every refusal from these filters and routing extensions, a lens failure included, answers through `Response.acmeFailure`: an `application/problem+json` body holding the failure's code, reason, effect and facts (swissknife's `http.` reasons and Acme's `acme.` ones), never what the request held, which goes to the log. A lens failure answers 400 (`http.invalid-request`, each failure by the lens's own location, name and expected type) or, for a content type no lens accepts, 415 (`http.unsupported-media-type`), which http4k's own `CatchLensFailure` would answer with an empty body.

What the gateway must do, and the gaps in the current `GatewayHttpFilter` stub (module `web-api-gateway`): [GATEWAY.md](../gateway/GATEWAY.md).
