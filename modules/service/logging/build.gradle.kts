plugins {
    id("sollecitom.kotlin-shared-conventions")
    id("sollecitom.maven-publish-conventions")
}

dependencies {
    api(projects.serviceConventions)
    api(libs.swissknife.logger.core)
    api(libs.swissknife.service.domain)

    runtimeOnly(libs.swissknife.logging.standard.slf4j.configuration)

    testImplementation(libs.swissknife.test.utils)
    testImplementation(libs.swissknife.core.test.utils)
    testImplementation(libs.swissknife.logger.test.utils)
}
