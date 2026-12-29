import java.net.URI
import java.util.Base64
import java.util.Properties
import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  // alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

fun envOrProperty(name: String): String {
  val fromEnv = providers.environmentVariable(name).orNull?.trim().orEmpty()
  if (fromEnv.isNotEmpty()) return fromEnv
  val fromGradle = providers.gradleProperty(name).orNull?.trim().orEmpty()
  if (fromGradle.isNotEmpty()) return fromGradle
  val envFile = rootProject.file(".env")
  if (envFile.exists()) {
    val props = Properties()
    envFile.inputStream().use { props.load(it) }
    val fromDotEnv = props.getProperty(name)?.trim().orEmpty()
    if (fromDotEnv.isNotEmpty()) return fromDotEnv
  }
  return ""
}

val approvedSupabaseHost = "vdumcpaxmdgjzmfxeplu.supabase.co"
val officialPrivacyPolicyUrl = "https://shubhodayam.prodxstore.com/privacy-policy"
val officialTermsUrl = "https://shubhodayam.prodxstore.com/terms"
val officialSupportUrl = "https://shubhodayam.prodxstore.com/support"
val officialDataDeletionUrl = "https://shubhodayam.prodxstore.com/data-deletion"
val officialSupportEmail = "prodxstoresupport@gmail.com"

fun cleanConfigValue(raw: String): String =
  raw.trim().trim('"', '\'').trim()

val uuidPlaceholderPattern =
  Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
val publishableKeyPattern = Regex("^sb_publishable_[A-Za-z0-9_-]{16,}$")
val jwtShapePattern = Regex("^[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+$")

fun isPlaceholderValue(raw: String): Boolean {
  val cleaned = cleanConfigValue(raw)
  return cleaned.isEmpty() ||
    cleaned.startsWith("MY_", ignoreCase = true) ||
    cleaned.startsWith("YOUR_", ignoreCase = true) ||
    cleaned.startsWith("REPLACE_", ignoreCase = true) ||
    uuidPlaceholderPattern.matches(cleaned) ||
    (cleaned.startsWith("<") && cleaned.endsWith(">"))
}

fun parseApprovedHttpsOrigin(raw: String): String? {
  val cleaned = cleanConfigValue(raw).trimEnd('/')
  if (isPlaceholderValue(cleaned)) return null
  val uri = runCatching { URI(cleaned) }.getOrNull() ?: return null
  if (!"https".equals(uri.scheme, ignoreCase = true)) return null
  if (uri.userInfo != null) return null
  if (!approvedSupabaseHost.equals(uri.host, ignoreCase = true)) return null
  if (uri.port != -1 && uri.port != 443) return null
  if (!uri.rawPath.isNullOrEmpty() && uri.rawPath != "/") return null
  if (uri.rawQuery != null || uri.rawFragment != null) return null
  return "https://$approvedSupabaseHost"
}

fun resolveApprovedFunctionUrl(explicit: String, approvedBaseOrigin: String, expectedPath: String): String {
  val cleaned = cleanConfigValue(explicit).trimEnd('/')
  if (isPlaceholderValue(cleaned)) {
    return if (approvedBaseOrigin.isNotEmpty()) "$approvedBaseOrigin$expectedPath" else ""
  }
  val candidate = if (
    cleaned.startsWith("functions/", ignoreCase = true) ||
    cleaned.startsWith("/functions/", ignoreCase = true)
  ) {
    if (approvedBaseOrigin.isNotEmpty()) "$approvedBaseOrigin/${cleaned.trimStart('/')}" else cleaned
  } else {
    cleaned
  }
  val uri = runCatching { URI(candidate) }.getOrNull() ?: return candidate
  return if (
    "https".equals(uri.scheme, ignoreCase = true) &&
    uri.userInfo == null &&
    approvedSupabaseHost.equals(uri.host, ignoreCase = true) &&
    (uri.port == -1 || uri.port == 443) &&
    uri.rawPath == expectedPath &&
    uri.rawQuery == null &&
    uri.rawFragment == null
  ) {
    "https://$approvedSupabaseHost$expectedPath"
  } else {
    candidate
  }
}

fun isValidApprovedFunctionUrl(url: String, expectedPath: String): Boolean {
  val uri = runCatching { URI(url) }.getOrNull() ?: return false
  return "https".equals(uri.scheme, ignoreCase = true) &&
    uri.userInfo == null &&
    approvedSupabaseHost.equals(uri.host, ignoreCase = true) &&
    (uri.port == -1 || uri.port == 443) &&
    uri.rawPath == expectedPath &&
    uri.rawQuery == null &&
    uri.rawFragment == null
}

