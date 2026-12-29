plugins {
    id("sollecitom.kotlin-shared-http-adapter-conventions")
    id("sollecitom.maven-publish-conventions")
}

dependencies {
    api(libs.swissknife.jwt.domain)
    implementation(projects.acmeBusinessDomain)
    implementation(libs.swissknife.core.domain)
    implementation(libs.swissknife.correlation.core.domain)
    api(libs.swissknife.core.utils)
    implementation(libs.swissknife.logger.core)
    api(projects.webApiUtils)
    implementation(projects.webApiDomain)

    implementation(libs.caffeine)
    implementation(libs.swissknife.kotlin.failure.policy)
    implementation(libs.swissknife.lens.correlation.extensions)
    implementation(libs.swissknife.web.client.info.analyzer)
    implementation(libs.swissknife.jwt.jose4j.processor)
    implementation(projects.jwtDomain)

    testImplementation(libs.swissknife.test.utils)
    testImplementation(libs.swissknife.jwt.jose4j.issuer)
    testImplementation(libs.swissknife.logger.test.utils)
}
