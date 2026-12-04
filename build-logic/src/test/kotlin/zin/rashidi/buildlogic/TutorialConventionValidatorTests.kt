package zin.rashidi.buildlogic

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import java.nio.file.Files

@DisplayName("Given tutorial convention validation rules")
class TutorialConventionValidatorTests {

    @Test
    @DisplayName("Given a compliant tutorial module, When validation runs, Then no violations are reported")
    fun compliantTutorialPasses() {
        val result = TutorialConventionValidator.validate(
            baseInput(
                mainClasses = listOf(
                    mainClass(
                        internalName = "zin/rashidi/boot/web/demo/user/UserResource",
                        isPublic = false,
                        annotations = mapOf("Lorg/springframework/web/bind/annotation/RestController;" to emptyMap())
                    ),
                    mainClass(
                        internalName = "zin/rashidi/boot/web/demo/user/UserRepository",
                        isPublic = false,
                        isInterface = true,
                        interfaces = listOf("org/springframework/data/jpa/repository/JpaRepository")
                    ),
                    mainClass(
                        internalName = "zin/rashidi/boot/web/demo/user/User",
                        isPublic = false,
                        annotations = mapOf("Ljakarta/persistence/Entity;" to emptyMap())
                    ),
                    // Hexagonal domain port (not a Spring Data repository) is allowed to be public
                    mainClass(
                        internalName = "zin/rashidi/boot/web/demo/user/domain/UserPort",
                        isPublic = true,
                        isInterface = true
                    )
                ),
                testClasses = listOf(
                    testClass(
                        internalName = "zin/rashidi/boot/web/demo/user/UserResourceTests",
                        displayName = "Given a user catalog API",
                        methods = listOf(
                            testMethod(
                                name = "createsUser",
                                displayName = "When POST /users is called, Then status is 201 Created"
                            )
                        )
                    )
                ),
                requireTestClassDisplayName = true
            )
        )

        assertTrue(result.isEmpty(), "Expected no violations but got: $result")
    }

    @Nested
    @DisplayName("Given layout and documentation violations")
    inner class LayoutAndDocumentation {

        @Test
        @DisplayName("When an invalid category, pom.xml, and missing README are present, Then LAYOUT-001, LAYOUT-002, and DOCS-001 are reported")
        fun detectsLayoutAndReadmeViolations() {
            val violations = TutorialConventionValidator.validate(
                baseInput(
                    category = "misc",
                    existingRootMarkerFiles = setOf("pom.xml", "settings.gradle.kts"),
                    readmeContent = null
                )
            )

            val rules = violations.map { it.ruleId }.toSet()
            assertEquals(setOf("LAYOUT-001", "LAYOUT-002", "DOCS-001"), rules)
        }

        @Test
        @DisplayName("When README.adoc has a mismatched :url-quickref:, Then DOCS-001 is reported")
        fun detectsMismatchedQuickRef() {
            val violations = TutorialConventionValidator.validate(
                baseInput(readmeContent = "= Demo\n:url-quickref: https://github.com/rashidi/spring-boot-tutorials/tree/master/web/other\n")
            )

            assertEquals(listOf("DOCS-001"), violations.map { it.ruleId })
        }
    }