fun rejectedSecretKeyReason(raw: String): String? {
  val cleaned = cleanConfigValue(raw)
  val lower = cleaned.lowercase()
  return when {
    lower.startsWith("sb_secret_") -> "prefix sb_secret_"
    lower.startsWith("sk-") -> "prefix sk-"
    lower.startsWith("sk_") -> "prefix sk_"
    lower.startsWith("aizasy") -> "prefix AIzaSy"
    lower.startsWith("ghp_") -> "prefix ghp_"
    lower.startsWith("akia") -> "prefix AKIA"
    lower.contains("service_role") -> "contains service_role"
    lower.contains("private key") -> "contains private key"
    jwtShapePattern.matches(cleaned) -> {
      val role = runCatching {
        val payload = cleaned.split('.')[1]
        val json = String(Base64.getUrlDecoder().decode(payload), Charsets.UTF_8)
        Regex("\"role\"\\s*:\\s*\"([^\"]+)\"").find(json)?.groupValues?.getOrNull(1)?.lowercase()
      }.getOrNull()
      if (role == "service_role" || role == "admin" || role == "supabase_admin") "JWT role=$role" else null
    }
    else -> null
  }
}

fun isRejectedSecretKey(raw: String): Boolean = rejectedSecretKeyReason(raw) != null

fun isValidPublicSupabaseKey(raw: String): Boolean {
  val cleaned = cleanConfigValue(raw)
  if (isPlaceholderValue(cleaned) || isRejectedSecretKey(cleaned)) return false
  if (publishableKeyPattern.matches(cleaned)) return true
  if (jwtShapePattern.matches(cleaned)) {
    val role = runCatching {
      val payload = cleaned.split('.')[1]
      val json = String(Base64.getUrlDecoder().decode(payload), Charsets.UTF_8)
      Regex("\"role\"\\s*:\\s*\"([^\"]+)\"").find(json)?.groupValues?.getOrNull(1)?.lowercase()
    }.getOrNull()
    return role == "anon"
  }
  return false
}

fun resolveLegalHttpsUrl(raw: String, fallback: String): String {
  val cleaned = cleanConfigValue(raw)
  if (isPlaceholderValue(cleaned)) return fallback
  val uri = runCatching { URI(cleaned) }.getOrNull() ?: return fallback
  if (!"https".equals(uri.scheme, ignoreCase = true) || uri.userInfo != null || uri.host.isNullOrBlank()) {
    return fallback
  }
  return cleaned
}

fun quoteBuildConfig(value: String): String =
  "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""

val admobAppIdPattern = Regex("^ca-app-pub-[0-9]{16}~[0-9]{10}$")
val googleTestAdMobAppId = "ca-app-pub-3940256099942544~3347511713"
val googleTestAdMobBannerUnitId = "ca-app-pub-3940256099942544/9214589741"
val googleTestAdMobInterstitialUnitId = "ca-app-pub-3940256099942544/1033173712"
val googleTestAdMobNativeUnitId = "ca-app-pub-3940256099942544/2247696110"
val unconfiguredReleasePlaceholderAppId = "ca-app-pub-0000000000000000~0000000000"
val configuredAdMobAppId = envOrProperty("ADMOB_APP_ID")
  .takeIf { admobAppIdPattern.matches(it) && it != googleTestAdMobAppId }


