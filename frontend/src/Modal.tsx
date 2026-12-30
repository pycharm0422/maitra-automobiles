import { useEffect, useRef, type ReactNode } from "react";
import { still } from "./motion";

const CLOSING = 150;

/** A window over the page. Escape, the cross and a click outside all close it. */
export function Modal({ label, className, close, children }: { label: string; className?: string; close: () => void; children: ReactNode }) {
  const ref = useRef<HTMLDialogElement>(null);
  const timer = useRef<number>(undefined);
  useEffect(() => {
    ref.current?.showModal();
    return () => clearTimeout(timer.current);
  }, []);
  // The window fades out first. "close" then removes it from the page.
  const leave = () => {
    if (still()) return close();
    if (ref.current?.classList.contains("closing")) return;
    ref.current?.classList.add("closing");
    timer.current = window.setTimeout(close, CLOSING);
  };
  return (
    <dialog ref={ref} className={className} aria-label={label} onCancel={(e) => { e.preventDefault(); leave(); }}
      onMouseDown={(e) => { if (e.target === e.currentTarget) leave(); }}>
      <div className="modal-body">{children}</div>
      <button type="button" className="close" aria-label="Close" onClick={leave}>×</button>
    </dialog>
  );
}
