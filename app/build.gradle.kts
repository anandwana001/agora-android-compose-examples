
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Properties

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.kotlinCompose)
}

val sdkVersionFile = file("../gradle.properties")
val properties = Properties()
properties.load(sdkVersionFile.inputStream())
val agoraSdkVersion = properties.getProperty("rtc_sdk_version")
println("${rootProject.project.name}   agoraSdkVersion: ${agoraSdkVersion}")
val localSdkPath = "${rootProject.projectDir.absolutePath}/../../sdk"

android {
    namespace = "io.agora.api.example.compose"
    compileSdk = 37

    defaultConfig {
        applicationId = "io.agora.api.example.compose"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }

        val properties = Properties()
        properties.load(rootProject.file("local.properties").inputStream())
        val AGORA_APP_ID = properties.getProperty("AGORA_APP_ID", "")
        if (AGORA_APP_ID == "") {
            throw GradleException("Please configure correctly in the local.properties file in the project root directory: AGORA_APP_ID=<Your Agora AppId>")
        }
        val AGORA_APP_CERT = properties.getProperty("AGORA_APP_CERT", "")
        val AGORA_TOKEN_SERVER_URL = properties.getProperty("AGORA_TOKEN_SERVER_URL", "")
        val AGORA_CHAT_APP_KEY = properties.getProperty("AGORA_CHAT_APP_KEY", "")
        buildConfigField("String", "AGORA_APP_ID", "\"$AGORA_APP_ID\"")
        buildConfigField("String", "AGORA_APP_CERT", "\"$AGORA_APP_CERT\"")
        buildConfigField("String", "AGORA_TOKEN_SERVER_URL", "\"$AGORA_TOKEN_SERVER_URL\"")
        buildConfigField("String", "AGORA_CHAT_APP_KEY", "\"$AGORA_CHAT_APP_KEY\"")
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }
    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        jniLibs {
            pickFirsts += "**/libaosl.so"
            pickFirsts += "**/libc++_shared.so"
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}
base {
    archivesName.set(
        "${rootProject.name}_${agoraSdkVersion}_${
            SimpleDateFormat("yyyyMMddHHmm").format(
                Date()
            )
        }"
    )
}

android {
    sourceSets {
        getByName("main") {
            if (File(localSdkPath).exists()) {
                jniLibs.directories.add(localSdkPath)
            }
        }
    }
}
kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore)
    implementation(libs.androidx.datastore.preferences)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.okhttp)
    implementation(libs.logging.interceptor)
    implementation(libs.coil.compose)
    implementation(libs.coil.gif)

    if (File(localSdkPath).exists()) {
        implementation(fileTree(localSdkPath).include("*.jar", "*.aar"))
    } else {
        implementation("io.agora.rtc:full-sdk:${agoraSdkVersion}")
        implementation("io.agora.rtc:full-screen-sharing:${agoraSdkVersion}")
    }
    implementation(libs.agora.chat)
    implementation(libs.agora.aosl)
}

afterEvaluate {
    listOf("debug", "release").forEach { variantName ->
        val variantTaskName = variantName.replaceFirstChar { it.uppercaseChar() }
        val mergeNativeLibs = tasks.matching { it.name == "merge${variantTaskName}NativeLibs" }
        val preferAgoraAosl = tasks.register("prefer${variantTaskName}AgoraAoslNativeLibs") {
            dependsOn(mergeNativeLibs)
            doLast {
                val runtimeClasspath = configurations.getByName("${variantName}RuntimeClasspath")
                val aoslArtifact = runtimeClasspath.resolvedConfiguration.resolvedArtifacts
                    .firstOrNull {
                        it.moduleVersion.id.group == "io.agora.infra" && it.name == "aosl"
                    }
                    ?.file
                    ?: return@doLast
                val outputDir = layout.buildDirectory
                    .dir("intermediates/merged_native_libs/$variantName/merge${variantTaskName}NativeLibs/out/lib")
                    .get()
                    .asFile
                zipTree(aoslArtifact)
                    .matching { include("jni/**/libaosl.so") }
                    .files
                    .forEach { libFile ->
                        val abi = libFile.parentFile.name
                        copy {
                            from(libFile)
                            into(File(outputDir, abi))
                            rename { "libaosl.so" }
                        }
                    }
            }
        }
        tasks.matching { it.name == "strip${variantTaskName}DebugSymbols" }.configureEach {
            dependsOn(preferAgoraAosl)
        }
    }
}
