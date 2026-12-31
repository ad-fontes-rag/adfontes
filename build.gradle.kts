plugins { base }

allprojects {
    group = "com.adfontes"
    repositories { mavenCentral() }
    tasks.withType<AbstractArchiveTask>().configureEach {
        isPreserveFileTimestamps = false
        isReproducibleFileOrder = true
    }
}
tasks.clean { delete("frontend/dist") }
tasks.named("build") { dependsOn(":backend:build") }
