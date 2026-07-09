import "@typespec/http";
import "@typespec/rest";
import "@typespec/openapi3";

using TypeSpec.Http;
using TypeSpec.Rest;

@service(#{
  title: "Symphony Builder API"
})
namespace SymphonyBuilder;

model SpecDraft {
  @doc("The title of the proposed feature/app")
  title: string;

  @doc("The Markdown specification detailing the feature")
  content: string;

  @doc("Optional edge cases to flag")
  edgeCases?: string[];
}

model TicketResult {
  @doc("The internal ID in Linear")
  id: string;

  @doc("The human-readable identifier, e.g. SYM-123")
  identifier: string;

  @doc("URL to the ticket")
  url: string;
}

@route("/api/v1/specs")
namespace Specs {
  @doc("Creates a new application/feature spec and converts it into Linear tickets")
  @post
  op create(@body draft: SpecDraft): TicketResult[];
}
