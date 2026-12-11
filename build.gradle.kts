plugins {
    id("java")
    id("application")
    id("com.github.johnrengelman.shadow") version "8.1.1"
}

application {
    mainClass.set("burp.Main")
}

repositories {
    mavenCentral()
}

dependencies {
    compileOnly("net.portswigger.burp.extensions:montoya-api:2025.12")

    implementation(platform("io.modelcontextprotocol.sdk:mcp-bom:1.0.0"))
    implementation("io.modelcontextprotocol.sdk:mcp")
    implementation("org.eclipse.jetty.ee10:jetty-ee10-servlet:12.1.7")
    implementation("org.eclipse.jetty:jetty-server:12.1.7")
    implementation("com.fasterxml.jackson.core:jackson-databind:2.21.1")
    implementation("com.google.guava:guava:33.5.0-jre")
    implementation("org.slf4j:slf4j-nop:2.0.17")
    implementation("org.xerial:sqlite-jdbc:3.47.1.0")

    testImplementation("org.junit.jupiter:junit-jupiter:5.10.0")
    testImplementation("org.mockito:mockito-core:5.14.2")
}

tasks.withType<JavaCompile> {
    sourceCompatibility = "21"
    targetCompatibility = "21"
    options.encoding = "UTF-8"
}

tasks.shadowJar {
    archiveClassifier.set("")
    mergeServiceFiles()

    exclude(
        "META-INF/*.SF",
        "META-INF/*.DSA",
        "META-INF/*.RSA"
    )

    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

tasks.build {
    dependsOn(tasks.shadowJar)
}

tasks.test {
    useJUnitPlatform()
}