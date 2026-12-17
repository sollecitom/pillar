plugins {
    id("sollecitom.kotlin-shared-conventions")
    id("sollecitom.maven-publish-conventions")
}

dependencies {
    api(projects.serviceConventions)
    api(libs.swissknife.logger.core)

    runtimeOnly(libs.swissknife.logging.standard.slf4j.configuration)

    testImplementation(libs.swissknife.test.utils)
}