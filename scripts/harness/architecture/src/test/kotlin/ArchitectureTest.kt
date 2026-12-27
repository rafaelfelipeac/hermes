package hermes.architecture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.AnnotationNode
import org.objectweb.asm.tree.ClassNode

private class StateHolder {
    class Helper

    data class State(val value: Int)

    enum class Mode { READY }

    sealed interface Event
}

class ArchitectureTest {
    private fun compiled(type: Class<*>): ClassNode =
        readClass(type.getResourceAsStream("/${type.name.replace('.', '/')}.class")!!.use { it.readBytes() })

    private val base =
        ClassNode().apply {
            name = "sample/Base"
            superName = "androidx/lifecycle/ViewModel"
            access = Opcodes.ACC_ABSTRACT
        }

    private val holder =
        compiled(StateHolder::class.java).apply {
            superName = base.name
            invisibleAnnotations = mutableListOf(AnnotationNode("Ldagger/hilt/android/lifecycle/HiltViewModel;"))
            methods.single { it.name == "<init>" }.visibleAnnotations = mutableListOf(AnnotationNode("Ljavax/inject/Inject;"))
        }

    private fun errors(vararg extra: ClassNode) = violations(listOf(base, holder, *extra).associateBy { it.name })

    @Test
    fun acceptsInjectedIndirectSubclassWithPlainHelper() {
        assertEquals(emptyList<String>(), errors(compiled(StateHolder.Helper::class.java)))
    }

    @Test
    fun rejectsSimilarAnnotationName() {
        holder.invisibleAnnotations.single().desc = "Lsample/HiltViewModel;"
        assertTrue(errors().single().contains("@HiltViewModel"))
    }

    @Test
    fun injectionOnAnotherMethodDoesNotCount() {
        holder.methods.single { it.name == "<init>" }.name = "inject"
        assertTrue(errors().single().contains("@Inject constructor"))
    }

    @Test
    fun rejectsOnlyNestedModels() {
        for (type in listOf(StateHolder.State::class.java, StateHolder.Mode::class.java, StateHolder.Event::class.java)) {
            val model = compiled(type)
            assertTrue(errors(model).single().contains("nested model"))
            model.innerClasses.clear()
            assertTrue(errors(model).isEmpty())
        }
    }

    @Test
    fun requiresModuleInCoreOrFeatureDi() {
        val module =
            ClassNode().apply {
                visibleAnnotations = mutableListOf(AnnotationNode("Ldagger/Module;"))
            }
        for (pkg in listOf("core/di", "features/settings/di")) {
            module.name = "com/rafaelfelipeac/hermes/$pkg/Bindings"
            assertTrue(errors(module).isEmpty())
        }
        module.name = "com/rafaelfelipeac/hermes/features/settings/data/Bindings"
        assertTrue(errors(module).single().contains("Move @Module"))
    }

    @Test
    fun rejectsMissingCompiledInputs() {
        assertThrows(IllegalArgumentException::class.java) { violations(emptyMap()) }
        assertThrows(IllegalArgumentException::class.java) { violations(mapOf(base.name to base)) }
    }
}
