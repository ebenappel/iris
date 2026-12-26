import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.security.MessageDigest
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val buildGitSha: String = (System.getenv("GITHUB_SHA") ?: "local").take(7)
val buildTimeUtc: String = OffsetDateTime.now(ZoneOffset.UTC)
    .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) + " UTC"

android {
    namespace = "au.iris.local"
    compileSdk = 35

    defaultConfig {
        applicationId = "au.iris.local"
        minSdk = 26
        targetSdk = 35
        versionCode = 10010
        versionName = "1.0.0-beta9"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "GIT_SHA", "\"$buildGitSha\"")
        buildConfigField("String", "BUILD_TIME", "\"$buildTimeUtc\"")
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".spike"
            versionNameSuffix = "-spike"
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.20.1")
    implementation(files("libs/sherpa-onnx-2.0.4.aar"))
    implementation("org.apache.commons:commons-compress:1.27.1")

    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation("com.google.android.material:material:1.12.0")
    implementation("com.google.android.gms:play-services-mlkit-subject-segmentation:16.0.0-beta1")
    implementation("com.google.android.gms:play-services-mlkit-document-scanner:16.0.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("com.google.android.filament:filament-android:1.75.1")
    implementation("com.google.android.filament:gltfio-android:1.75.1")
    implementation("com.google.android.filament:filament-utils-android:1.75.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
    testImplementation("org.json:json:20240303")
    debugImplementation("androidx.compose.ui:ui-tooling")
}

val sherpaOnnxVersion = "2.0.4"
// SHA-256 published by GitHub for the v2.0.4 release asset sherpa-onnx-2.0.4.aar.
// Update this together with sherpaOnnxVersion; the build fails if the downloaded file differs.
val sherpaOnnxAarSha256 = "1a0408dd0b315e20c2f7a340476c56e5581e923f44e0dc38e9f7750640905efc"
val sherpaOnnxAarFile = layout.projectDirectory.file("libs/sherpa-onnx-$sherpaOnnxVersion.aar").asFile
val sherpaOnnxAarUrl =
    "https://github.com/k2-fsa/sherpa-onnx/releases/download/v$sherpaOnnxVersion/sherpa-onnx-$sherpaOnnxVersion.aar"

val downloadSherpaOnnxAar by tasks.registering {
    description = "Downloads the pinned Sherpa-ONNX Android AAR if missing."
    outputs.file(sherpaOnnxAarFile)
    onlyIf { !sherpaOnnxAarFile.exists() || sherpaOnnxAarFile.length() == 0L }
    doLast {
        require(sherpaOnnxAarUrl.startsWith("https://")) { "Sherpa-ONNX URL must use HTTPS" }
        sherpaOnnxAarFile.parentFile.mkdirs()
        val tempFile = File(sherpaOnnxAarFile.parentFile, "${sherpaOnnxAarFile.name}.part")
        val client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build()
        val request = HttpRequest.newBuilder()
            .uri(URI.create(sherpaOnnxAarUrl))
            .GET()
            .build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofInputStream())
        if (response.statusCode() !in 200..299) {
            throw GradleException("Failed to download Sherpa-ONNX AAR: HTTP ${response.statusCode()}")
        }
        val finalUri = response.uri()
        require(finalUri.scheme.equals("https", ignoreCase = true)) {
            "Sherpa-ONNX AAR redirect must remain HTTPS: $finalUri"
        }
        response.body().use { input ->
            tempFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        if (sherpaOnnxAarFile.exists()) {
            sherpaOnnxAarFile.delete()
        }
        if (!tempFile.renameTo(sherpaOnnxAarFile)) {
            throw GradleException("Failed to move downloaded Sherpa-ONNX AAR into ${sherpaOnnxAarFile.absolutePath}")
        }
    }
}

val verifySherpaOnnxAar by tasks.registering {
    description = "Fails the build if the Sherpa-ONNX AAR does not match the pinned SHA-256."
    dependsOn(downloadSherpaOnnxAar)
    doLast {
        val digest = MessageDigest.getInstance("SHA-256")
        sherpaOnnxAarFile.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        if (!actual.equals(sherpaOnnxAarSha256, ignoreCase = true)) {
            sherpaOnnxAarFile.delete()
            throw GradleException(
                "Sherpa-ONNX AAR checksum mismatch (expected $sherpaOnnxAarSha256, got $actual). " +
                    "The file was removed; re-run the build, or update the pinned hash if you changed the version on purpose.",
            )
        }
    }
}

tasks.named("preBuild").configure {
    dependsOn(verifySherpaOnnxAar)
}
