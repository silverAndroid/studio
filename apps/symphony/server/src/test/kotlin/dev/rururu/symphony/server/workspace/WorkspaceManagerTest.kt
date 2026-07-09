package dev.rururu.symphony.server.workspace

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class WorkspaceManagerTest :
  StringSpec({
    "prepareWorkspace creates directory" {
      val rootPath = "/tmp/test_symphony_workspaces"
      val manager = WorkspaceManager(rootPath)

      val issueId = "TEST-123"
      val workspace = manager.prepareWorkspace(issueId)

      workspace.exists() shouldBe true
      workspace.isDirectory shouldBe true

      // Cleanup
      workspace.deleteRecursively()
      File(rootPath).deleteRecursively()
    }
  })
