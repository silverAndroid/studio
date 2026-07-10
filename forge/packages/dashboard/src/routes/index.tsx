import { createFileRoute } from "@tanstack/react-router";

export const Route = createFileRoute("/")({ component: Dashboard });

function Dashboard() {
  return (
    <main>
      <p className="eyebrow">Forge</p>
      <h1>Side projects, forged with intent.</h1>
      <p className="status">Dashboard shell is healthy and ready.</p>
    </main>
  );
}
