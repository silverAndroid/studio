import { createFileRoute } from "@tanstack/react-router";
import { useEffect, useReducer, useRef, useState } from "react";
import { Panel, Stat, Status } from "../components/ui";
import { api, type Issue, type Run } from "../lib/client";
import {
  initialLiveRunState,
  pendingActionCount,
  reduceRunEvent,
  streamRunEvents,
} from "../lib/events";
import {
  approval,
  diff,
  files,
  issue as fixtureIssue,
  output as fixtureOutput,
  run as fixtureRun,
  metrics,
  plan,
  preview,
  prompt,
  runners,
  workflow,
} from "../lib/fixtures";

export const Route = createFileRoute("/")({ component: Dashboard });

const formatStack = (value: string | null) =>
  value?.replaceAll("_", " ") ?? "Unselected";
const formatTime = (milliseconds: number | null) =>
  milliseconds === null ? "—" : `${Math.round(milliseconds / 60000)}m`;

function Dashboard() {
  const [notice, setNotice] = useState("Loading Forge activity");
  const [answer, setAnswer] = useState("");
  const [workflowSource, setWorkflowSource] = useState(workflow.source);
  const [currentIssue, setCurrentIssue] = useState<Issue>(fixtureIssue);
  const [currentRun, setCurrentRun] = useState<Run>(fixtureRun);
  const [live, dispatchEvent] = useReducer(reduceRunEvent, initialLiveRunState);
  const liveRef = useRef(live);
  liveRef.current = live;

  useEffect(() => {
    let active = true;
    void Promise.all([api.issues(), api.runs()])
      .then(([issues, runs]) => {
        if (!active) return;
        const nextRun = runs.items[0];
        const nextIssue = nextRun
          ? issues.items.find(({ id }) => id === nextRun.issueId)
          : issues.items[0];
        if (nextRun) setCurrentRun(nextRun);
        if (nextIssue) setCurrentIssue(nextIssue);
        setNotice(
          nextRun
            ? `Loaded ${runs.items.length} run${runs.items.length === 1 ? "" : "s"}`
            : "No persisted runs yet",
        );
      })
      .catch((error: unknown) => {
        if (active)
          setNotice(
            `Using development fixtures: ${error instanceof Error ? error.message : "API unavailable"}`,
          );
      });
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    void streamRunEvents(
      currentRun.id,
      () => liveRef.current.lastSequence,
      dispatchEvent,
      controller.signal,
    );
    return () => controller.abort();
  }, [currentRun.id]);

  const act = (message: string) => setNotice(message);
  const control = async (action: "start" | "stop" | "retry") => {
    try {
      const result = await api.controlRun(currentRun.id, {
        action,
        expectedState: currentRun.state,
        idempotencyKey: crypto.randomUUID(),
      });
      setCurrentRun(result.run);
      setNotice(
        result.accepted ? `${action} accepted` : `${action} already applied`,
      );
    } catch (error) {
      setNotice(error instanceof Error ? error.message : `${action} failed`);
    }
  };
  const output = live.logs.length > 0 ? live.logs : fixtureOutput;
  const issue = currentIssue;
  const run = currentRun;
  const pending = pendingActionCount(live);

  return (
    <main id="main-content" tabIndex={-1}>
      <header className="topbar">
        <div>
          <p className="eyebrow">Control room</p>
          <h1>Build activity</h1>
        </div>
        <div className="notification" role="status" aria-live="polite">
          <span>{pending}</span>
          {notice}
        </div>
      </header>

      <section className="hero" id="overview" aria-labelledby="overview-title">
        <div>
          <Status tone={run.state === "succeeded" ? "good" : "warning"}>
            {live.state ?? run.state.replaceAll("_", " ")}
          </Status>
          <h2 id="overview-title">{issue.title}</h2>
          <p>{issue.description}</p>
        </div>
        <dl>
          <div>
            <dt>Issue</dt>
            <dd>{issue.identifier}</dd>
          </div>
          <div>
            <dt>Stack</dt>
            <dd>{formatStack(run.selectedStack)}</dd>
          </div>
          <div>
            <dt>Attempt</dt>
            <dd>{run.attempt}</dd>
          </div>
        </dl>
      </section>

      <div className="dashboard-grid">
        <Panel
          id="run"
          eyebrow="Live run"
          title="Output stream"
          actions={
            <>
              <Status tone="good">Connected</Status>
              <button
                type="button"
                className="quiet"
                onClick={() => void control("stop")}
              >
                Stop
              </button>
            </>
          }
        >
          <div
            className="terminal"
            role="log"
            aria-label="Run output"
            aria-live="polite"
          >
            {output.map((line) => (
              <p key={line.content}>
                <span>{line.stream}</span>
                {line.content}
              </p>
            ))}
            <span className="cursor" aria-hidden="true" />
          </div>
        </Panel>

        <Panel id="decisions" eyebrow="Human loop" title="Pending decisions">
          <div className="decision-stack">
            <article className="decision">
              <Status tone="warning">Question</Status>
              <h3>{prompt.question}</h3>
              <fieldset>
                <legend className="sr-only">
                  Choose a persistence approach
                </legend>
                {prompt.options.map((option) => (
                  <label key={option.id}>
                    <input
                      type="radio"
                      name="prompt"
                      value={option.id}
                      onChange={() => setAnswer(option.id)}
                    />
                    <span>
                      <strong>{option.label}</strong>
                      <small>{option.description}</small>
                    </span>
                  </label>
                ))}
              </fieldset>
              <div className="actions">
                <button
                  type="button"
                  disabled={!answer}
                  onClick={() => act("Prompt answer recorded")}
                >
                  Submit answer
                </button>
                <button
                  type="button"
                  className="quiet"
                  onClick={() => setAnswer("custom")}
                >
                  Write another answer
                </button>
              </div>
            </article>
            <article className="decision">
              <Status tone="warning">Plan v{plan.version}</Status>
              <h3>{plan.productBrief}</h3>
              <ol className="steps">
                {plan.steps.map((step) => (
                  <li key={step.id}>
                    <strong>{step.title}</strong>
                    <span>{step.description}</span>
                  </li>
                ))}
              </ol>
              <div className="actions">
                <button type="button" onClick={() => act("Plan approved")}>
                  Approve plan
                </button>
                <button
                  type="button"
                  className="quiet"
                  onClick={() => act("Plan revision requested")}
                >
                  Request revision
                </button>
                <button
                  type="button"
                  className="danger-link"
                  onClick={() => act("Plan rejected")}
                >
                  Reject
                </button>
              </div>
            </article>
            <article className="decision command">
              <Status tone="danger">Command exception</Status>
              <h3>
                <code>
                  {approval.command.executable}{" "}
                  {approval.command.args.join(" ")}
                </code>
              </h3>
              <p>{approval.command.reason}</p>
              <dl>
                <div>
                  <dt>Working directory</dt>
                  <dd>{approval.command.cwd}</dd>
                </div>
                <div>
                  <dt>One-time</dt>
                  <dd>Yes</dd>
                </div>
              </dl>
              <div className="actions">
                <button
                  type="button"
                  onClick={() => act("One-time command approved")}
                >
                  Approve once
                </button>
                <button
                  type="button"
                  className="danger-link"
                  onClick={() => act("Command rejected")}
                >
                  Reject
                </button>
              </div>
            </article>
          </div>
        </Panel>

        <Panel
          id="workspace"
          eyebrow="Workspace"
          title="Files and changes"
          actions={<Status>{diff.revision}</Status>}
        >
          <div className="workspace-grid">
            <ul className="file-tree" aria-label="Workspace files">
              {files.map((file) => (
                <li key={file.path}>
                  <button type="button">
                    <span aria-hidden="true">
                      {file.kind === "directory" ? "▸" : "·"}
                    </span>
                    {file.path}
                  </button>
                </li>
              ))}
            </ul>
            <section className="diff" aria-label="Selected file diff">
              <pre>
                <code>{diff.files[0]?.patch}</code>
              </pre>
            </section>
          </div>
        </Panel>

        <Panel
          id="workflow"
          eyebrow="Policy"
          title="WORKFLOW configuration"
          actions={<Status tone="good">Valid · v{workflow.version}</Status>}
        >
          <label className="editor-label" htmlFor="workflow-source">
            Workflow source
          </label>
          <textarea
            id="workflow-source"
            className="editor"
            spellCheck={false}
            value={workflowSource}
            onChange={(event) => setWorkflowSource(event.target.value)}
          />
          <div className="actions">
            <button
              type="button"
              disabled={workflowSource === workflow.source}
              onClick={() => act("Workflow validation passed")}
            >
              Validate changes
            </button>
            <button
              type="button"
              className="quiet"
              onClick={() => setWorkflowSource(workflow.source)}
            >
              Reset
            </button>
          </div>
        </Panel>

        <Panel id="operations" eyebrow="Fleet" title="Runners">
          <div className="runner-list">
            {runners.map((runner) => (
              <article key={runner.id}>
                <div>
                  <span
                    className={`runner-dot ${runner.status}`}
                    aria-hidden="true"
                  />
                  <div>
                    <h3>{runner.name}</h3>
                    <p>
                      {runner.architecture} ·{" "}
                      {runner.capabilities
                        .map(
                          (capability) =>
                            `${capability.name} ${capability.version ?? ""}`,
                        )
                        .join(", ")}
                    </p>
                  </div>
                </div>
                <div>
                  <Status
                    tone={runner.status === "online" ? "good" : "warning"}
                  >
                    {runner.status}
                  </Status>
                  <small>
                    {runner.activeJobs}/{runner.maxConcurrency} jobs
                  </small>
                </div>
              </article>
            ))}
          </div>
        </Panel>

        <Panel id="metrics" eyebrow="Last seven days" title="Metrics">
          <div className="stats">
            <Stat
              label="Runs"
              value={String(metrics.runs)}
              detail={`${metrics.succeeded} succeeded`}
            />
            <Stat
              label="Success"
              value={`${Math.round((metrics.succeeded / metrics.runs) * 100)}%`}
              detail={`${metrics.failed} failed`}
            />
            <Stat
              label="Average run"
              value={formatTime(metrics.averageDurationMs)}
              detail={`${metrics.retries} retries`}
            />
            <Stat
              label="Model cost"
              value={`$${metrics.costUsd.toFixed(2)}`}
              detail={`${(metrics.inputTokens + metrics.outputTokens).toLocaleString()} tokens`}
            />
          </div>
        </Panel>

        <Panel
          id="preview"
          eyebrow="Runner preview"
          title="Generated application"
          actions={
            <>
              <Status tone="good">{preview.status}</Status>
              <a
                className="button-link"
                href={preview.path}
                target="_blank"
                rel="noreferrer"
              >
                Open tab
              </a>
            </>
          }
        >
          <p className="warning" role="note">
            Preview content is generated code and is isolated in a sandbox.
          </p>
          <div className="preview-frame">
            <iframe
              title="Generated todo application preview"
              src={preview.path}
              sandbox="allow-forms allow-modals allow-scripts allow-same-origin"
            />
          </div>
        </Panel>
      </div>
    </main>
  );
}
