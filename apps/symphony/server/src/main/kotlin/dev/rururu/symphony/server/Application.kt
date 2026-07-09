package dev.rururu.symphony.server

import dev.rururu.symphony.server.agent.AgentLauncher
import dev.rururu.symphony.server.linear.LinearClient
import dev.rururu.symphony.server.workspace.WorkspaceManager
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

fun main() {
  val apiKey = System.getenv("LINEAR_API_KEY") ?: "mock-api-key"
  val teamId = System.getenv("LINEAR_TEAM_ID") ?: "mock-team"

  val linearClient = LinearClient(apiKey)
  val workspaceManager = WorkspaceManager()
  val agentLauncher = AgentLauncher()

  println("Starting Symphony Orchestrator...")

  val server =
    embeddedServer(Netty, port = 8080) {
      // Ktor routing for health checks / webhooks could go here
    }

  server.start(wait = false)

  // Polling Loop
  runBlocking {
    launch {
      while (true) {
        try {
          println("Polling Linear for new tasks...")
          val issues = linearClient.fetchActiveIssues(teamId)

          for (issue in issues) {
            println("Processing issue: ${issue.identifier} - ${issue.title}")
            val workspace = workspaceManager.prepareWorkspace(issue.identifier)
            agentLauncher.launchHermes(workspace, issue.title, issue.description)
          }
        } catch (e: Exception) {
          println("Error in polling loop: ${e.message}")
        }
        delay(30_000) // Poll every 30 seconds
      }
    }
  }
}
