import java.net.URI

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val suggestionUrl = providers.gradleProperty("tmSuggestionUrl").orElse("").get()
if (suggestionUrl.isNotEmpty()) {
    val endpoint = URI(suggestionUrl)
    require(endpoint.scheme == "https" && !endpoint.host.isNullOrEmpty() && endpoint.path == "/v1/suggestions" &&
        endpoint.userInfo == null && endpoint.query == null && endpoint.fragment == null) {
        "tmSuggestionUrl must be an HTTPS /v1/suggestions endpoint."
    }
}

android {
    val measureCalendar = providers.gradleProperty("calendarBenchmark").orNull == "true"
    namespace = "com.godam.tm"
    compileSdk = 36
    defaultConfig {
        val relayUrl = providers.gradleProperty("tmRelayUrl").orNull.orEmpty().trimEnd('/')
        require(relayUrl.isEmpty() || (relayUrl.startsWith("https://") && !relayUrl.contains('"'))) {
            "tmRelayUrl must be an HTTPS URL"
        }
        applicationId = "com.godam.tm"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "DATABASE_NAME", "\"schedules.db\"")
        buildConfigField("String", "TM_RELAY_URL", "\"$relayUrl\"")
        buildConfigField("String", "SUGGESTION_URL", "\"$suggestionUrl\"")
    }
    buildTypes {
        debug { applicationIdSuffix = ".dev" }
        val testVariants = if (measureCalendar) listOf("verification", "acceptance", "calendarBenchmark")
            else listOf("verification", "acceptance")
        for (name in testVariants) {
            create(name) {
                initWith(getByName("release"))
                applicationIdSuffix = ".$name"
                signingConfig = signingConfigs.getByName("debug")
                matchingFallbacks += "release"
            }
            sourceSets.getByName(name).java.srcDir("src/release/java")
        }
    }
    if (measureCalendar) testBuildType = "calendarBenchmark"
    buildFeatures { compose = true; buildConfig = true }
    sourceSets.getByName("androidTest").assets.srcDir(rootProject.file("contracts"))
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.10.01"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation(platform("androidx.compose:compose-bom:2025.10.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
}
