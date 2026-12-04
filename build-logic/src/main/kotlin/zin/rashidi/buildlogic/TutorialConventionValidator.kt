package zin.rashidi.buildlogic

data class ConventionViolation(
    val ruleId: String,
    val location: String,
    val message: String,
    val remediation: String
)

data class ValidationInput(
    val category: String,
    val topic: String,
    val existingRootMarkerFiles: Set<String>,
    val readmeContent: String?,
    val mainClasses: List<ClassMetadata>,
    val testClasses: List<ClassMetadata>,
    val requireTestClassDisplayName: Boolean,
    val allowedPublicInternals: Set<String>
)

object TutorialConventionValidator {

    val ALLOWED_CATEGORIES: Set<String> = setOf(
        "ai",
        "batch",
        "core",
        "data",
        "messaging",
        "modulith",
        "security",
        "test",
        "web"
    )

    val FORBIDDEN_MODULE_FILES: Set<String> = setOf(
        "pom.xml",
        "build.gradle",
        "settings.gradle",
        "settings.gradle.kts",
        "gradlew",
        "gradlew.bat"
    )

    val TECHNICAL_LAYER_PACKAGES: Set<String> = setOf(
        "controller",
        "service",
        "repository",
        "model"
    )

    private const val BASE_PACKAGE_PREFIX = "zin.rashidi.boot."
    private const val REPO_BASE_URL = "https://github.com/rashidi/spring-boot-tutorials/tree/master"

    private const val REST_CONTROLLER_ANNOTATION = "Lorg/springframework/web/bind/annotation/RestController;"
    private const val REPOSITORY_ANNOTATION = "Lorg/springframework/stereotype/Repository;"
    private const val REPOSITORY_DEFINITION_ANNOTATION = "Lorg/springframework/data/repository/RepositoryDefinition;"
    private const val ENTITY_ANNOTATIONS_JPA = "Ljakarta/persistence/Entity;"
    private const val ENTITY_ANNOTATIONS_MONGO = "Lorg/springframework/data/mongodb/core/mapping/Document;"
    private const val ENTITY_ANNOTATIONS_JDBC = "Lorg/springframework/data/relational/core/mapping/Table;"

    private val ENTITY_ANNOTATIONS: Set<String> = setOf(
        ENTITY_ANNOTATIONS_JPA,
        ENTITY_ANNOTATIONS_MONGO,
        ENTITY_ANNOTATIONS_JDBC
    )

    private const val JUNIT_DISPLAY_NAME = "Lorg/junit/jupiter/api/DisplayName;"
    private const val JUNIT_NESTED = "Lorg/junit/jupiter/api/Nested;"

    private val JUNIT_TEST_ANNOTATIONS: Set<String> = setOf(
        "Lorg/junit/jupiter/api/Test;",
        "Lorg/junit/jupiter/params/ParameterizedTest;",
        "Lorg/junit/jupiter/api/RepeatedTest;",
        "Lorg/junit/jupiter/api/TestFactory;"
    )

    private val GIVEN_REGEX = Regex("\\bGiven\\b", RegexOption.IGNORE_CASE)
    private val WHEN_REGEX = Regex("\\bWhen\\b", RegexOption.IGNORE_CASE)
    private val THEN_REGEX = Regex("\\bThen\\b", RegexOption.IGNORE_CASE)

    fun validate(input: ValidationInput): List<ConventionViolation> {
        val violations = mutableListOf<ConventionViolation>()
        val modulePath = "${input.category}/${input.topic}"

        validateLayout(input, modulePath, violations)
        validateDocumentation(input, modulePath, violations)
        validateMainClasses(input, violations)
        validateTestClasses(input, violations)

        return violations
    }

    private fun validateLayout(
        input: ValidationInput,
        modulePath: String,
        violations: MutableList<ConventionViolation>
    ) {
        if (input.category !in ALLOWED_CATEGORIES) {
            violations += ConventionViolation(
                ruleId = "LAYOUT-001",
                location = modulePath,
                message = "Tutorial category '${input.category}' is not in the allowed categories: ${ALLOWED_CATEGORIES.sorted().joinToString(", ")}.",
                remediation = "Move the tutorial under one of the documented <category>/<topic> directories in AGENTS.md."
            )
        }

        if ("build.gradle.kts" !in input.existingRootMarkerFiles) {
            violations += ConventionViolation(
                ruleId = "LAYOUT-002",
                location = "$modulePath/build.gradle.kts",
                message = "Missing Gradle Kotlin DSL build script 'build.gradle.kts'.",
                remediation = "Create '$modulePath/build.gradle.kts' applying id(\"zin.rashidi.tutorial-conventions\")."
            )
        }

        val forbiddenFound = input.existingRootMarkerFiles.intersect(FORBIDDEN_MODULE_FILES).sorted()
        for (fileName in forbiddenFound) {
            violations += ConventionViolation(
                ruleId = "LAYOUT-002",
                location = "$modulePath/$fileName",
                message = "Forbidden build or wrapper file '$fileName' found inside tutorial module.",
                remediation = "Remove '$fileName'; use the root Gradle wrapper and root settings.gradle.kts auto-discovery with Kotlin DSL only."
            )
        }
    }

