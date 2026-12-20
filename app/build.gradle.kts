plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Lidos do ambiente (segredos do GitHub ou do seu computador). Vazios = só tradução offline.
val serverUrl: String = System.getenv("CONECTAR_SERVER_URL") ?: (project.findProperty("conectar.serverUrl") as String? ?: "")
val appKey: String = System.getenv("CONECTAR_APP_KEY") ?: (project.findProperty("conectar.appKey") as String? ?: "")

// TESTE TOTAL: enquanto for true, todos têm o Pro desbloqueado sem pagar.
// MUDAR PARA false ANTES DE PUBLICAR NA PRODUÇÃO.
val testeTotal = true

android {
    namespace = "com.ekumbilab.conectar"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ekumbilab.conectar"
        minSdk = 28
        targetSdk = 36
        // Cada compilação no GitHub tem um número maior (a Play Store exige que suba sempre).
        val run = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionCode = 100 + run
        versionName = "1.0.$run"

        buildConfigField("String", "SERVER_URL", "\"$serverUrl\"")
        buildConfigField("String", "APP_KEY", "\"$appKey\"")
        buildConfigField("boolean", "TESTE_TOTAL", "$testeTotal")
    }

    // Chave de envio (upload key). A chave final do app fica com a Google (Play App Signing).
    // O workflow "loja" recria o ficheiro a partir dos segredos privados do GitHub.
    val keystorePath: String? = System.getenv("CONECTAR_KEYSTORE_PATH")
    val keystorePassword: String? = System.getenv("CONECTAR_UPLOAD_PASSWORD")
    signingConfigs {
        if (keystorePath != null && !keystorePassword.isNullOrEmpty()) {
            create("upload") {
                storeFile = file(keystorePath)
                storeType = "pkcs12"
                storePassword = keystorePassword
                keyAlias = "conectar-upload"
                keyPassword = keystorePassword
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("upload")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":core-translate"))
    implementation(project(":feature-keyboard"))
    implementation(project(":core-memory"))
    implementation(project(":feature-notify"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.billing)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
}
