plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.ktlint)
}

dependencies {
    implementation(libs.asm.commons)
    implementation(libs.kotlin.compiler)
    implementation(libs.kotlin.metadata)
    testImplementation(libs.junit)
}
