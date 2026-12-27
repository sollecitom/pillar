package sollecitom.libs.pillar.openapi.conventions

import sollecitom.libs.swissknife.openapi.provider.provider.LocationBasedOpenApiProvider
import sollecitom.libs.swissknife.openapi.provider.provider.OpenApiProvider

/** The OpenAPI definition a service ships at the company's standard location, `api/api.yaml` on the classpath. */
val OpenApiProvider.Companion.WithStandardLocation: OpenApiProvider get() = standardLocationOpenApiProvider

// Where every service ships its OpenAPI definition, from its HTTP contracts module.
private const val STANDARD_OPENAPI_LOCATION = "api/api.yaml"

private val standardLocationOpenApiProvider = LocationBasedOpenApiProvider(STANDARD_OPENAPI_LOCATION)
