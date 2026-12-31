import type { SocialLink } from "./api";

const ICONS: Record<string, React.ReactNode> = {
  "facebook.com": <path fill="currentColor" d="M13.6 21v-8h2.7l.5-3.3h-3.2V7.6c0-.9.4-1.8 1.8-1.8H17V3.1S15.8 2.9 14.7 2.9c-2.7 0-4.4 1.6-4.4 4.5v2.3H7.3V13h3v8z" />,
  "instagram.com": <g fill="none" stroke="currentColor" strokeWidth="1.9"><rect x="3.5" y="3.5" width="17" height="17" rx="4.8" /><circle cx="12" cy="12" r="4" /><circle cx="16.9" cy="7.1" r=".6" fill="currentColor" /></g>,
  "youtube.com": <path fill="currentColor" fillRule="evenodd" d="M5 5.5h14A2.5 2.5 0 0 1 21.5 8v8a2.5 2.5 0 0 1-2.5 2.5H5A2.5 2.5 0 0 1 2.5 16V8A2.5 2.5 0 0 1 5 5.5zM10 8.8v6.4l5.4-3.2z" />,
};
const OTHER = <g fill="none" stroke="currentColor" strokeWidth="1.8"><circle cx="12" cy="12" r="8.8" /><path d="M3.2 12h17.6M12 3.2c5 5.2 5 12.4 0 17.6M12 3.2c-5 5.2-5 12.4 0 17.6" /></g>;

/** Finds the picture for a site by its address, or a globe for a site that has none. */
function icon(url: string) {
  const host = new URL(url).hostname;
  return Object.entries(ICONS).find(([site]) => host === site || host.endsWith(`.${site}`))?.[1] ?? OTHER;
}

/** The business's pages on other sites, as the admin entered them. */
export function Social({ links }: { links: SocialLink[] }) {
  return <ul className="social">{links.map((l) => <li key={l.name + l.url}>
    <a href={l.url} target="_blank" rel="noopener noreferrer"><svg viewBox="0 0 24 24" width="22" height="22" aria-hidden="true">{icon(l.url)}</svg>{l.name}</a>
  </li>)}</ul>;
}
