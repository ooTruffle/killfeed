plugins {
    id("org.jetbrains.kotlin.jvm") version "2.4.10"
    // OneConfig V1 HUDs render with Compose; needed to override Hud#Content (see KillFeedHud)
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.10"
    id("net.fabricmc.fabric-loom-remap") version "1.17-SNAPSHOT"
    id("ploceus") version "1.17-SNAPSHOT"
    id("dev.deftu.gradle.bloom") version "0.2.0"
}

ploceus {
    setIntermediaryGeneration(2)
}

val modId = "killfeed"
val modName = "Kill Feed"
val modVersion = "1.1.0"
val mcVersion = "1.8.9"
val loaderVersion = "0.19.5"
val oslVersion = "0.21.0"
// Same OneConfig version Slumber Caps and LuckyUtils build their Compose HUDs against.
val oneconfigVersion = "1.6.0"
val javaVersion = 25

configurations.configureEach {
    exclude(group = "org.lwjgl.lwjgl")
    // OneConfig 1.6.0 depends on lwjgl-stb natives that aren't on Mojang's repo; it bundles them itself at runtime
    exclude(group = "org.lwjgl", module = "lwjgl-stb")
}

version = "$modVersion+$mcVersion"
group = "com.ootruffle"
base.archivesName.set(modId)

repositories {
    mavenCentral()
    google()

    // Hosts the Compose/androidx tree OneConfig's "-ornithe" artifact pulls in.
    maven("https://maven.cloverclient.com/releases")
    maven("https://repo.papermc.io/repository/maven-public/")

    maven("https://maven.fabricmc.net/")
    maven("https://repo.polyfrost.org/releases")
    maven("https://repo.polyfrost.org/snapshots")
    maven("https://repo.hypixel.net/repository/Hypixel/") {
        content { includeGroupAndSubgroups("net.hypixel") }
    }
}

dependencies {
    minecraft("com.mojang:minecraft:$mcVersion")
    mappings(ploceus.mcpMappings("stable", "1.8.9", "22"))

    modImplementation("net.fabricmc:fabric-loader:$loaderVersion")
    ploceus.dependOsl(oslVersion)

    modImplementation("org.polyfrost.oneconfig:$mcVersion-ornithe:$oneconfigVersion")
    for (module in arrayOf("commands", "config", "config-impl", "events", "internal", "ui", "utils", "hud")) {
        implementation("org.polyfrost.oneconfig:$module:$oneconfigVersion")
    }

    // Dev runs only: the Hypixel Mod API platform mod. Released builds use the copy bundled in OneConfig.
    modLocalRuntime("org.polyfrost:mod-api-fabric:1.0.2+build.2+mc$mcVersion")

    // Unit tests for the kill-message parser (pure Java, no game needed). Run with: gradlew test
    testImplementation(platform("org.junit:junit-bom:5.12.2"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("passed", "skipped", "failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

// Dev runs only: src/dev/resources holds a placeholder mod that provides the "oneconfig" and "osl" ids
// (in dev they're "oneconfigv1" and separate osl-* modules). It goes on the run classpath, never in the jar.
val devShim = sourceSets.create("dev") {
    // The in-game self-test (src/dev/java) compiles against the mod and the game.
    compileClasspath += sourceSets.main.get().output + sourceSets.main.get().compileClasspath
}

loom {
    fabricModJsonPath = rootProject.file("src/main/resources/fabric.mod.json")

    runConfigs.all {
        runDirectory = rootProject.file("run")
    }

    runConfigs.remove(runConfigs["server"])

    // gradlew runSelfTest: the in-game self-test (see src/dev/java/.../SelfTest.java).
    runs {
        create("selfTest") {
            inherit(runs["client"])
            configName = "Kill Feed Self-Test"
            vmArg("-Dkillfeed.selftest=true")
        }
    }
}

java {
    withSourcesJar()
    sourceCompatibility = JavaVersion.toVersion(javaVersion)
    targetCompatibility = JavaVersion.toVersion(javaVersion)

    toolchain {
        vendor = JvmVendorSpec.ADOPTIUM
        languageVersion.set(JavaLanguageVersion.of(javaVersion))
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(javaVersion)
    options.encoding = "UTF-8"
}

kotlin {
    jvmToolchain(javaVersion)
}

bloom {
    replacement("@MOD_ID@", modId)
    replacement("@MOD_NAME@", modName)
    replacement("@MOD_VERSION@", modVersion)
}

tasks.processResources {
    val props = mapOf(
        "mod_id" to modId,
        "mod_name" to modName,
        "mod_version" to modVersion,
        "loader_version" to loaderVersion,
        "osl_version" to oslVersion,
        "oneconfig_version" to oneconfigVersion,
        "java_version" to javaVersion.toString()
    )
    inputs.properties(props)
    filesMatching(listOf("fabric.mod.json", "mixins.$modId.json")) {
        expand(props)
    }
}

// Dev runs only: OneConfig draws HUD text with LWJGL's STB fonts. Released OneConfig bundles them, but in dev only
// Pylon's LWJGL 3.4.3 core is there, so HUDs fail to lay out. A detached configuration skips the global
// lwjgl-stb exclude above and never reaches the jar.
val devLwjglStb = configurations.detachedConfiguration(
    dependencies.create("org.lwjgl:lwjgl-stb:3.4.3"),
    dependencies.create("org.lwjgl:lwjgl-stb:3.4.3:natives-windows"),
).apply { isTransitive = false }

tasks.named<JavaExec>("runClient") {
    classpath(devShim.output, devLwjglStb)
}

tasks.named<JavaExec>("runSelfTest") {
    classpath(devShim.output, devLwjglStb)
    group = "verification"
    description = "Starts the game, runs the in-game Kill Feed self-test and fails if any check fails."
    val report = rootProject.file("run/killfeed-selftest.txt")
    doFirst { report.delete() }
    doLast {
        if (!report.exists()) throw GradleException("Self-test wrote no report; see the game log.")
        val text = report.readText()
        println(text)
        if (!text.contains("RESULT: PASSED")) throw GradleException("Kill Feed self-test failed, see run/killfeed-selftest.txt")
    }
}