    private fun validateDocumentation(
        input: ValidationInput,
        modulePath: String,
        violations: MutableList<ConventionViolation>
    ) {
        val content = input.readmeContent
        if (content == null) {
            violations += ConventionViolation(
                ruleId = "DOCS-001",
                location = "$modulePath/README.adoc",
                message = "Missing required tutorial documentation 'README.adoc'.",
                remediation = "Add '$modulePath/README.adoc' with ':url-quickref: $REPO_BASE_URL/$modulePath'."
            )
            return
        }

        val expectedQuickRef = ":url-quickref: $REPO_BASE_URL/$modulePath"
        val hasExpectedQuickRef = content.lineSequence().any { it.trim() == expectedQuickRef }
        if (!hasExpectedQuickRef) {
            violations += ConventionViolation(
                ruleId = "DOCS-001",
                location = "$modulePath/README.adoc",
                message = "README.adoc does not declare '$expectedQuickRef'.",
                remediation = "Set the AsciiDoc header attribute to '$expectedQuickRef'."
            )
        }
    }

    private fun validateMainClasses(
        input: ValidationInput,
        violations: MutableList<ConventionViolation>
    ) {
        val mainClasses = input.mainClasses.filterNot { it.isSynthetic || it.simpleName == "package-info" }
        val byInternalName = mainClasses.associateBy { it.internalName }

        for (clazz in mainClasses) {
            if (!clazz.packageName.startsWith(BASE_PACKAGE_PREFIX)) {
                violations += ConventionViolation(
                    ruleId = "ARCH-001",
                    location = clazz.binaryName,
                    message = "Main class package '${clazz.packageName}' does not start with '$BASE_PACKAGE_PREFIX'.",
                    remediation = "Place tutorial classes under 'zin.rashidi.boot.<category>.<topic>.<domain>'."
                )
            }

            val segments = clazz.packageName.split('.')
            val forbiddenLayer = segments.firstOrNull { it in TECHNICAL_LAYER_PACKAGES }
            if (forbiddenLayer != null) {
                violations += ConventionViolation(
                    ruleId = "ARCH-002",
                    location = clazz.binaryName,
                    message = "Package '${clazz.packageName}' uses technical-layer segment '$forbiddenLayer'.",
                    remediation = "Organize code into functional domain packages (e.g., '.user', '.order') rather than technical layers (${TECHNICAL_LAYER_PACKAGES.sorted().joinToString(", ")})."
                )
            }

            val isRestController = clazz.hasAnnotation(REST_CONTROLLER_ANNOTATION)
            if (isRestController) {
                if (clazz.simpleName.endsWith("Controller") || !clazz.simpleName.endsWith("Resource")) {
                    violations += ConventionViolation(
                        ruleId = "WEB-001",
                        location = clazz.binaryName,
                        message = "@RestController class '${clazz.simpleName}' must be suffixed with 'Resource' (not 'Controller').",
                        remediation = "Rename '${clazz.simpleName}' to end with 'Resource' (for example, 'UserResource')."
                    )
                }
            }

            if (clazz.outerClassInternalName == null && clazz.isPublic && !isAllowedPublicInternal(clazz, input.allowedPublicInternals)) {
                val internalKind = detectInternalKind(clazz, byInternalName)
                if (internalKind != null) {
                    violations += ConventionViolation(
                        ruleId = "MODULITH-001",
                        location = clazz.binaryName,
                        message = "$internalKind '${clazz.simpleName}' is declared 'public' instead of package-private.",
                        remediation = "Remove the 'public' modifier from '${clazz.simpleName}' to enforce modular monolith encapsulation."
                    )
                }
            }
        }
    }

    private fun isAllowedPublicInternal(clazz: ClassMetadata, allowList: Set<String>): Boolean =
        clazz.binaryName in allowList || clazz.simpleName in allowList

    private fun detectInternalKind(
        clazz: ClassMetadata,
        byInternalName: Map<String, ClassMetadata>
    ): String? {
        if (clazz.hasAnnotation(REST_CONTROLLER_ANNOTATION)) {
            return "@RestController resource"
        }
        if (clazz.hasAnnotation(REPOSITORY_ANNOTATION) ||
            clazz.hasAnnotation(REPOSITORY_DEFINITION_ANNOTATION) ||
            isSpringDataRepository(clazz, byInternalName, mutableSetOf())
        ) {
            return "Repository"
        }
        if (ENTITY_ANNOTATIONS.any { clazz.hasAnnotation(it) }) {
            return "Persistence entity"
        }
        return null
    }

    private fun isSpringDataRepository(
        clazz: ClassMetadata,
        byInternalName: Map<String, ClassMetadata>,
        visited: MutableSet<String>
    ): Boolean {
        if (!visited.add(clazz.internalName)) return false
        for (iface in clazz.interfaces) {
            if (iface.startsWith("org/springframework/data/") && iface.substringAfterLast('/').endsWith("Repository")) {
                return true
            }
            val parent = byInternalName[iface]
            if (parent != null && isSpringDataRepository(parent, byInternalName, visited)) {
                return true
            }
        }
        return false
    }

