package zin.rashidi.buildlogic

import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty

abstract class TutorialConventionsExtension {

    /**
     * When true (or when `-PstrictCoverage=true` is supplied), wires `jacocoTestCoverageVerification`
     * (100% instruction and branch coverage per class) directly into `check`.
     */
    abstract val requireFullCoverage: Property<Boolean>

    /**
     * When true (or when `-PstrictConventions=true` is supplied), requires top-level test classes
     * (in addition to `@Nested` classes and `@Test` methods) to declare `@DisplayName`.
     */
    abstract val requireTestClassDisplayName: Property<Boolean>

    /**
     * Fully-qualified or simple class names exempted from `package-private` encapsulation checks
     * (for example, legacy modules or entities intentionally shared with a sibling package).
     */
    abstract val allowedPublicInternals: SetProperty<String>

    /**
     * Additional Ant-style class file exclusion patterns (such as generated jOOQ classes) excluded
     * from `jacocoTestReport` and `jacocoTestCoverageVerification`.
     */
    abstract val coverageExclusions: ListProperty<String>
}
