// Top-level build file where you can add configuration options common to all sub-projects/modules.
buildscript {
    repositories {
        google()
    }
    dependencies {
        /*
         * Overrides the D8/R8 that AGP 8.10.1 bundles (8.10.9). Gradle's conflict
         * resolution picks the higher version, so this is the whole mechanism.
         *
         * 8.10.x miscompiles `NowPlayingScreen`, which is large enough — 36
         * parameters, ~5,500 dex instructions, registers past v287 — to hit a
         * register-allocation bug in debug-mode dexing. Resolving phis at one of
         * the join points emits `const/16 v29, #int 48` over the register already
         * holding the `MeshPalette` from `rememberArtworkColors`, and the
         * `MeshGradientBackground` call downstream then reads it back as a
         * reference:
         *
         *   [0x116d] copy-reference v16<-v29 type=PositiveByteConstant
         *
         * ART's verifier rejects the whole class for that, so the dev build died
         * with a VerifyError the moment the player composed. The JVM bytecode
         * kotlinc produces is valid — the fault is entirely in the dex lowering,
         * and it is fixed as of 8.11.32. 8.13.x is the newest 8.x line, and also
         * the first to read Kotlin 2.3 @Metadata: 8.10.9 caps out at 2.2.0 and
         * warns "malformed kotlin.Metadata" on every class this project compiles.
         *
         * Only debug dexing is affected — release-mode allocation keeps the
         * palette in place, which is why prod builds were fine and only dev
         * crashed. Removable once AGP itself bundles something past 8.11.32.
         */
        classpath("com.android.tools:r8:8.13.23")
    }
}
// The phone APK and extension share a version name. The updater expects a numeric name,
// and Android requires a version code at least as high as the installed APK's.
extra["methVersionCode"] = providers.gradleProperty("methVersionCode").orNull?.let { value ->
    value.toIntOrNull()?.takeIf { it in 1..2_100_000_000 }
        ?: throw GradleException("methVersionCode must be a whole number from 1 to 2100000000.")
} ?: 72
extra["methVersionName"] = providers.gradleProperty("methVersionName").orNull?.also { version ->
    require(Regex("""[0-9]+\.[0-9]+\.[0-9]+""").matches(version)) {
        "methVersionName must use three numbers separated by dots, such as 0.0.5."
    }
} ?: "0.0.8"

// A beta suffix marks debug and release builds as older than the matching final release.
extra["methBetaSuffix"] = ""

plugins {
    id("com.android.application") version "8.10.1" apply false
    id("com.android.library") version "8.10.1" apply false
    id("org.jetbrains.kotlin.android") version "2.3.20" apply false
    id("org.jetbrains.kotlin.multiplatform") version "2.3.20" apply false
    id("org.jetbrains.kotlin.jvm") version "2.3.20" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.3.20" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.3.20" apply false
    id("org.jetbrains.compose") version "1.10.3" apply false
}

/*
 * Kilex Music: the key extension files (.kxt) are signed with, and that the app checks them
 * against before loading one — an extension is code that runs inside the app, so only ours
 * may. Made once per machine into `extension-signing.key` (gitignored, like the keystore);
 * keep that file to sign updates the same installs accept. The app carries only the public half.
 */
val kilexExtensionKey: Lazy<java.security.KeyPair> = lazy {
    val file = rootProject.file("extension-signing.key")
    val keys = java.security.KeyFactory.getInstance("EC")
    val b64 = java.util.Base64.getDecoder()
    if (!file.exists()) {
        val pair = java.security.KeyPairGenerator.getInstance("EC")
            .apply { initialize(java.security.spec.ECGenParameterSpec("secp256r1")) }
            .generateKeyPair()
        val enc = java.util.Base64.getEncoder()
        file.writeText(enc.encodeToString(pair.private.encoded) + "\n" + enc.encodeToString(pair.public.encoded) + "\n")
        logger.lifecycle("Made a new extension signing key: ${file.path} (keep it; it stays out of git)")
    }
    val (private, public) = file.readLines().filter { it.isNotBlank() }
    java.security.KeyPair(
        keys.generatePublic(java.security.spec.X509EncodedKeySpec(b64.decode(public))),
        keys.generatePrivate(java.security.spec.PKCS8EncodedKeySpec(b64.decode(private))),
    )
}
extra["kilexExtensionKey"] = kilexExtensionKey
