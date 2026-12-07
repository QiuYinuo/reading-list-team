plugins { kotlin("jvm"); application }
dependencies {
    implementation(project(":shared"))
    implementation("io.ktor:ktor-server-netty:3.3.1")
    implementation("io.ktor:ktor-server-status-pages:3.3.1")
    implementation("org.xerial:sqlite-jdbc:3.50.3.0")
    runtimeOnly("ch.qos.logback:logback-classic:1.5.18")
}
application { mainClass.set("team.reading.server.MainKt") }
tasks.named<JavaExec>("run") { workingDir = rootProject.projectDir }

tasks.register<JavaExec>("benchmarkRecommendations") {
    group = "verification"
    description = "Measure the recommendation query with and without its SQLite index."
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("team.reading.server.RecommendationsBenchmarkKt")
    args(layout.buildDirectory.file("reports/performance/recommendations.csv").get().asFile.absolutePath)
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