    @Nested
    @DisplayName("Given architectural and encapsulation violations")
    inner class ArchitectureAndEncapsulation {

        @Test
        @DisplayName("When a main class lives in a technical-layer package or outside zin.rashidi.boot, Then ARCH-001 and ARCH-002 are reported")
        fun detectsPackageViolations() {
            val violations = TutorialConventionValidator.validate(
                baseInput(
                    mainClasses = listOf(
                        mainClass(internalName = "com/example/controller/UserResource", isPublic = false)
                    )
                )
            )

            assertEquals(setOf("ARCH-001", "ARCH-002"), violations.map { it.ruleId }.toSet())
        }

        @Test
        @DisplayName("When a @RestController ends in Controller and is public, Then WEB-001 and MODULITH-001 are reported")
        fun detectsControllerNamingAndVisibility() {
            val violations = TutorialConventionValidator.validate(
                baseInput(
                    mainClasses = listOf(
                        mainClass(
                            internalName = "zin/rashidi/boot/web/demo/user/UserController",
                            isPublic = true,
                            annotations = mapOf("Lorg/springframework/web/bind/annotation/RestController;" to emptyMap())
                        )
                    )
                )
            )

            assertEquals(setOf("WEB-001", "MODULITH-001"), violations.map { it.ruleId }.toSet())
        }

        @Test
        @DisplayName("When a public entity or Spring Data repository is not allowlisted, Then MODULITH-001 is reported unless explicitly allowed")
        fun detectsPublicRepositoryAndEntityWithAllowlist() {
            val classes = listOf(
                mainClass(
                    internalName = "zin/rashidi/boot/web/demo/user/User",
                    isPublic = true,
                    annotations = mapOf("Ljakarta/persistence/Entity;" to emptyMap())
                ),
                mainClass(
                    internalName = "zin/rashidi/boot/web/demo/user/UserRepository",
                    isPublic = true,
                    isInterface = true,
                    interfaces = listOf("org/springframework/data/repository/CrudRepository")
                )
            )

            val violations = TutorialConventionValidator.validate(baseInput(mainClasses = classes))
            assertEquals(2, violations.size)
            assertTrue(violations.all { it.ruleId == "MODULITH-001" })

            val allowlisted = TutorialConventionValidator.validate(
                baseInput(
                    mainClasses = classes,
                    allowedPublicInternals = setOf(
                        "zin.rashidi.boot.web.demo.user.User",
                        "UserRepository"
                    )
                )
            )
            assertTrue(allowlisted.isEmpty())
        }
    }

    @Nested
    @DisplayName("Given JUnit 5 @DisplayName and Gherkin test scenarios")
    inner class GherkinDisplayNameRules {

        @Test
        @DisplayName("When a @Nested class provides Given and its @Test provides When/Then, Then validation passes")
        fun supportsNestedGherkinHierarchy() {
            val outer = testClass(
                internalName = "zin/rashidi/boot/web/demo/user/UserResourceTests",
                displayName = "Given a running application"
            )
            val nested = testClass(
                internalName = "zin/rashidi/boot/web/demo/user/UserResourceTests\$ExistingUser",
                displayName = "Given an existing user",
                outerClassInternalName = outer.internalName,
                isNested = true,
                methods = listOf(
                    testMethod(
                        name = "returnsUser",
                        displayName = "When GET /users/1 is requested, Then status is 200 OK"
                    )
                )
            )

            val violations = TutorialConventionValidator.validate(
                baseInput(
                    testClasses = listOf(outer, nested),
                    requireTestClassDisplayName = true
                )
            )

            assertTrue(violations.isEmpty(), "Expected no violations but got: $violations")
        }

        @Test
        @DisplayName("When a @Test method lacks @DisplayName or violates Given/When/Then order, Then TEST-001 and TEST-002 are reported")
        fun detectsMissingAndNonGherkinDisplayNames() {
            val violations = TutorialConventionValidator.validate(
                baseInput(
                    testClasses = listOf(
                        testClass(
                            internalName = "zin/rashidi/boot/web/demo/user/UserResourceTests",
                            displayName = null,
                            methods = listOf(
                                testMethod(name = "missingDisplayName", displayName = null),
                                testMethod(name = "missingGiven", displayName = "When GET /users is called, Then status is 200")
                            )
                        )
                    ),
                    requireTestClassDisplayName = true
                )
            )

            val rules = violations.map { it.ruleId }
            assertEquals(listOf("TEST-001", "TEST-001", "TEST-002"), rules)
        }
    }

