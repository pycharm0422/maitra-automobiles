import type { ReactNode } from "react";

/** A table that scrolls sideways on small screens. Shows the "empty" text when there are no rows. */
export function Table({ head, empty, children }: { head: string[]; empty: string; children: ReactNode[] }) {
  if (!children.length) return <p className="empty">{empty}</p>;
  return <div className="table" tabIndex={0} role="region" aria-label="Table"><table><thead><tr>{head.map((h, i) => <th key={i} scope="col">{h}</th>)}</tr></thead><tbody>{children}</tbody></table></div>;
}
