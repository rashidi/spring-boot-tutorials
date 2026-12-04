package zin.rashidi.buildlogic

import org.objectweb.asm.AnnotationVisitor
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.io.File

data class MethodMetadata(
    val name: String,
    val isSynthetic: Boolean,
    val annotations: Map<String, Map<String, String?>>
) {
    fun hasAnnotation(descriptor: String): Boolean = annotations.containsKey(descriptor)

    fun annotationValue(descriptor: String, attribute: String = "value"): String? =
        annotations[descriptor]?.get(attribute)
}

data class ClassMetadata(
    val internalName: String,
    val isPublic: Boolean,
    val isInterface: Boolean,
    val isEnum: Boolean,
    val isAnnotation: Boolean,
    val isSynthetic: Boolean,
    val superName: String?,
    val interfaces: List<String>,
    val outerClassInternalName: String?,
    val annotations: Map<String, Map<String, String?>>,
    val methods: List<MethodMetadata>
) {
    val binaryName: String
        get() = internalName.replace('/', '.')

    val packageName: String
        get() = binaryName.substringBeforeLast('.', "")

    val simpleName: String
        get() = binaryName.substringAfterLast('.')

    fun hasAnnotation(descriptor: String): Boolean = annotations.containsKey(descriptor)

    fun annotationValue(descriptor: String, attribute: String = "value"): String? =
        annotations[descriptor]?.get(attribute)
}

object BytecodeScanner {

    fun scanDirectories(directories: Iterable<File>): List<ClassMetadata> {
        val results = mutableListOf<ClassMetadata>()
        for (dir in directories) {
            if (!dir.exists()) continue
            dir.walkTopDown()
                .filter { it.isFile && it.extension == "class" }
                .sortedBy { it.invariantSeparatorsPath }
                .forEach { classFile ->
                    results += scanBytes(classFile.readBytes())
                }
        }
        return results
    }

    fun scanBytes(bytecode: ByteArray): ClassMetadata {
        val reader = ClassReader(bytecode)
        val collector = MetadataClassVisitor()
        reader.accept(
            collector,
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES
        )
        return collector.build()
    }

    private class MetadataClassVisitor : ClassVisitor(Opcodes.ASM9) {
        private var internalName: String = ""
        private var access: Int = 0
        private var superName: String? = null
        private var interfaces: List<String> = emptyList()
        private var outerClassInternalName: String? = null
        private val classAnnotations = linkedMapOf<String, MutableMap<String, String?>>()
        private val methods = mutableListOf<MethodMetadata>()

        override fun visit(
            version: Int,
            access: Int,
            name: String,
            signature: String?,
            superName: String?,
            interfaces: Array<out String>?
        ) {
            this.internalName = name
            this.access = access
            this.superName = superName
            this.interfaces = interfaces?.toList().orEmpty()
        }

        override fun visitOuterClass(owner: String, name: String?, descriptor: String?) {
            if (outerClassInternalName == null) {
                outerClassInternalName = owner
            }
        }

        override fun visitInnerClass(name: String, outerName: String?, innerName: String?, access: Int) {
            if (name == internalName && outerName != null) {
                outerClassInternalName = outerName
            }
        }

        override fun visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor {
            val attributes = classAnnotations.getOrPut(descriptor) { linkedMapOf() }
            return StringValueAnnotationVisitor(attributes)
        }

        override fun visitMethod(
            access: Int,
            name: String,
            descriptor: String,
            signature: String?,
            exceptions: Array<out String>?
        ): MethodVisitor {
            val methodAnnotations = linkedMapOf<String, MutableMap<String, String?>>()
            val isSynthetic = (access and (Opcodes.ACC_SYNTHETIC or Opcodes.ACC_BRIDGE)) != 0
            return object : MethodVisitor(Opcodes.ASM9) {
                override fun visitAnnotation(desc: String, visible: Boolean): AnnotationVisitor {
                    val attributes = methodAnnotations.getOrPut(desc) { linkedMapOf() }
                    return StringValueAnnotationVisitor(attributes)
                }

                override fun visitEnd() {
                    methods += MethodMetadata(
                        name = name,
                        isSynthetic = isSynthetic,
                        annotations = methodAnnotations
                    )
                }
            }
        }

        fun build(): ClassMetadata = ClassMetadata(
            internalName = internalName,
            isPublic = (access and Opcodes.ACC_PUBLIC) != 0,
            isInterface = (access and Opcodes.ACC_INTERFACE) != 0,
            isEnum = (access and Opcodes.ACC_ENUM) != 0,
            isAnnotation = (access and Opcodes.ACC_ANNOTATION) != 0,
            isSynthetic = (access and Opcodes.ACC_SYNTHETIC) != 0,
            superName = superName,
            interfaces = interfaces,
            outerClassInternalName = outerClassInternalName,
            annotations = classAnnotations,
            methods = methods
        )
    }

    private class StringValueAnnotationVisitor(
        private val target: MutableMap<String, String?>
    ) : AnnotationVisitor(Opcodes.ASM9) {
        override fun visit(name: String?, value: Any?) {
            if (name != null) {
                target[name] = value?.toString()
            }
        }
    }
}
