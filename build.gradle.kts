plugins {
    kotlin("jvm") version "2.2.0"
    application
}

group = "dev.rikusato"
version = "0.1.0"

repositories {
    mavenCentral()
}

dependencies {
    testImplementation(kotlin("test"))
}

kotlin {
    jvmToolchain(21)
}

application {
    applicationName = "semverbump"
    mainClass.set("dev.rikusato.semverbump.MainKt")
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("passed", "skipped", "failed")
    }
}
