plugins {
    java
    application
}

group = "com.aistudio.nosferato"
version = "2.0.0"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

application {
    mainClass.set("com.nosferato.desktop.NosferatoDesktopMain")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

tasks.jar {
    manifest {
        attributes["Main-Class"] = "com.nosferato.desktop.NosferatoDesktopMain"
        attributes["Implementation-Title"] = "Nosferato: Last Delivery"
        attributes["Implementation-Version"] = project.version
    }
}