    private fun validateTestClasses(
        input: ValidationInput,
        violations: MutableList<ConventionViolation>
    ) {
        val testClasses = input.testClasses.filterNot { it.isSynthetic || it.simpleName == "package-info" }
        val byInternalName = testClasses.associateBy { it.internalName }

        val nestedClassesWithParent = testClasses.filter { it.hasAnnotation(JUNIT_NESTED) }
        val parentsOfNested = nestedClassesWithParent.mapNotNull { it.outerClassInternalName }.toSet()

        for (clazz in testClasses) {
            val testMethods = clazz.methods.filter { method ->
                !method.isSynthetic && JUNIT_TEST_ANNOTATIONS.any { method.hasAnnotation(it) }
            }
            val isNested = clazz.hasAnnotation(JUNIT_NESTED)
            val hasNestedTests = clazz.internalName in parentsOfNested

            if (isNested) {
                val nestedDisplayName = clazz.annotationValue(JUNIT_DISPLAY_NAME)?.trim().orEmpty()
                if (nestedDisplayName.isEmpty()) {
                    violations += ConventionViolation(
                        ruleId = "TEST-001",
                        location = clazz.binaryName,
                        message = "@Nested test class '${clazz.simpleName}' is missing @DisplayName.",
                        remediation = "Annotate '${clazz.simpleName}' with @DisplayName(\"Given ...\") describing the shared scenario precondition."
                    )
                }
            } else if (input.requireTestClassDisplayName && (testMethods.isNotEmpty() || hasNestedTests)) {
                val classDisplayName = clazz.annotationValue(JUNIT_DISPLAY_NAME)?.trim().orEmpty()
                if (classDisplayName.isEmpty()) {
                    violations += ConventionViolation(
                        ruleId = "TEST-001",
                        location = clazz.binaryName,
                        message = "Test class '${clazz.simpleName}' is missing @DisplayName.",
                        remediation = "Annotate '${clazz.simpleName}' with @DisplayName(\"Given ...\") following Gherkin BDD syntax."
                    )
                }
            }

            if (testMethods.isEmpty()) continue

            val enclosingDisplayNames = collectEnclosingDisplayNames(clazz, byInternalName)

            for (method in testMethods) {
                val methodLocation = "${clazz.binaryName}#${method.name}"
                val methodDisplayName = method.annotationValue(JUNIT_DISPLAY_NAME)?.trim().orEmpty()
                if (methodDisplayName.isEmpty()) {
                    violations += ConventionViolation(
                        ruleId = "TEST-001",
                        location = methodLocation,
                        message = "Test method '${method.name}' is missing @DisplayName.",
                        remediation = "Annotate '${method.name}' with @DisplayName following Gherkin syntax ('Given ..., When ..., Then ...' or 'When ..., Then ...' inside a Given @Nested class)."
                    )
                    continue
                }

                val combinedScenario = (enclosingDisplayNames + methodDisplayName).joinToString(" ")
                val methodWhen = WHEN_REGEX.find(methodDisplayName)
                val methodThen = THEN_REGEX.find(methodDisplayName)
                val combinedGiven = GIVEN_REGEX.find(combinedScenario)
                val combinedWhen = WHEN_REGEX.find(combinedScenario)
                val combinedThen = THEN_REGEX.find(combinedScenario)

                val methodHasWhenThen = methodWhen != null && methodThen != null && methodWhen.range.first < methodThen.range.first
                val combinedHasGivenWhenThen =
                    combinedGiven != null &&
                        combinedWhen != null &&
                        combinedThen != null &&
                        combinedGiven.range.first < combinedWhen.range.first &&
                        combinedWhen.range.first < combinedThen.range.first

                if (!methodHasWhenThen || !combinedHasGivenWhenThen) {
                    violations += ConventionViolation(
                        ruleId = "TEST-002",
                        location = methodLocation,
                        message = "@DisplayName \"$methodDisplayName\" does not follow Gherkin 'Given / When / Then' order (effective scenario: \"$combinedScenario\").",
                        remediation = "Use 'Given <context>, When <action>, Then <outcome>' on standalone tests, or 'When <action>, Then <outcome>' inside a class/@Nested annotated with 'Given <context>'."
                    )
                }
            }
        }
    }

    private fun collectEnclosingDisplayNames(
        clazz: ClassMetadata,
        byInternalName: Map<String, ClassMetadata>
    ): List<String> {
        val chain = mutableListOf<String>()
        var current: ClassMetadata? = clazz
        val visited = mutableSetOf<String>()
        while (current != null && visited.add(current.internalName)) {
            val dn = current.annotationValue(JUNIT_DISPLAY_NAME)?.trim().orEmpty()
            if (dn.isNotEmpty()) {
                chain += dn
            }
            current = current.outerClassInternalName?.let { byInternalName[it] }
        }
        return chain.asReversed()
    }
}
