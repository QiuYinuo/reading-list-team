plugins { kotlin("jvm"); application }
dependencies { implementation(project(":shared")); implementation("io.ktor:ktor-client-cio:3.3.1")
 runtimeOnly("org.slf4j:slf4j-nop:2.0.17")
 testImplementation("io.ktor:ktor-client-mock:3.3.1") }
application { mainClass.set("team.reading.client.MainKt") }
