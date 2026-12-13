import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.testing.jacoco.tasks.JacocoCoverageVerification
import org.gradle.testing.jacoco.tasks.JacocoReport
import org.springframework.boot.gradle.plugin.SpringBootPlugin
import zin.rashidi.buildlogic.TutorialConventionValidator
import zin.rashidi.buildlogic.TutorialConventionsExtension
import zin.rashidi.buildlogic.VerifyTutorialConventionsTask

plugins {
    java
    jacoco
}

group = "zin.rashidi.boot"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

repositories {
    mavenCentral()
}

dependencies {
    implementation(platform(SpringBootPlugin.BOM_COORDINATES))
    runtimeOnly(platform(SpringBootPlugin.BOM_COORDINATES))
    compileOnly(platform(SpringBootPlugin.BOM_COORDINATES))
    annotationProcessor(platform(SpringBootPlugin.BOM_COORDINATES))
    testImplementation(platform(SpringBootPlugin.BOM_COORDINATES))
    testRuntimeOnly(platform(SpringBootPlugin.BOM_COORDINATES))
    testCompileOnly(platform(SpringBootPlugin.BOM_COORDINATES))
    testAnnotationProcessor(platform(SpringBootPlugin.BOM_COORDINATES))

    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
val transitiveSecurityConstraints = listOf(
    libs.findLibrary("guava").get(),
    libs.findLibrary("lz4-java").get(),
    libs.findLibrary("snappy-java").get()
)

configurations.configureEach {
    if (isCanBeDeclared) {
        transitiveSecurityConstraints.forEach { dependencyProvider ->
            dependencyConstraints.addLater(
                dependencyProvider.map { dependency ->
                    project.dependencies.constraints.create(dependency) {
                        because("Resolve Dependabot security alerts for transitive dependencies")
                    }
                }
            )
        }
    }
}

val tutorialConventions = extensions.create<TutorialConventionsExtension>("tutorialConventions").apply {
    requireFullCoverage.convention(
        providers.gradleProperty("strictCoverage").map { it.toBoolean() }.orElse(false)
    )
    requireTestClassDisplayName.convention(
        providers.gradleProperty("strictConventions").map { it.toBoolean() }.orElse(false)
    )
    allowedPublicInternals.convention(emptySet())
    coverageExclusions.convention(emptyList())
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.add("-parameters")
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    finalizedBy(tasks.named("jacocoTestReport"))
}

val defaultCoverageExclusions = listOf(
    "**/*Application.class",
    "**/*Application$*.class",
    "**/*__BeanDefinitions*.class",
    "**/*__Autowiring*.class",
    "**/*__ApplicationContextInitializer*.class"
)

val objectFactory = project.objects
val mainOutputClassesDirs = sourceSets.named("main").map { it.output.classesDirs }
val testOutputClassesDirs = sourceSets.named("test").map { it.output.classesDirs }
val allCoverageExclusions = tutorialConventions.coverageExclusions.map { defaultCoverageExclusions + it }
val filteredClassDirectories = mainOutputClassesDirs.zip(allCoverageExclusions) { dirs, exclusions ->
    dirs.files.map { dir ->
        objectFactory.fileTree().from(dir).matching {
            exclude(exclusions)
        }
    }
}

tasks.withType<JacocoReport>().configureEach {
    classDirectories.setFrom(filteredClassDirectories)
    reports {
        xml.required = true
    }
}

val jacocoCoverageVerification = tasks.named<JacocoCoverageVerification>("jacocoTestCoverageVerification") {
    dependsOn(tasks.named("test"))
    classDirectories.setFrom(filteredClassDirectories)
    violationRules {
        rule {
            element = "CLASS"
            limit {
                counter = "INSTRUCTION"
                value = "COVEREDRATIO"
                minimum = "1.00".toBigDecimal()
            }
            limit {
                counter = "BRANCH"
                value = "COVEREDRATIO"
                minimum = "1.00".toBigDecimal()
            }
        }
    }
}

val pathSegments = project.path.split(':').filter { it.isNotEmpty() }
val tutorialCategory = if (pathSegments.size >= 2) pathSegments[0] else project.layout.projectDirectory.asFile.parentFile.name
val tutorialTopic = if (pathSegments.size >= 2) pathSegments.drop(1).joinToString("/") else project.name

val verifyTutorialConventions = tasks.register<VerifyTutorialConventionsTask>("verifyTutorialConventions") {
    group = "verification"
    description = "Verifies AGENTS.md architectural, documentation, encapsulation, and Gherkin test conventions."

    category.set(tutorialCategory)
    topic.set(tutorialTopic)
    requireTestClassDisplayName.set(tutorialConventions.requireTestClassDisplayName)
    allowedPublicInternals.set(tutorialConventions.allowedPublicInternals)

    val markerNames = TutorialConventionValidator.FORBIDDEN_MODULE_FILES + "build.gradle.kts"
    rootMarkerFiles.from(markerNames.sorted().map { layout.projectDirectory.file(it) })
    readmeFiles.from(layout.projectDirectory.file("README.adoc"))
    mainClassesDirs.from(mainOutputClassesDirs)
    testClassesDirs.from(testOutputClassesDirs)
    reportFile.set(layout.buildDirectory.file("reports/tutorial-conventions/report.txt"))
}

tasks.named("check") {
    dependsOn(verifyTutorialConventions)
    dependsOn(
        tutorialConventions.requireFullCoverage.map { required ->
            if (required) listOf(jacocoCoverageVerification) else emptyList()
        }
    )
}