android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.spk.shubhodaya"
    minSdk = 24
    targetSdk = 36
    // Proposed for first public Play release — confirm strictly greater than Play Console upload history.
    versionCode = 3
    versionName = "1.0.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    // Public HTTPS Supabase backend configuration.
    // Default endpoints derive cleanly from SUPABASE_URL when overrides are blank.
    // Private Gemini, Cricket, and YouTube API keys remain strictly on the backend and are NEVER shipped in release APKs.
    val rawSupabaseUrl = cleanConfigValue(envOrProperty("SUPABASE_URL")).trimEnd('/')
    val approvedSupabaseOrigin = parseApprovedHttpsOrigin(rawSupabaseUrl).orEmpty()
    val rawAnonKey = cleanConfigValue(envOrProperty("SUPABASE_ANON_KEY"))
    val anonKeyRejectionReason = rejectedSecretKeyReason(rawAnonKey)
    val requireConnectedBackend = cleanConfigValue(envOrProperty("REQUIRE_CONNECTED_BACKEND")).equals("true", ignoreCase = true)
    val isReleaseOrBundleTask = gradle.startParameter.taskNames.any {
      it.contains("release", ignoreCase = true) || it.contains("bundle", ignoreCase = true)
    }
    if (anonKeyRejectionReason != null) {
      val msg =
        "SUPABASE_ANON_KEY must NOT be a secret or service-role key ($anonKeyRejectionReason). " +
        "Replace it in the AI Studio Secrets panel or CI Secrets with the public anon or sb_publishable_* key from Supabase Project Settings > API."
      check(!requireConnectedBackend && !isReleaseOrBundleTask) { msg }
      logger.error("SECURITY WARNING: $msg Stripping SUPABASE_ANON_KEY to empty string for this offline debug build.")
    }

    val resolvedLiveStatusUrl = resolveApprovedFunctionUrl(
      envOrProperty("LIVE_STATUS_URL"), approvedSupabaseOrigin, "/functions/v1/live-status"
    )
    val resolvedAiProxyUrl = resolveApprovedFunctionUrl(
      envOrProperty("AI_PROXY_URL"), approvedSupabaseOrigin, "/functions/v1/ai-proxy"
    )
    val resolvedCricketProxyUrl = resolveApprovedFunctionUrl(
      envOrProperty("CRICKET_PROXY_URL"), approvedSupabaseOrigin, "/functions/v1/cricket-proxy"
    )
    val resolvedDeleteAccountUrl = resolveApprovedFunctionUrl(
      envOrProperty("DELETE_ACCOUNT_URL"), approvedSupabaseOrigin, "/functions/v1/delete-account"
    )
    val resolvedBillingVerifyUrl = resolveApprovedFunctionUrl(
      envOrProperty("BILLING_VERIFY_URL"), approvedSupabaseOrigin, "/functions/v1/billing-verify"
    )
    val resolvedBillingStatusUrl = resolveApprovedFunctionUrl(
      envOrProperty("BILLING_STATUS_URL"), approvedSupabaseOrigin, "/functions/v1/billing-status"
    )
    if (requireConnectedBackend) {
      check(approvedSupabaseOrigin.isNotEmpty()) {
        "REQUIRE_CONNECTED_BACKEND=true requires SUPABASE_URL to be https://$approvedSupabaseHost with no credentials, port, or path."
      }
      check(isValidPublicSupabaseKey(rawAnonKey)) {
        "REQUIRE_CONNECTED_BACKEND=true requires a valid public Supabase publishable key or legacy anon JWT."
      }
      check(isValidApprovedFunctionUrl(resolvedAiProxyUrl, "/functions/v1/ai-proxy")) {
        "REQUIRE_CONNECTED_BACKEND=true requires a valid HTTPS AI_PROXY_URL on $approvedSupabaseHost/functions/v1/ai-proxy."
      }
      check(isValidApprovedFunctionUrl(resolvedCricketProxyUrl, "/functions/v1/cricket-proxy")) {
        "REQUIRE_CONNECTED_BACKEND=true requires a valid HTTPS CRICKET_PROXY_URL on $approvedSupabaseHost/functions/v1/cricket-proxy."
      }
      check(isValidApprovedFunctionUrl(resolvedLiveStatusUrl, "/functions/v1/live-status")) {
        "REQUIRE_CONNECTED_BACKEND=true requires a valid HTTPS LIVE_STATUS_URL on $approvedSupabaseHost/functions/v1/live-status."
      }
    }

    val safeAnonKey = if (anonKeyRejectionReason == null && isValidPublicSupabaseKey(rawAnonKey)) rawAnonKey else ""
    val safePrivacyUrl = resolveLegalHttpsUrl(envOrProperty("PRIVACY_POLICY_URL"), officialPrivacyPolicyUrl)
    val safeTermsUrl = resolveLegalHttpsUrl(envOrProperty("TERMS_URL"), officialTermsUrl)
    val safeSupportUrl = resolveLegalHttpsUrl(envOrProperty("SUPPORT_URL"), officialSupportUrl)
    val safeDataDeletionUrl = resolveLegalHttpsUrl(envOrProperty("DATA_DELETION_URL"), officialDataDeletionUrl)
    val safeSupportEmail = cleanConfigValue(envOrProperty("SUPPORT_EMAIL")).let {
      if (!isPlaceholderValue(it) && it.contains("@")) it else officialSupportEmail
    }

    buildConfigField("String", "SUPABASE_URL", quoteBuildConfig(approvedSupabaseOrigin))
    buildConfigField("String", "SUPABASE_ANON_KEY", quoteBuildConfig(safeAnonKey))
    buildConfigField("String", "LIVE_STATUS_URL", quoteBuildConfig(if (isValidApprovedFunctionUrl(resolvedLiveStatusUrl, "/functions/v1/live-status")) resolvedLiveStatusUrl else ""))
    buildConfigField("String", "AI_PROXY_URL", quoteBuildConfig(if (isValidApprovedFunctionUrl(resolvedAiProxyUrl, "/functions/v1/ai-proxy")) resolvedAiProxyUrl else ""))
    buildConfigField("String", "CRICKET_PROXY_URL", quoteBuildConfig(if (isValidApprovedFunctionUrl(resolvedCricketProxyUrl, "/functions/v1/cricket-proxy")) resolvedCricketProxyUrl else ""))
    buildConfigField("String", "DELETE_ACCOUNT_URL", quoteBuildConfig(if (isValidApprovedFunctionUrl(resolvedDeleteAccountUrl, "/functions/v1/delete-account")) resolvedDeleteAccountUrl else ""))
    buildConfigField("String", "BILLING_VERIFY_URL", quoteBuildConfig(if (isValidApprovedFunctionUrl(resolvedBillingVerifyUrl, "/functions/v1/billing-verify")) resolvedBillingVerifyUrl else ""))
    buildConfigField("String", "BILLING_STATUS_URL", quoteBuildConfig(if (isValidApprovedFunctionUrl(resolvedBillingStatusUrl, "/functions/v1/billing-status")) resolvedBillingStatusUrl else ""))
    buildConfigField("String", "PRIVACY_POLICY_URL", quoteBuildConfig(safePrivacyUrl))
    buildConfigField("String", "TERMS_URL", quoteBuildConfig(safeTermsUrl))
    buildConfigField("String", "SUPPORT_URL", quoteBuildConfig(safeSupportUrl))
    buildConfigField("String", "DATA_DELETION_URL", quoteBuildConfig(safeDataDeletionUrl))
    buildConfigField("String", "SUPPORT_EMAIL", quoteBuildConfig(safeSupportEmail))
    buildConfigField("boolean", "CONNECTED_BACKEND_REQUIRED", requireConnectedBackend.toString())
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = System.getenv("KEY_ALIAS") ?: "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      manifestPlaceholders["admobAppId"] = configuredAdMobAppId ?: unconfiguredReleasePlaceholderAppId
      buildConfigField("boolean", "ADMOB_RELEASE_APP_CONFIGURED", (configuredAdMobAppId != null).toString())
      buildConfigField("String", "ADMOB_APP_ID", quoteBuildConfig(configuredAdMobAppId.orEmpty()))
      buildConfigField("String", "ADMOB_BANNER_UNIT_ID", quoteBuildConfig(envOrProperty("ADMOB_BANNER_UNIT_ID")))
      buildConfigField("String", "ADMOB_INTERSTITIAL_UNIT_ID", quoteBuildConfig(envOrProperty("ADMOB_INTERSTITIAL_UNIT_ID")))
      buildConfigField("String", "ADMOB_NATIVE_UNIT_ID", quoteBuildConfig(envOrProperty("ADMOB_NATIVE_UNIT_ID")))
      // Security: Never embed private Gemini, Cricket, or YouTube API keys in release APK/AAB files.
      buildConfigField("String", "GEMINI_API_KEY", "\"\"")
      buildConfigField("String", "CRICKET_API_KEY", "\"\"")
      buildConfigField("String", "YOUTUBE_API_KEY", "\"\"")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Debug builds MUST exclusively use official Google test AdMob IDs; ignore configured production IDs.
      manifestPlaceholders["admobAppId"] = googleTestAdMobAppId
      buildConfigField("boolean", "ADMOB_RELEASE_APP_CONFIGURED", "false")
      buildConfigField("String", "ADMOB_APP_ID", quoteBuildConfig(googleTestAdMobAppId))
      buildConfigField("String", "ADMOB_BANNER_UNIT_ID", quoteBuildConfig(googleTestAdMobBannerUnitId))
      buildConfigField("String", "ADMOB_INTERSTITIAL_UNIT_ID", quoteBuildConfig(googleTestAdMobInterstitialUnitId))
      buildConfigField("String", "ADMOB_NATIVE_UNIT_ID", quoteBuildConfig(googleTestAdMobNativeUnitId))
      // Optional debug-only local dev keys; omitted entirely from release builds.
      buildConfigField("String", "GEMINI_API_KEY", quoteBuildConfig(envOrProperty("GEMINI_API_KEY")))
      buildConfigField("String", "CRICKET_API_KEY", quoteBuildConfig(envOrProperty("CRICKET_API_KEY")))
      buildConfigField("String", "YOUTUBE_API_KEY", quoteBuildConfig(envOrProperty("YOUTUBE_API_KEY")))
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      // Preserve AI Studio signing when supplied; otherwise use Android Gradle default debug signing.
      if (rootProject.file("debug.keystore").isFile) {
        signingConfig = signingConfigs.getByName("debugConfig")
      } else {
        signingConfig = signingConfigs.getByName("debug")
      }
    }
  }
  compileOptions {
    isCoreLibraryDesugaringEnabled = true
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// while isolating build-type-specific AdMob and private API key fields above.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.addAll(
    listOf(
      "FIREBASE_APPCHECK_DEBUG_TOKEN",
      "GEMINI_API_KEY",
      "CRICKET_API_KEY",
      "YOUTUBE_API_KEY",
      "SUPABASE_URL",
      "SUPABASE_ANON_KEY",
      "LIVE_STATUS_URL",
      "AI_PROXY_URL",
      "CRICKET_PROXY_URL",
      "DELETE_ACCOUNT_URL",
      "BILLING_VERIFY_URL",
      "BILLING_STATUS_URL",
      "REQUIRE_CONNECTED_BACKEND",
      "ADMOB_APP_ID",
      "ADMOB_BANNER_UNIT_ID",
      "ADMOB_INTERSTITIAL_UNIT_ID",
      "ADMOB_NATIVE_UNIT_ID",
      "PRIVACY_POLICY_URL",
      "TERMS_URL",
      "SUPPORT_URL",
      "DATA_DELETION_URL",
      "SUPPORT_EMAIL"
    )
  )
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// The festival and muhurtham files in /data are edited by hand; copy them into the app's assets on every build.
abstract class CopyFestivalData : DefaultTask() {
  @get:InputFiles abstract val sources: ConfigurableFileCollection
  @get:OutputDirectory abstract val outputDir: DirectoryProperty

