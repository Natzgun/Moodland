plugins {
    application
    alias(libs.plugins.shadow)
}

group = "com.moodland"
version = "1.0.0"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(libs.versions.java.get())
    }
}

/*
 * JavaFX ships native code per OS. The single JAR bundles one native set per operating system
 * (natives of x64 and ARM builds share file names, so only one architecture per OS fits).
 * Default: Windows x64, Linux x64 and macOS Apple Silicon. Other targets, e.g. Intel Macs:
 *   ./gradlew shadowJar -PjavafxPlatforms=mac
 */
val javafxModules = listOf("base", "graphics", "controls")
val javafxPlatforms = providers.gradleProperty("javafxPlatforms")
    .map { it.split(",").map(String::trim) }
    .getOrElse(listOf("win", "linux", "mac-aarch64"))

dependencies {
    javafxModules.forEach { module ->
        javafxPlatforms.forEach { platform ->
            implementation("org.openjfx:javafx-$module:${libs.versions.javafx.get()}:$platform") {
                isTransitive = false
            }
        }
    }
    implementation(libs.atlantafx) { exclude(group = "org.openjfx") }
    implementation(libs.ikonli.javafx)
    implementation(libs.ikonli.feather)
    implementation(libs.jackson.databind)
    implementation(libs.oshi.core)
    runtimeOnly(libs.slf4j.nop)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.launcher)
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.addAll(listOf("-Xlint:all,-serial,-processing,-missing-explicit-ctor", "-Werror"))
}

application {
    mainClass = "com.moodland.Launcher"
    applicationDefaultJvmArgs = listOf("--enable-native-access=ALL-UNNAMED")
}

tasks.test {
    useJUnitPlatform()
    jvmArgs("--enable-native-access=ALL-UNNAMED")
}

tasks.named<JavaExec>("run") {
    // Forward -Dmoodland.home / -Dmoodland.minecraft from the Gradle command line.
    systemProperties(providers.systemPropertiesPrefixedBy("moodland.").get())
}

tasks.jar {
    archiveClassifier = "plain"
}

tasks.shadowJar {
    archiveBaseName = "moodland"
    archiveClassifier = ""
    mergeServiceFiles()
    exclude("module-info.class", "META-INF/versions/*/module-info.class", "META-INF/*.SF", "META-INF/*.RSA", "META-INF/*.DSA")
    manifest {
        attributes(
            "Main-Class" to "com.moodland.Launcher",
            "Implementation-Title" to "Moodland",
            "Implementation-Version" to project.version,
            "Enable-Native-Access" to "ALL-UNNAMED",
        )
    }
}

tasks.assemble {
    dependsOn(tasks.shadowJar)
}
