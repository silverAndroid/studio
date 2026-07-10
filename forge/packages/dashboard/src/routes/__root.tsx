import {
  createRootRoute,
  HeadContent,
  Link,
  Outlet,
  Scripts,
} from "@tanstack/react-router";
import type { ReactNode } from "react";
import styles from "../styles.css?url";

const navigation = [
  ["Overview", "/#overview"],
  ["Run", "/#run"],
  ["Decisions", "/#decisions"],
  ["Workspace", "/#workspace"],
  ["Operations", "/#operations"],
  ["Preview", "/#preview"],
] as const;

export const Route = createRootRoute({
  head: () => ({
    links: [{ rel: "stylesheet", href: styles }],
    meta: [
      { charSet: "utf-8" },
      { name: "viewport", content: "width=device-width, initial-scale=1" },
      { name: "theme-color", content: "#12130f" },
      { title: "Forge Control Room" },
    ],
  }),
  component: AppShell,
  pendingComponent: LoadingState,
  errorComponent: ({ error, reset }) => (
    <StatePage title="The forge stalled" detail={error.message}>
      <button type="button" onClick={reset}>
        Try again
      </button>
    </StatePage>
  ),
  notFoundComponent: () => (
    <StatePage title="Nothing here" detail="This route does not exist." />
  ),
  shellComponent: RootDocument,
});

function AppShell() {
  return (
    <div className="shell">
      <a className="skip-link" href="#main-content">
        Skip to content
      </a>
      <aside className="sidebar">
        <Link className="brand" to="/" aria-label="Forge home">
          <span>F</span>
          <strong>Forge</strong>
        </Link>
        <nav aria-label="Primary navigation">
          {navigation.map(([label, href]) => (
            <a href={href} key={label}>
              {label}
            </a>
          ))}
        </nav>
        <div className="connection">
          <span className="pulse" aria-hidden="true" />
          Orchestrator live
        </div>
      </aside>
      <div className="page">
        <Outlet />
      </div>
    </div>
  );
}

function LoadingState() {
  return (
    <StatePage title="Heating the forge" detail="Loading workspace state…">
      <div className="loader" aria-hidden="true" />
    </StatePage>
  );
}

function StatePage({
  title,
  detail,
  children,
}: {
  title: string;
  detail: string;
  children?: ReactNode;
}) {
  return (
    <main className="state-page" id="main-content">
      <p className="eyebrow">Forge</p>
      <h1>{title}</h1>
      <p>{detail}</p>
      {children}
    </main>
  );
}

function RootDocument({ children }: { children: ReactNode }) {
  return (
    <html lang="en">
      <head>
        <HeadContent />
      </head>
      <body>
        {children}
        <Scripts />
      </body>
    </html>
  );
}