  @TaskAction
  fun copy() {
    val target = outputDir.get().asFile.resolve("app_data")
    target.deleteRecursively()
    target.mkdirs()
    sources.forEach { it.copyTo(target.resolve(it.name)) }
  }
}

val copyFestivalData = tasks.register<CopyFestivalData>("copyFestivalData") {
  sources.from(
    rootProject.files(
      "data/festivalRules.ts",
      "data/fixedFestivals.ts",
      "data/festivalOverrides.ts",
      "data/muhurthaRules.ts",
      "data/muhurthams.ts",
      "data/invitationTemplates.ts"
    )
  )
}

androidComponents {
  onVariants { variant ->
    variant.sources.assets?.addGeneratedSourceDirectory(copyFestivalData, CopyFestivalData::outputDir)
  }
}

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  coreLibraryDesugaring(libs.desugar.jdk.libs)
  implementation(platform(libs.androidx.compose.bom))
  // Unused Firebase/Room/CameraX dependencies are commented out to shrink APK size and avoid unused SDK bloat.
  // implementation(platform(libs.firebase.bom))
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.core.splashscreen)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  // implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.media3.exoplayer)
  implementation(libs.androidx.media3.exoplayer.hls)
  implementation(libs.androidx.media3.session)
  implementation(libs.androidx.work.runtime.ktx)
  // implementation(libs.androidx.room.ktx)
  // implementation(libs.androidx.room.runtime)
  // implementation(libs.coil.compose)
  implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  // Uncomment to use Firestore:
  // implementation(libs.firebase.firestore)

  // Uncomment ALL FOUR of the following dependencies together to use Firebase Auth and Google
  // Sign-In via Credential Manager:
  // implementation(libs.firebase.auth)
  // implementation(libs.androidx.credentials)
  // implementation(libs.androidx.credentials.play.services)
  // implementation(libs.googleid)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.logging.interceptor)
  implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  implementation(libs.android.youtube.player)
  implementation(libs.play.services.ads)
  implementation(libs.user.messaging.platform)
  implementation(libs.billing.ktx)
  // implementation(libs.play.services.location)
  implementation(libs.retrofit)
  implementation(libs.astronomy)
  implementation(libs.zxing.core)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.androidx.work.testing)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  // "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}
