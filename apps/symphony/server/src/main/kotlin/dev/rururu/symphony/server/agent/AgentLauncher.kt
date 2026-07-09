package dev.rururu.symphony.server.agent

import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AgentLauncher {

  suspend fun launchHermes(workspace: File, issueTitle: String, issueDescription: String?) {
    withContext(Dispatchers.IO) {
      val systemPrompt =
        """
                You are an autonomous AI coding agent operating inside a secure workspace.
                You MUST follow a strict Red-Green TDD (Test-Driven Development) loop.
                1. Write a failing test first.
                2. Implement the minimum code to make it pass.
                3. Ensure at least 80% test coverage (Unit, Integration, Contract, Screenshot).

                You are working in a Jujutsu (jj) version controlled repository, not Git.
                When you are done with a feature, create an atomic commit using `jj commit -m "feat: your message"`.
                Follow Conventional Commits strictly.

                Your task is to implement the following issue:
                Title: $issueTitle
                Description: ${issueDescription ?: "No description provided."}
            """
          .trimIndent()

      // Write the prompt to a file in the workspace so hermes can read it
      val promptFile = File(workspace, ".symphony_prompt.txt")
      promptFile.writeText(systemPrompt)

      // Launch hermes-agent (assuming it's installed globally on the system)
      println("Launching hermes-agent in ${workspace.absolutePath}")
      try {
        val process =
          ProcessBuilder("hermes-agent", "--prompt-file", ".symphony_prompt.txt")
            .directory(workspace)
            .redirectOutput(ProcessBuilder.Redirect.INHERIT)
            .redirectError(ProcessBuilder.Redirect.INHERIT)
            .start()

        val exitCode = process.waitFor()
        println("hermes-agent exited with code $exitCode")
      } catch (e: Exception) {
        println("Failed to launch hermes-agent. Ensure it is installed. Error: ${e.message}")
      }
    }
  }
}
