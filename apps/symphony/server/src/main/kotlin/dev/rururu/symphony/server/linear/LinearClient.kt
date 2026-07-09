package dev.rururu.symphony.server.linear

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class GraphQLRequest(val query: String, val variables: Map<String, String>? = null)

@Serializable
data class LinearIssue(
  val id: String,
  val identifier: String,
  val title: String,
  val description: String?,
  val state: LinearState,
)

@Serializable data class LinearState(val name: String)

class LinearClient(private val apiKey: String) {
  private val client = HttpClient(CIO)
  private val json = Json { ignoreUnknownKeys = true }

  suspend fun fetchActiveIssues(teamId: String): List<LinearIssue> {
    val query =
      """
            query {
              team(id: "$teamId") {
                issues(filter: { state: { name: { in: ["Todo", "In Progress"] } } }) {
                  nodes {
                    id
                    identifier
                    title
                    description
                    state {
                      name
                    }
                  }
                }
              }
            }
        """
        .trimIndent()

    val response =
      client.post("https://api.linear.app/graphql") {
        header("Authorization", apiKey)
        contentType(ContentType.Application.Json)
        setBody(json.encodeToString(GraphQLRequest(query)))
      }

    // Basic parsing for the MVP
    // In a real app we'd parse the full GraphQL response hierarchy
    println("Linear Response: ${response.bodyAsText()}")
    return emptyList()
  }
}
