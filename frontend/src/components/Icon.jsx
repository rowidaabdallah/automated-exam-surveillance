/**
 * Icon — a tiny inline SVG set so the UI has no icon-font or CDN dependency.
 * Every icon is a 24x24 stroke glyph (currentColor), sized by CSS.
 */
const P = {
  home: <><path d="M3 10.6 12 3l9 7.6V21a1 1 0 0 1-1 1h-5v-7H9v7H4a1 1 0 0 1-1-1z" /></>,
  users: <><path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2" /><circle cx="9" cy="7" r="4" /><path d="M22 21v-2a4 4 0 0 0-3-3.87" /><path d="M16 3.13a4 4 0 0 1 0 7.75" /></>,
  user: <><circle cx="12" cy="8" r="4" /><path d="M4 21v-1a8 8 0 0 1 16 0v1" /></>,
  school: <><path d="M3 21h18" /><path d="M5 21V8l7-4 7 4v13" /><path d="M9.5 11h1M13.5 11h1M9.5 15h1M13.5 15h1" /><path d="M10 21v-3h4v3" /></>,
  video: <><path d="M23 7.5 16 12l7 4.5z" /><rect x="1.5" y="5" width="14.5" height="14" rx="2.5" /></>,
  camera: <><path d="M2 8.5A2.5 2.5 0 0 1 4.5 6h8A2.5 2.5 0 0 1 15 8.5v7A2.5 2.5 0 0 1 12.5 18h-8A2.5 2.5 0 0 1 2 15.5z" /><path d="M15 10.5 22 7v10l-7-3.5z" /></>,
  activity: <><path d="M22 12h-4l-3 8.5L9 3.5 6 12H2" /></>,
  bell: <><path d="M18 8.5a6 6 0 0 0-12 0c0 6.5-2.5 8.5-2.5 8.5h17S18 15 18 8.5" /><path d="M13.7 20.5a2 2 0 0 1-3.4 0" /></>,
  play: <><path d="M6 3.5 20 12 6 20.5z" /></>,
  search: <><circle cx="11" cy="11" r="7.5" /><path d="M20.5 20.5 16.2 16.2" /></>,
  plus: <><path d="M12 5v14M5 12h14" /></>,
  pencil: <><path d="M12 20h9" /><path d="M16.5 3.5a2.12 2.12 0 0 1 3 3L7.5 18.5 3 20l1.5-4.5z" /></>,
  trash: <><path d="M3 6h18" /><path d="M8 6V4.5A1.5 1.5 0 0 1 9.5 3h5A1.5 1.5 0 0 1 16 4.5V6" /><path d="M19 6l-1 13.5a1.5 1.5 0 0 1-1.5 1.5h-9A1.5 1.5 0 0 1 6 19.5L5 6" /><path d="M10 11v6M14 11v6" /></>,
  eye: <><path d="M1.5 12S5.5 4.5 12 4.5 22.5 12 22.5 12 18.5 19.5 12 19.5 1.5 12 1.5 12z" /><circle cx="12" cy="12" r="3" /></>,
  eyeOff: <><path d="M17.9 17.9A9.7 9.7 0 0 1 12 19.5C5.5 19.5 1.5 12 1.5 12a17 17 0 0 1 4-5" /><path d="M9.9 4.8A9.7 9.7 0 0 1 12 4.5c6.5 0 10.5 7.5 10.5 7.5a17 17 0 0 1-2.2 3.2" /><path d="M9.9 9.9a3 3 0 0 0 4.2 4.2" /><path d="M2 2l20 20" /></>,
  mail: <><rect x="2" y="4.5" width="20" height="15" rx="2.5" /><path d="M2.5 7.5 12 13.5l9.5-6" /></>,
  lock: <><rect x="3.5" y="10.5" width="17" height="10.5" rx="2.5" /><path d="M7.5 10.5V7a4.5 4.5 0 0 1 9 0v3.5" /></>,
  arrowRight: <><path d="M4.5 12h15" /><path d="M13.5 6l6 6-6 6" /></>,
  arrowLeft: <><path d="M19.5 12h-15" /><path d="M10.5 18l-6-6 6-6" /></>,
  chevronLeft: <><path d="M15 5l-7 7 7 7" /></>,
  chevronRight: <><path d="M9 5l7 7-7 7" /></>,
  chevronDown: <><path d="M5 9l7 7 7-7" /></>,
  logout: <><path d="M9.5 21H5.5A2.5 2.5 0 0 1 3 18.5v-13A2.5 2.5 0 0 1 5.5 3h4" /><path d="M16 16.5l4.5-4.5L16 7.5" /><path d="M20.5 12H9" /></>,
  shield: <><path d="M12 21.5s8-4 8-9.5V5.5L12 2.5 4 5.5V12c0 5.5 8 9.5 8 9.5z" /></>,
  shieldCheck: <><path d="M12 21.5s8-4 8-9.5V5.5L12 2.5 4 5.5V12c0 5.5 8 9.5 8 9.5z" /><path d="M8.5 11.8l2.4 2.4 4.6-4.8" /></>,
  check: <><path d="M20 6.5 9 17.5l-5-5" /></>,
  close: <><path d="M18 6 6 18M6 6l12 12" /></>,
  monitor: <><rect x="2" y="3.5" width="20" height="13.5" rx="2.5" /><path d="M8.5 21h7M12 17v4" /></>,
  alertTriangle: <><path d="M10.3 3.9 1.8 18a2 2 0 0 0 1.7 3h17a2 2 0 0 0 1.7-3L13.7 3.9a2 2 0 0 0-3.4 0z" /><path d="M12 9v4.5M12 17.2h.01" /></>,
  alertCircle: <><circle cx="12" cy="12" r="9.5" /><path d="M12 7.5V13M12 16.6h.01" /></>,
  phone: <><rect x="6" y="2" width="12" height="20" rx="2.5" /><path d="M11 18.5h2" /></>,
  clock: <><circle cx="12" cy="12" r="9" /><path d="M12 7.2V12l3.2 2" /></>,
  filter: <><path d="M3 5.5h18M6.5 12h11M10 18.5h4" /></>,
  grid: <><rect x="3" y="3" width="7.5" height="7.5" rx="1.5" /><rect x="13.5" y="3" width="7.5" height="7.5" rx="1.5" /><rect x="3" y="13.5" width="7.5" height="7.5" rx="1.5" /><rect x="13.5" y="13.5" width="7.5" height="7.5" rx="1.5" /></>,
  cpu: <><rect x="6.5" y="6.5" width="11" height="11" rx="2" /><path d="M10 2.5v3M14 2.5v3M10 18.5v3M14 18.5v3M2.5 10h3M2.5 14h3M18.5 10h3M18.5 14h3" /></>,
  cap: <><path d="M22 9.5 12 4.5 2 9.5l10 5 10-5z" /><path d="M6 11.5V16c0 1.3 2.7 2.7 6 2.7s6-1.4 6-2.7v-4.5" /></>,
  expand: <><path d="M8 3.5H5.5A2 2 0 0 0 3.5 5.5V8M16 3.5h2.5a2 2 0 0 1 2 2V8M8 20.5H5.5a2 2 0 0 1-2-2V16M16 20.5h2.5a2 2 0 0 0 2-2V16" /></>,
  wifi: <><path d="M2.5 8.5a15 15 0 0 1 19 0" /><path d="M6 12.5a10 10 0 0 1 12 0" /><path d="M9.5 16.5a5 5 0 0 1 5 0" /><path d="M12 20.2h.01" /></>,
  volume: <><path d="M11 5 6.5 8.5H3v7h3.5L11 19z" /><path d="M15.5 9.5a3.5 3.5 0 0 1 0 5" /><path d="M18.5 6.5a7.5 7.5 0 0 1 0 11" /></>,
  refresh: <><path d="M20.5 12a8.5 8.5 0 1 1-2.6-6.1" /><path d="M20.5 4.5V11h-6" /></>,
  file: <><path d="M13.5 3H6.5A2 2 0 0 0 4.5 5v14a2 2 0 0 0 2 2h11a2 2 0 0 0 2-2V8.5z" /><path d="M13.5 3v5.5h6" /></>,
  send: <><path d="M21.5 2.5 11 13" /><path d="M21.5 2.5 15 21l-4-8-8-4z" /></>,
  sparkle: <><path d="M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8z" /></>,
}

export default function Icon({ name, size = 20, strokeWidth = 1.8, className, style }) {
  const paths = P[name]
  if (!paths) return null
  return (
    <svg
      viewBox="0 0 24 24"
      width={size}
      height={size}
      fill="none"
      stroke="currentColor"
      strokeWidth={strokeWidth}
      strokeLinecap="round"
      strokeLinejoin="round"
      className={className}
      style={style}
      aria-hidden="true"
      focusable="false"
    >
      {paths}
    </svg>
  )
}
