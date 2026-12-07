plugins {
 kotlin("jvm") version "2.2.21" apply false
 id("io.gitlab.arturbosch.detekt") version "1.23.8" apply false
}
allprojects { group = "team.reading"; version = "0.1.0-SNAPSHOT"; repositories { mavenCentral() } }
subprojects {
 apply(plugin = "org.jetbrains.kotlin.jvm")
 apply(plugin = "io.gitlab.arturbosch.detekt")
 extensions.configure<org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension> { jvmToolchain(17) }
 dependencies { "testImplementation"("org.junit.jupiter:junit-jupiter:5.13.4"); "testRuntimeOnly"("org.junit.platform:junit-platform-launcher:1.13.4") }
 tasks.withType<Test>().configureEach { useJUnitPlatform() }
}
