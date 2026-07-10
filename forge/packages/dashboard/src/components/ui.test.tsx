import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it } from "vitest";
import { Panel, Stat, Status } from "./ui";

describe("dashboard primitives", () => {
  it("associates panel regions with their headings", () => {
    const markup = renderToStaticMarkup(
      <Panel id="runner" eyebrow="Fleet" title="Runners">
        <p>Ready</p>
      </Panel>,
    );
    expect(markup).toContain(
      '<section class="panel" id="runner" aria-labelledby="runner-title">',
    );
    expect(markup).toContain('<h2 id="runner-title">Runners</h2>');
  });

  it("renders statuses and metric labels as text", () => {
    const markup = renderToStaticMarkup(
      <>
        <Status tone="good">Connected</Status>
        <Stat label="Runs" value="12" detail="9 succeeded" />
      </>,
    );
    expect(markup).toContain("Connected");
    expect(markup).toContain("Runs");
    expect(markup).toContain("9 succeeded");
  });
});
