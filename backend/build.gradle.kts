plugins {
    java
    jacoco
    checkstyle
    alias(libs.plugins.boot)
    alias(libs.plugins.spotless)
}

java { toolchain.languageVersion = JavaLanguageVersion.of(27) }
tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8" }
dependencyLocking { lockAllConfigurations() }

dependencies {
    implementation(platform("org.springframework.boot:spring-boot-dependencies:${libs.versions.boot.get()}"))
    implementation(platform("org.springframework.ai:spring-ai-bom:${libs.versions.ai.get()}"))
    for (starter in listOf("webmvc", "validation", "security", "actuator", "data-jdbc", "flyway")) {
        implementation("org.springframework.boot:spring-boot-starter-$starter")
    }
    runtimeOnly("org.postgresql:postgresql")
    runtimeOnly("org.flywaydb:flyway-database-postgresql")
    runtimeOnly("io.micrometer:micrometer-registry-prometheus")
    implementation(libs.tika)
    for (module in listOf("model", "vector-store", "pgvector-store")) {
        implementation("org.springframework.ai:spring-ai-$module")
    }
    developmentOnly(platform("org.springframework.boot:spring-boot-dependencies:${libs.versions.boot.get()}"))
    developmentOnly("org.springframework.boot:spring-boot-devtools")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testImplementation(libs.archunit)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
tasks.test { useJUnitPlatform() }
spotless { java { googleJavaFormat(libs.versions.googleJavaFormat.get()) } }
checkstyle { toolVersion = libs.versions.checkstyle.get() }
tasks.jar { enabled = false }
tasks.bootJar { archiveFileName = "adfontes.jar" }

val web = rootProject.file("frontend")
// Resolve npm using the current build's PATH, even when the daemon predates an nvm switch.
fun Exec.npm(vararg arguments: String) {
    workingDir(web)
    if (File.separator == "/") {
        commandLine("/usr/bin/env", "npm", *arguments)
    } else {
        commandLine("cmd.exe", "/d", "/c", "npm.cmd", *arguments)
    }
}
val npmCi = tasks.register<Exec>("npmCi") {
    npm("ci")
    inputs.files(web.resolve("package.json"), web.resolve("package-lock.json"), web.resolve(".npmrc"))
    outputs.dir(web.resolve("node_modules"))
}
fun npmTask(script: String) = tasks.register<Exec>("web" + script.replace(":", "").replaceFirstChar { it.uppercase() }) {
    dependsOn(npmCi)
    npm("run", script)
    inputs.files(fileTree(web) { exclude("node_modules/**", "dist/**") })
}
listOf("lint", "format:check", "typecheck", "test").forEach {
    val task = npmTask(it)
    tasks.check { dependsOn(task) }
}
val webBuild = npmTask("build")
webBuild.configure { outputs.dir(web.resolve("dist")) }
val webResources = tasks.register<Sync>("webResources") {
    from(webBuild) { into("static"); exclude("**/.gitkeep") }
    into(layout.buildDirectory.dir("generated/web"))
}
tasks.bootJar { from(webResources) { into("BOOT-INF/classes") } }
tasks.test {
    inputs.dir(rootProject.file("infra/postgres/init"))
}

jacoco { toolVersion = libs.versions.jacoco.get() }

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    reports {
        html.required = true
        xml.required = true
    }
}
tasks.jacocoTestCoverageVerification {
    dependsOn(tasks.jacocoTestReport)
    violationRules {
        rule {
            limit {
                counter = "LINE"
                minimum = "0.80".toBigDecimal()
            }
        }
    }
}
tasks.check { dependsOn(tasks.jacocoTestCoverageVerification) }
