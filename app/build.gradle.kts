import java.util.Base64

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "ir.darsyar.app"
    compileSdk = 35
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    defaultConfig {
        applicationId = "ir.darsyar.app"
        minSdk = 24
        targetSdk = 35
        versionCode = 3
        versionName = "1.2.0"
    }
    buildFeatures { compose = true }
}
val createLauncherIcon by tasks.registering {
    val encoded = layout.projectDirectory.file("src/main/icon/ic_launcher.webp.b64")
    val output = layout.projectDirectory.file("src/main/res/mipmap-xxxhdpi/ic_launcher.webp")
    inputs.file(encoded)
    outputs.file(output)
    doLast {
        output.asFile.parentFile.mkdirs()
        output.asFile.writeBytes(Base64.getDecoder().decode(encoded.asFile.readText().trim()))
    }
}
tasks.named("preBuild").configure { dependsOn(createLauncherIcon) }

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
}