plugins {
    id("sollecitom.kotlin-test-support-conventions")
    id("sollecitom.maven-publish-conventions")
}

dependencies {
    implementation(projects.acmeBusinessDomain)
    api(projects.jwtDomain)
    api(libs.swissknife.test.utils)
    api(libs.swissknife.jwt.test.utils)
}