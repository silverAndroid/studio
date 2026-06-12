package katana.processor.model

data class ScreenInfo(
  val name: String,
  val packageName: String,
  val navKeyQualifiedName: String,
  val navKeySimpleName: String,
  val viewModelQualifiedName: String,
  val viewModelSimpleName: String,
  val isFunction: Boolean,
)

enum class BindingScope {
  SCREEN,
  SINGLETON,
}

data class BindingKey(val type: String, val qualifier: String?) {
  fun asStorageKey(): String = if (qualifier.isNullOrBlank()) type else "$type|$qualifier"
}

data class BindingEntry(
  val key: BindingKey,
  val scope: BindingScope,
  val kind: BindingKind,
  val aliasTarget: BindingKey? = null,
) {
  fun asStorageKey(): String = key.asStorageKey()
}

enum class BindingKind {
  PROVIDES,
  BINDS,
}

data class SubcomponentDescriptor(
  val sourceModuleId: String,
  val sourceMetadata: String,
  val subcomponentQualifiedName: String,
  val exportedProviderKeys: List<String>,
  val singletonProviderKeys: List<String>,
  val exportedViewModelKeys: List<String>,
  val screens: List<ScreenInfo>,
  val requiredProviderKeys: List<String> = emptyList(),
)

data class AggregatedMetadata(val subcomponents: List<SubcomponentDescriptor>)

data class KatanaAppParameter(
  val name: String,
  val type: String,
  val hasDefault: Boolean,
  val isContentLambda: Boolean,
)

data class KatanaAppModel(val parameters: List<KatanaAppParameter>) {
  val contentParameter: KatanaAppParameter?
    get() = parameters.firstOrNull { it.isContentLambda }

  val forwardedParameters: List<KatanaAppParameter>
    get() = parameters.filterNot { it.isContentLambda }
}
