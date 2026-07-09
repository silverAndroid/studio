package dev.rururu.symphony.server.workspace

import java.io.File

class WorkspaceManager(private val rootPath: String = "/tmp/symphony_workspaces") {

  init {
    File(rootPath).mkdirs()
  }

  fun prepareWorkspace(issueIdentifier: String): File {
    val sanitizedId = issueIdentifier.replace(Regex("[^A-Za-z0-9._-]"), "_")
    val workspaceDir = File(rootPath, sanitizedId)

    if (!workspaceDir.exists()) {
      workspaceDir.mkdirs()
      // Here we would typically initialize a git/jj repo
      initJujutsuRepo(workspaceDir)
    }

    return workspaceDir
  }

  private fun initJujutsuRepo(dir: File) {
    try {
      val process =
        ProcessBuilder("jj", "git", "init").directory(dir).redirectErrorStream(true).start()
      process.waitFor()
      println("Initialized jj repo in ${dir.absolutePath}")
    } catch (e: Exception) {
      println("Failed to initialize jj repo: ${e.message}")
    }
  }
}
