package zin.rashidi.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.IgnoreEmptyDirectories
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

@CacheableTask
abstract class VerifyTutorialConventionsTask : DefaultTask() {

    @get:Input
    abstract val category: Property<String>

    @get:Input
    abstract val topic: Property<String>

    @get:Input
    abstract val requireTestClassDisplayName: Property<Boolean>

    @get:Input
    abstract val allowedPublicInternals: SetProperty<String>

    @get:InputFiles
    @get:IgnoreEmptyDirectories
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val rootMarkerFiles: ConfigurableFileCollection

    @get:InputFiles
    @get:IgnoreEmptyDirectories
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val readmeFiles: ConfigurableFileCollection

    @get:InputFiles
    @get:Classpath
    abstract val mainClassesDirs: ConfigurableFileCollection

    @get:InputFiles
    @get:Classpath
    abstract val testClassesDirs: ConfigurableFileCollection

    @get:OutputFile
    abstract val reportFile: RegularFileProperty

    @TaskAction
    fun verify() {
        val cat = category.get()
        val top = topic.get()
        val existingMarkers = rootMarkerFiles.files
            .filter { it.isFile }
            .map { it.name }
            .toSet()

        val readme = readmeFiles.files
            .firstOrNull { it.isFile }
            ?.readText(Charsets.UTF_8)
        val mainClasses = BytecodeScanner.scanDirectories(mainClassesDirs.files)
        val testClasses = BytecodeScanner.scanDirectories(testClassesDirs.files)

        val violations = TutorialConventionValidator.validate(
            ValidationInput(
                category = cat,
                topic = top,
                existingRootMarkerFiles = existingMarkers,
                readmeContent = readme,
                mainClasses = mainClasses,
                testClasses = testClasses,
                requireTestClassDisplayName = requireTestClassDisplayName.get(),
                allowedPublicInternals = allowedPublicInternals.get()
            )
        )

        val outputFile = reportFile.get().asFile
        outputFile.parentFile.mkdirs()

        if (violations.isEmpty()) {
            outputFile.writeText(
                buildString {
                    appendLine("Tutorial convention verification PASSED for $cat/$top")
                    appendLine("Scanned ${mainClasses.size} main classes and ${testClasses.size} test classes.")
                }
            )
            return
        }

        val report = buildString {
            appendLine("Tutorial convention verification FAILED for $cat/$top (${violations.size} violation(s)):")
            appendLine()
            violations.forEachIndexed { index, v ->
                appendLine("${index + 1}. [${v.ruleId}] ${v.location}")
                appendLine("   Problem:     ${v.message}")
                appendLine("   Remediation: ${v.remediation}")
            }
            appendLine()
            appendLine("See AGENTS.md for the complete repository architectural and testing guidelines.")
        }

        outputFile.writeText(report)
        throw GradleException(report)
    }
}
