plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.orfeu"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.orfeu"
        minSdk = 26
        targetSdk = 35
        // No GitHub Actions cada APK novo ganha um número maior (instala por cima do anterior).
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        // A versão vem da tag (v1.2.0 vira 1.2.0) no workflow de lançamento.
        versionName = System.getenv("ORFEU_VERSAO") ?: rootProject.file("versao.txt").takeIf { it.exists() }?.readText()?.trim()?.ifEmpty { null } ?: "0.1.0"
        // Commit de onde o APK saiu (o GitHub Actions informa): o app de teste compara com o APK de teste publicado.
        val commit = System.getenv("GITHUB_SHA").orEmpty().filter { it in '0'..'9' || it in 'a'..'f' }.take(40)
        buildConfigField("String", "COMMIT", "\"$commit\"")
    }

    // Chave de teste: fica fora do repositório (ele é público). No GitHub Actions ela é criada uma vez
    // e guardada no cache, para cada APK novo instalar por cima do anterior. Sem ela, usa a chave de debug.
    val chave = file("orfeu-teste.jks")
    // Chave final (opcional): o workflow de lançamento monta o arquivo a partir do segredo ORFEU_CHAVE_B64.
    val chaveFinal = System.getenv("ORFEU_CHAVE_FINAL")?.let { file(it) }?.takeIf { it.exists() }
    signingConfigs {
        if (chaveFinal != null) {
            create("final") {
                storeFile = chaveFinal
                storePassword = System.getenv("ORFEU_CHAVE_SENHA")
                keyAlias = System.getenv("ORFEU_CHAVE_ALIAS") ?: "orfeu"
                keyPassword = System.getenv("ORFEU_CHAVE_SENHA")
            }
        }
        if (chave.exists()) {
            create("teste") {
                storeFile = chave
                storePassword = System.getenv("ORFEU_SENHA") ?: "orfeuteste"
                keyAlias = "orfeu"
                keyPassword = System.getenv("ORFEU_SENHA") ?: "orfeuteste"
            }
        }
    }

    buildTypes {
        debug {
            if (chave.exists()) signingConfig = signingConfigs.getByName("teste")
            applicationIdSuffix = ".teste"
            versionNameSuffix = "-teste"
        }
        release {
            isMinifyEnabled = false
            signingConfig = when {
                chaveFinal != null -> signingConfigs.getByName("final")
                chave.exists() -> signingConfigs.getByName("teste")
                else -> signingConfigs.getByName("debug")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    lint {
        // O APK de teste não deve deixar de sair por um aviso do lint.
        abortOnError = false
        checkReleaseBuilds = false
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jsoup:jsoup:1.18.3")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.pierfrancescosoffritti.androidyoutubeplayer:core:13.1.0")
    // Texto dos PDFs de cifra (com a posição de cada letra), sem internet. Apache 2.0.
    // A BouncyCastle (~8 MB) só serve para PDF assinado/cifrado com certificado: fica de fora.
    implementation("com.tom-roush:pdfbox-android:2.0.27.0") {
        exclude(group = "org.bouncycastle")
    }
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    // org.json de verdade nos testes (o do Android nos testes de unidade é vazio)
    testImplementation("org.json:json:20240303")
    // PDFBox normal (a mesma base da PdfBox-Android) para ler o PDF sintético nos testes do conversor
    testImplementation("org.apache.pdfbox:pdfbox:2.0.32")
}
