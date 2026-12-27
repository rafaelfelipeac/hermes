package hermes.architecture

import org.objectweb.asm.Opcodes
import org.objectweb.asm.commons.ClassRemapper
import org.objectweb.asm.commons.Remapper
import org.objectweb.asm.tree.ClassNode

private const val ROOT = "com/rafaelfelipeac/hermes/"
private const val SETTINGS = "${ROOT}features/settings/presentation/SettingsViewModel"
private const val SEEDER = "${ROOT}core/debug/DemoDataSeeder"
private const val GEOMETRY = "androidx/compose/ui/geometry/"
private const val RUNTIME = "androidx/compose/runtime/"
private const val OFFSET = "${GEOMETRY}Offset"
private const val RECT = "${GEOMETRY}Rect"
private val dragUi =
    mapOf(
        "CategoryDragStart" to setOf(OFFSET, RECT),
        "CategoryAutoScrollStep" to setOf(OFFSET),
        "CategoryDragRowBounds" to setOf(RECT),
        "CategoryAutoScrollContext" to setOf(RECT),
        "CategoryDragController" to
            setOf(
                OFFSET, RECT, "$OFFSET\$Companion", "$RECT\$Companion",
                "${RUNTIME}FloatState", "${RUNTIME}MutableFloatState", "${RUNTIME}MutableState",
                "${RUNTIME}PrimitiveSnapshotStateKt", "${RUNTIME}SnapshotMutationPolicy",
                "${RUNTIME}SnapshotStateKt", "${RUNTIME}Stable", "${RUNTIME}State",
            ),
        "CategoryDragRulesKt" to
            setOf(
                OFFSET, RECT, "${RUNTIME}Composable", "${RUNTIME}Composer",
                "${RUNTIME}Composer\$Companion", "${RUNTIME}ComposerKt", "${RUNTIME}internal/FunctionKeyMeta",
            ),
    ).mapKeys { (name, _) -> "${ROOT}features/categories/presentation/$name" }
private val storageSuffixes = listOf("Dao", "Database")
private val repositorySuffixes = listOf("Repository", "RepositoryImpl")

private fun references(node: ClassNode): Set<String> {
    val names = mutableSetOf<String>()
    val collector =
        object : Remapper(Opcodes.ASM9) {
            override fun map(internalName: String): String {
                names.add(internalName)
                return internalName
            }
        }
    node.accept(ClassRemapper(ClassNode(), collector))
    return names - "androidx/compose/runtime/internal/StabilityInferred"
}

private fun String.isStorage(): Boolean =
    startsWith("androidx/datastore/") || startsWith("androidx/room/") ||
        (startsWith(ROOT) && storageSuffixes.any { endsWith(it) })

private fun String.isRepository(): Boolean = startsWith(ROOT) && repositorySuffixes.any { endsWith(it) }

private fun String.isPlatform(): Boolean = startsWith("android/") || startsWith("androidx/compose/")

private fun pathsTo(
    graph: Map<String, Set<String>>,
    forbidden: (String) -> Boolean,
    boundary: (String) -> Boolean,
): Map<String, List<String>> {
    val callers = mutableMapOf<String, MutableList<String>>()
    val paths = mutableMapOf<String, List<String>>()
    for ((from, targets) in graph) {
        if (boundary(from)) continue
        for (target in targets) {
            if (forbidden(target)) paths[target] = listOf(target)
            callers.getOrPut(target) { mutableListOf() }.add(from)
        }
    }
    val queue = ArrayDeque(paths.keys.sorted())
    while (queue.isNotEmpty()) {
        val target = queue.removeFirst()
        for (caller in callers[target].orEmpty()) {
            if (caller in paths) continue
            paths[caller] = listOf(caller) + paths.getValue(target)
            queue.addLast(caller)
        }
    }
    return paths
}

internal fun dependencyViolations(
    classes: Map<String, ClassNode>,
    viewModels: Set<String>,
): List<String> {
    fun String.isViewModel() = substringBefore('$') in viewModels
    val graph = classes.mapValues { (_, node) -> references(node) }
    val ui = pathsTo(graph, { it.isStorage() || it.isRepository() }, { it.isViewModel() })
    val storage =
        pathsTo(
            graph.mapValues { (name, deps) -> if (name.substringBefore('$') == SETTINGS) deps - SEEDER else deps },
            String::isStorage,
            String::isRepository,
        )
    val domain = pathsTo(graph, String::isPlatform, { false })
    val errors = mutableListOf<String>()
    for ((name, node) in classes) {
        fun report(
            path: List<String>?,
            rule: String,
        ) {
            if (path == null) return
            val trace = path.joinToString(" -> ") { it.removePrefix(ROOT).replace('/', '.') }
            errors += "error ${node.sourceFile}: $rule via $trace"
        }
        if (name.isViewModel()) {
            report(storage[name], "Use a repository for persistence")
        } else if ("/ui/" in name || "/presentation/" in name) {
            report(ui[name], "Access persistence through a ViewModel")
        }
        if ("/domain/" in name) {
            report(domain[name], "Keep domain code platform independent")
        } else if (node.sourceFile?.endsWith("Rules.kt") == true) {
            val target = (graph.getValue(name) - dragUi[name].orEmpty()).filter(String::isPlatform).minOrNull()
            if (target != null) report(listOf(name, target), "Keep pure rules platform independent")
        }
    }
    return errors
}
