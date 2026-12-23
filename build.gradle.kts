
plugins {
    id("com.gtnewhorizons.gtnhconvention")
}

apply(from = "gradle/local-render-dependencies.gradle")

tasks.named<JavaExec>("runClient") {
    systemProperty("rwg3.dev.giveNaturesCompass", "true")
    providers.gradleProperty("lodProfileRunDir").orNull?.let {
        workingDir(file(it))
        systemProperty("rwg.lodProfile", "true")
        System.getenv().filterKeys { key -> key.startsWith("RWG_PROFILE_JVM_") }
            .toSortedMap().values.forEach { option -> jvmArgs(option) }
    }
}

tasks.register<JavaExec>("runPreview") {
    group = "application"
    description = "Runs the standalone RWG3 world-planner preview"
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("com.irythill.rwg3.preview.PreviewLauncher")
}

tasks.register<JavaExec>("previewSmoke") {
    group = "verification"
    description = "Generates and renders every planner stage without opening a window"
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("com.irythill.rwg3.preview.PreviewLauncher")
    args("--smoke")
    systemProperty("java.awt.headless", "true")
}

tasks.named<Jar>("jar") {
    manifest {
        attributes["Main-Class"] = "com.irythill.rwg3.preview.PreviewLauncher"
    }
}

val previewBiomeCatalog = layout.buildDirectory.file("generated/preview/rwg3-preview-biome-catalog.txt")
val exportPreviewBiomeCatalog by tasks.registering(JavaExec::class) {
    val main = sourceSets.main.get()
    classpath = files(main.output.classesDirs, main.compileClasspath, configurations.runtimeClasspath)
    mainClass.set("com.irythill.rwg3.preview.PreviewBiomeCatalogExport")
    args(previewBiomeCatalog.get().asFile)
    outputs.file(previewBiomeCatalog)
}

tasks.processResources {
    from(exportPreviewBiomeCatalog)
}

tasks.register<JavaExec>("biomeAuditData") {
    group = "verification"
    description = "Prints the biome catalog and climate memberships as tab-separated rows"
    val main = sourceSets.main.get()
    dependsOn(tasks.named("compileJava"))
    classpath = files(main.output.classesDirs, main.compileClasspath, configurations.runtimeClasspath)
    mainClass.set("com.irythill.rwg3.preview.PreviewBiomeCatalogExport")
    args("--audit")
}
