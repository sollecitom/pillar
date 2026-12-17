plugins {
    id("sollecitom.kotlin-shared-adapter-conventions")
    id("sollecitom.maven-publish-conventions")
}

dependencies {
    api(projects.serviceConventions)
    api(projects.messagingConventions)
    api(projects.acmeLocale)
    api(projects.httpApiConventions)
    implementation(projects.acmeBusinessDomain)
    api(libs.swissknife.web.api.utils)
}