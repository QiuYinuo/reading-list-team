plugins {
    `java-library`
    kotlin("jvm")
    kotlin("plugin.serialization") version "2.2.21"
}

dependencies {
    api("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
}
