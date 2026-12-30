import { useEffect } from "react";
import { useStore } from "./store";

const SHOWN_FOR = 4000;

/** The green strip on top of the page, for example after an enquiry. */
export function News() {
  const { news, announce } = useStore();
  useEffect(() => {
    if (!news) return;
    const timer = setTimeout(() => announce(""), SHOWN_FOR);
    return () => clearTimeout(timer);
  }, [news, announce]);
  return <div role="status">{news && <p className="news"><span aria-hidden="true">✓</span> {news}</p>}</div>;
}
