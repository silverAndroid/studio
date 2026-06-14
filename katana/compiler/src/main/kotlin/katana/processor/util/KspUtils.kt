package katana.processor.util

import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSAnnotation
import com.google.devtools.ksp.symbol.KSClassDeclaration

fun KSAnnotated.getAnnotationsByType(qualifiedName: String): Sequence<KSAnnotation> =
  annotations.filter {
    it.annotationType.resolve().declaration.qualifiedName?.asString() == qualifiedName
  }

fun findQualifier(symbol: KSAnnotated): String? =
  symbol.annotations.firstNotNullOfOrNull { annotation ->
    val annotationType = annotation.annotationType.resolve().declaration as? KSClassDeclaration
    val isQualifier = annotationType?.getAnnotationsByType("katana.Qualifier")?.any() == true
    if (isQualifier) annotationType.qualifiedName?.asString() else null
  }