    @Test
    @DisplayName("Given compiled bytecode for an outer and @Nested inner class, When BytecodeScanner scans the directory, Then annotations and outer class links are extracted")
    fun bytecodeScannerReadsJava25ClassFiles() {
        val tempDir = Files.createTempDirectory("bytecode-scanner-test").toFile()
        try {
            val outerBytes = emitClass(
                internalName = "zin/rashidi/boot/web/demo/OuterTests",
                access = 0,
                displayName = "Given an outer context",
                nested = false,
                outerInternalName = null
            )
            val innerBytes = emitClass(
                internalName = "zin/rashidi/boot/web/demo/OuterTests\$InnerScenario",
                access = 0,
                displayName = "Given an inner scenario",
                nested = true,
                outerInternalName = "zin/rashidi/boot/web/demo/OuterTests"
            )

            tempDir.resolve("OuterTests.class").writeBytes(outerBytes)
            tempDir.resolve("OuterTests\$InnerScenario.class").writeBytes(innerBytes)

            val scanned = BytecodeScanner.scanDirectories(listOf(tempDir))
            assertEquals(2, scanned.size)
            val inner = scanned.first { it.simpleName == "OuterTests\$InnerScenario" }
            assertEquals("zin/rashidi/boot/web/demo/OuterTests", inner.outerClassInternalName)
            assertEquals("Given an inner scenario", inner.annotationValue("Lorg/junit/jupiter/api/DisplayName;"))
            assertTrue(inner.hasAnnotation("Lorg/junit/jupiter/api/Nested;"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private fun baseInput(
        category: String = "web",
        topic: String = "demo",
        existingRootMarkerFiles: Set<String> = setOf("build.gradle.kts"),
        readmeContent: String? = "= Demo\n:url-quickref: https://github.com/rashidi/spring-boot-tutorials/tree/master/$category/$topic\n",
        mainClasses: List<ClassMetadata> = emptyList(),
        testClasses: List<ClassMetadata> = emptyList(),
        requireTestClassDisplayName: Boolean = false,
        allowedPublicInternals: Set<String> = emptySet()
    ) = ValidationInput(
        category = category,
        topic = topic,
        existingRootMarkerFiles = existingRootMarkerFiles,
        readmeContent = readmeContent,
        mainClasses = mainClasses,
        testClasses = testClasses,
        requireTestClassDisplayName = requireTestClassDisplayName,
        allowedPublicInternals = allowedPublicInternals
    )

    private fun mainClass(
        internalName: String,
        isPublic: Boolean,
        isInterface: Boolean = false,
        interfaces: List<String> = emptyList(),
        annotations: Map<String, Map<String, String?>> = emptyMap()
    ) = ClassMetadata(
        internalName = internalName,
        isPublic = isPublic,
        isInterface = isInterface,
        isEnum = false,
        isAnnotation = false,
        isSynthetic = false,
        superName = "java/lang/Object",
        interfaces = interfaces,
        outerClassInternalName = null,
        annotations = annotations,
        methods = emptyList()
    )

    private fun testClass(
        internalName: String,
        displayName: String?,
        outerClassInternalName: String? = null,
        isNested: Boolean = false,
        methods: List<MethodMetadata> = emptyList()
    ): ClassMetadata {
        val annotations = linkedMapOf<String, Map<String, String?>>()
        if (displayName != null) {
            annotations["Lorg/junit/jupiter/api/DisplayName;"] = mapOf("value" to displayName)
        }
        if (isNested) {
            annotations["Lorg/junit/jupiter/api/Nested;"] = emptyMap()
        }
        return ClassMetadata(
            internalName = internalName,
            isPublic = false,
            isInterface = false,
            isEnum = false,
            isAnnotation = false,
            isSynthetic = false,
            superName = "java/lang/Object",
            interfaces = emptyList(),
            outerClassInternalName = outerClassInternalName,
            annotations = annotations,
            methods = methods
        )
    }

    private fun testMethod(name: String, displayName: String?): MethodMetadata {
        val annotations = linkedMapOf<String, Map<String, String?>>(
            "Lorg/junit/jupiter/api/Test;" to emptyMap()
        )
        if (displayName != null) {
            annotations["Lorg/junit/jupiter/api/DisplayName;"] = mapOf("value" to displayName)
        }
        return MethodMetadata(name = name, isSynthetic = false, annotations = annotations)
    }

    private fun emitClass(
        internalName: String,
        access: Int,
        displayName: String,
        nested: Boolean,
        outerInternalName: String?
    ): ByteArray {
        val cw = ClassWriter(0)
        cw.visit(Opcodes.V25, access, internalName, null, "java/lang/Object", null)
        if (outerInternalName != null) {
            cw.visitInnerClass(internalName, outerInternalName, internalName.substringAfter('$'), access)
        }
        cw.visitAnnotation("Lorg/junit/jupiter/api/DisplayName;", true).apply {
            visit("value", displayName)
            visitEnd()
        }
        if (nested) {
            cw.visitAnnotation("Lorg/junit/jupiter/api/Nested;", true).visitEnd()
        }
        cw.visitEnd()
        return cw.toByteArray()
    }
}
