tasks.register<JacocoReport>("jvmTestCoverage") {
  dependsOn("jvmTest")
  group = "Verification"
  description = "Generate Jacoco coverage reports for the JVM target."

  reports {
    xml.required.set(true)
    html.required.set(true)
  }

  val classDirectories = fileTree("${project.layout.buildDirectory.get()}/classes/kotlin/jvm/main")
  val sourceDirectories = files("src/commonMain/kotlin", "src/jvmMain/kotlin")
  val executionData =
    fileTree(project.layout.buildDirectory.get()) { include("jacoco/jvmTest.exec") }

  this.classDirectories.setFrom(classDirectories)
  this.sourceDirectories.setFrom(sourceDirectories)
  this.executionData.setFrom(executionData)
}
