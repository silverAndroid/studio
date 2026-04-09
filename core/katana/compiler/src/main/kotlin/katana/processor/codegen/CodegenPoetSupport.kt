package katana.processor.codegen

import com.google.devtools.ksp.symbol.KSType
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.ksp.toTypeName

internal object CodegenPoetSupport {
  val katanaComponent = ClassName("katana", "KatanaComponent")
  val katanaSubcomponent = ClassName("katana", "KatanaSubcomponent")
  val viewModelFactoryProvider = ClassName("katana", "ViewModelFactoryProvider")
  val katanaCreationExtras = ClassName("katana", "KatanaCreationExtras")

  val creationExtras = ClassName("androidx.lifecycle.viewmodel", "CreationExtras")
  val mutableCreationExtras = ClassName("androidx.lifecycle.viewmodel", "MutableCreationExtras")
  val viewModel = ClassName("androidx.lifecycle", "ViewModel")
  val viewModelProvider = ClassName("androidx.lifecycle", "ViewModelProvider")

  val navKey = ClassName("androidx.navigation3.runtime", "NavKey")
  val entryProviderScope = ClassName("androidx.navigation3.runtime", "EntryProviderScope")
  val polymorphicModuleBuilder =
    ClassName("kotlinx.serialization.modules", "PolymorphicModuleBuilder")

  val savedStateConfiguration =
    ClassName("androidx.savedstate.serialization", "SavedStateConfiguration")
  val serializersModule = ClassName("kotlinx.serialization.modules", "SerializersModule")

  val composable = ClassName("androidx.compose.runtime", "Composable")
}

internal fun KSType.toPoetTypeName(): TypeName = toTypeName()

internal fun fqcnOrGuess(fqcn: String): ClassName = ClassName.bestGuess(fqcn)
