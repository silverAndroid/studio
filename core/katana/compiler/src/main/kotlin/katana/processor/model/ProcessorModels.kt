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

data class BindingKey(val type: String, val qualifier: String?) {
  fun asStorageKey(): String = if (qualifier.isNullOrBlank()) type else "$type|$qualifier"
}

data class SubcomponentDescriptor(
  val sourceModuleId: String,
  val sourceMetadata: String,
  val subcomponentQualifiedName: String,
  val exportedProviderKeys: List<String>,
  val exportedViewModelKeys: List<String>,
  val screens: List<ScreenInfo>,
)

data class AggregatedMetadata(val subcomponents: List<SubcomponentDescriptor>)
