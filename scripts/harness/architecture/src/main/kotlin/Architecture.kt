package hermes.architecture

import org.objectweb.asm.ClassReader
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.AnnotationNode
import org.objectweb.asm.tree.ClassNode
import java.io.File
import kotlin.metadata.Modality
import kotlin.metadata.isData
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.modality

private const val VIEW_MODEL = "androidx/lifecycle/ViewModel"
private const val HILT = "Ldagger/hilt/android/lifecycle/HiltViewModel;"
private const val INJECT = "Ljavax/inject/Inject;"
private const val MODULE = "Ldagger/Module;"
private val modulePackage = Regex("com/rafaelfelipeac/hermes/(core|features/[^/]+)/di(/.*)?")

internal fun readClass(bytes: ByteArray): ClassNode = ClassNode().also { ClassReader(bytes).accept(it, ClassReader.SKIP_FRAMES) }

private fun ClassNode.hasAnnotation(descriptor: String): Boolean =
    visibleAnnotations.orEmpty().any { it.desc == descriptor } ||
        invisibleAnnotations.orEmpty().any { it.desc == descriptor }

private fun AnnotationNode.metadata(): Metadata {
    val fields = values.chunked(2).associate { it[0] to it[1] }

    fun strings(key: String) = (fields[key] as? List<*>).orEmpty().map { it as String }.toTypedArray()
    return Metadata(
        kind = fields["k"] as? Int ?: 1,
        metadataVersion = (fields.getValue("mv") as List<*>).map { it as Int }.toIntArray(),
        data1 = strings("d1"),
        data2 = strings("d2"),
        extraInt = fields["xi"] as? Int ?: 0,
    )
}

private fun ClassNode.isModel(): Boolean {
    if (access and Opcodes.ACC_ENUM != 0) return true
    val annotation = visibleAnnotations.orEmpty().singleOrNull { it.desc == "Lkotlin/Metadata;" } ?: return false
    val metadata = KotlinClassMetadata.readStrict(annotation.metadata()) as? KotlinClassMetadata.Class ?: return false
    return metadata.kmClass.isData || metadata.kmClass.modality == Modality.SEALED
}

private fun ClassNode.owner(): String? = outerClass ?: innerClasses.firstOrNull { it.name == name }?.outerName

internal fun violations(classes: Map<String, ClassNode>): List<String> {
    val viewModels =
        classes.values.filter { node ->
            generateSequence(node.superName) { classes[it]?.superName }.any { it == VIEW_MODEL }
        }.map { it.name }.toSet()
    require(viewModels.any { classes.getValue(it).access and Opcodes.ACC_ABSTRACT == 0 }) {
        "No concrete ViewModels in debug Kotlin output"
    }

    val errors = mutableListOf<String>()
    for (node in classes.values) {
        fun report(message: String) {
            errors += "error ${node.sourceFile} (${node.name.replace('/', '.')}): $message"
        }
        if (node.name in viewModels && node.access and Opcodes.ACC_ABSTRACT == 0) {
            if (!node.hasAnnotation(HILT)) report("ViewModel needs @HiltViewModel")
            val injected =
                node.methods.any { method ->
                    method.name == "<init>" && method.visibleAnnotations.orEmpty().any { it.desc == INJECT }
                }
            if (!injected) report("ViewModel needs an @Inject constructor")
        }
        if (node.hasAnnotation(MODULE) && !modulePackage.matches(node.name.substringBeforeLast('/'))) {
            report("Move @Module to core/di or features/<feature>/di")
        }
        if (generateSequence(node.owner()) { classes[it]?.owner() }.any { it in viewModels } && node.isModel()) {
            report("Move nested model out of the ViewModel into a dedicated feature file")
        }
    }
    errors += dependencyViolations(classes, viewModels)
    return errors.sorted()
}

fun main(args: Array<String>) {
    val root = File(args[0])
    val classes = root.walkTopDown().filter { it.extension == "class" }.map { readClass(it.readBytes()) }.associateBy { it.name }
    val errors = violations(classes) + uiViolations(File(args[1]))
    errors.forEach(System.err::println)
    check(errors.isEmpty()) { "${errors.size} architecture violations" }
    println("Hermes architecture passed for ${classes.size} debug classes")
}
