plugins {
    id("sollecitom.kotlin-test-support-conventions")
    id("sollecitom.maven-publish-conventions")
}

dependencies {
    api(projects.serviceConventions)
    api(libs.test.containers.junit.jupiter)

    implementation(projects.serviceLogging)
}