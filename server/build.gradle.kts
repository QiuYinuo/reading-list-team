plugins { kotlin("jvm"); application }
dependencies { implementation(project(":shared")); implementation("io.ktor:ktor-server-netty:3.3.1")
 implementation("org.xerial:sqlite-jdbc:3.50.3.0")
 testImplementation("io.ktor:ktor-server-test-host:3.3.1") }
application { mainClass.set("team.reading.server.MainKt") }

// The distribution keeps dependency jars beside the executable application jar.
tasks.jar {
    doFirst {
        manifest.attributes(
            "Main-Class" to application.mainClass.get(),
            "Class-Path" to configurations.runtimeClasspath.get().files.joinToString(" ") { it.name }
        )
    }
}
