plugins {
    id("sollecitom.kotlin-shared-conventions")
    id("sollecitom.maven-publish-conventions")
}

dependencies {
    api(projects.serviceConventions)
    api(libs.micrometer.registry.prometheus)
    api(libs.micrometer.java21)
    implementation(libs.swissknife.core.domain)

    testImplementation(libs.swissknife.test.utils)
}