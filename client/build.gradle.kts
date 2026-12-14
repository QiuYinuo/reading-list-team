plugins { kotlin("jvm"); application }
dependencies { implementation(project(":shared")); implementation("io.ktor:ktor-client-cio:3.3.1")
 runtimeOnly("org.slf4j:slf4j-nop:2.0.17")
 testImplementation("io.ktor:ktor-client-mock:3.3.1") }
application { mainClass.set("team.reading.client.MainKt") }

val backendIntegrationTest by tasks.registering(Exec::class) {
    group = "verification"
    description = "Exercise real server/client JVM processes and isolated SQLite, including restart persistence."
    dependsOn(":server:installDist", "installDist")
    workingDir(rootProject.projectDir)
    val report = layout.buildDirectory.file("reports/backend-integration/results.txt")
    commandLine(providers.gradleProperty("integrationPython").getOrElse("python"),
        "scripts/integration_test.py", "--report", report.get().asFile.absolutePath)
}

// The distribution keeps dependency jars beside the executable application jar.
tasks.jar {
    doFirst {
        manifest.attributes(
            "Main-Class" to application.mainClass.get(),
            "Class-Path" to configurations.runtimeClasspath.get().files.joinToString(" ") { it.name }
        )
    }
}
