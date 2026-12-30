import { useEffect, useRef, type ReactNode } from "react";

/** A window over the page. Escape, the cross and a click outside all close it. */
export function Modal({ label, className, close, children }: { label: string; className?: string; close: () => void; children: ReactNode }) {
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => { ref.current?.showModal(); }, []);
  return (
    <dialog ref={ref} className={className} aria-label={label} onCancel={(e) => { e.preventDefault(); close(); }}
      onMouseDown={(e) => { if (e.target === e.currentTarget) close(); }}>
      <div className="modal-body">{children}</div>
      <button type="button" className="close" aria-label="Close" onClick={close}>×</button>
    </dialog>
  );
}
