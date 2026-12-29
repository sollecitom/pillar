plugins {
    id("sollecitom.kotlin-shared-http-adapter-conventions")
    id("sollecitom.maven-publish-conventions")
}

dependencies {
    api(platform(libs.http4k.bom))
    api(libs.http4k.ops.micrometer)
    api(libs.micrometer.registry.prometheus)
    api(projects.jsonSerializationCorrelationCore)
    api(libs.swissknife.http4k.server.utils)
    api(libs.swissknife.logger.core)
    api(libs.swissknife.configuration.domain)
    api(projects.correlationLoggingUtils)
    api(libs.swissknife.ddd.domain)
    api(libs.swissknife.service.readiness.http4k)
    api(libs.swissknife.web.api.domain)
    api(libs.swissknife.web.api.utils)
    api(projects.webApiDomain)

    implementation(libs.http4k.server.jetty)
    implementation(libs.swissknife.kotlin.extensions)
    implementation(libs.swissknife.kotlin.failure.policy)
    implementation(projects.jsonSerializationWebApi)

    testImplementation(libs.swissknife.web.api.test.utils)
    testImplementation(libs.swissknife.test.utils)
    testImplementation(libs.swissknife.logger.test.utils)
    testImplementation(libs.swissknife.core.test.utils)
    testImplementation(libs.swissknife.correlation.core.test.utils)
    testImplementation(projects.jwtTestUtils)

    testRuntimeOnly(libs.swissknife.logger.slf4j.adapter)
}
