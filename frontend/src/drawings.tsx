import { useId, type CSSProperties, type ReactNode } from "react";
import type { Vehicle } from "./api";
import { CATEGORIES } from "./format";

const PAINTS: [string, string][] = [["white", "#eceef1"], ["silver", "#c3c9d0"], ["grey", "#6f7680"], ["black", "#34383f"], ["midnight", "#27457f"], ["blue", "#3568b8"],
  ["mint", "#bfd9a8"], ["green", "#4c8a63"], ["bronze", "#a9764a"], ["red", "#d13a34"], ["yellow", "#f2bf1d"], ["orange", "#e8792b"], ["brown", "#7a5238"]];
/** Finds the paint for a colour name, or a blue-grey for one that it does not know. */
const paint = (colour: string) => PAINTS.find(([name]) => colour.toLowerCase().includes(name))?.[1] ?? "#7d8ca3";

/** Bright paint suits a dark room, pale paint a night sky, and everything else a plain light wall. */
export function scene(colour: string) {
  const c = colour.toLowerCase();
  if (/red|orange|yellow/.test(c)) return "garage";
  return /white|silver/.test(c) ? "night" : "plain";
}

/** "--turns" is how often the wheel turns while the vehicle moves by its own width. See motion.css. */
export function Wheel({ x, y, r, spokes = 5, knobbly }: { x: number; y: number; r: number; spokes?: number; knobbly?: boolean }) {
  const rim = r * 0.68;
  return (
    <g>
      {knobbly && <circle cx={x} cy={y} r={r} fill="none" stroke="#16171a" strokeWidth="5" strokeDasharray="7 4" />}
      <circle cx={x} cy={y} r={r} fill="#1b1c20" /><circle cx={x} cy={y} r={r * 0.88} fill="none" stroke="#33353b" strokeWidth="2" />
      <g className="spin" style={{ "--turns": 440 / (2 * Math.PI * r) } as CSSProperties}>
        <circle cx={x} cy={y} r={rim} fill="#3a3d45" /><circle cx={x} cy={y} r={rim} fill="none" stroke="#868b95" strokeWidth="2.5" />
        {Array.from({ length: spokes }, (_, i) => <path key={i} d={`M${x} ${y - r * 0.12} V${y - rim}`} stroke="#a5aab4" strokeWidth={r * 0.13} transform={`rotate(${(360 / spokes) * i + 12} ${x} ${y})`} />)}
      </g>
      <circle cx={x} cy={y} r={r * 0.3} fill="none" stroke="#c9ccd3" strokeWidth="2" /><circle cx={x} cy={y} r={r * 0.16} fill="#1b1c20" />
    </g>
  );
}

/** The two mirrors that every drawing has. */
const Mirrors = ({ x, y }: { x: number; y: number }) => (
  <g stroke="#1b1c20" strokeWidth="4" fill="#1b1c20">
    <path d={`M${x} ${y} L${x - 12} ${y - 34}`} fill="none" /><ellipse cx={x - 18} cy={y - 41} rx="14" ry="9" transform={`rotate(-18 ${x - 18} ${y - 41})`} />
    <path d={`M${x + 26} ${y - 2} L${x + 44} ${y - 28}`} fill="none" /><ellipse cx={x + 52} cy={y - 34} rx="13" ry="8" transform={`rotate(12 ${x + 52} ${y - 34})`} />
  </g>
);

/** Paint, light from above, and the dark lower edge. Each body panel is drawn with all three. */
function Panel({ d, colour, shade }: { d: string; colour: string; shade: string }) {
  return <><path d={d} fill={colour} /><path d={d} fill={`url(#${shade})`} /></>;
}

type Shape = (props: { colour: string; shade: string }) => ReactNode;

/** Draws the calmer scooter. */
const CityScooter: Shape = ({ colour, shade }) => <>
  <path d="M112 262 L148 128" stroke="#4d515a" strokeWidth="10" />
  <Wheel x={112} y={264} r={36} /><Wheel x={362} y={264} r={36} />
  <path d="M300 246 L362 264" stroke="#2a2c32" strokeWidth="16" />
  <Panel d="M66 246 Q74 212 112 212 Q144 214 156 244 L142 246 Q132 230 112 230 Q88 230 80 250 Z" colour={colour} shade={shade} />
  <path d="M176 240 H276 V258 H182 Z" fill="#2a2c32" />
  <Mirrors x={156} y={92} />
  <Panel d="M136 104 Q152 96 172 106 Q180 176 206 232 Q212 246 226 250 H290 V274 H196 Q168 272 154 244 Q130 184 136 104 Z" colour={colour} shade={shade} />
  <path d="M168 122 Q176 184 200 236 L186 238 Q160 184 156 122 Z" fill="#17181c" opacity=".55" />
  <Panel d="M122 98 Q126 72 158 70 Q186 70 188 92 Q186 112 158 116 Q130 116 122 98 Z" colour={colour} shade={shade} />
  <path d="M176 82 L206 74" stroke="#1b1c20" strokeWidth="11" /><path d="M124 96 Q128 80 142 80 Q148 90 142 104 Q130 106 124 96 Z" fill="#fff7dd" stroke="#1b1c20" strokeWidth="2.5" />
  <Panel d="M258 256 Q250 190 282 170 L398 154 Q428 158 422 184 Q414 216 384 224 Q336 228 318 274 H276 Q262 272 258 256 Z" colour={colour} shade={shade} />
  <path d="M290 200 Q346 194 404 176" stroke="#fff" strokeOpacity=".45" strokeWidth="3" fill="none" />
  <path d="M258 172 Q258 148 292 148 Q330 146 352 138 Q392 130 412 140 Q418 152 404 158 L282 176 Q262 180 258 172 Z" fill="#1f2025" /><path d="M276 154 Q330 154 398 142" stroke="#4a4d55" strokeWidth="2.5" fill="none" />
  <path d="M388 148 Q428 146 436 128" stroke="#2a2c32" strokeWidth="7" fill="none" /><path d="M414 164 L424 168 L418 186 L410 184 Z" fill="#e2352c" />
  <path d="M394 222 L418 246" stroke="#2a2c32" strokeWidth="7" />
</>;

/** Draws the quicker scooter. */
const SportScooter: Shape = ({ colour, shade }) => <>
  <path d="M108 262 L146 130" stroke="#4d515a" strokeWidth="11" />
  <Wheel x={108} y={262} r={39} spokes={6} /><Wheel x={366} y={262} r={39} spokes={6} />
  <path d="M296 242 L366 262" stroke="#2a2c32" strokeWidth="17" />
  <path d="M62 236 Q76 206 110 206 L152 226 L146 238 L110 222 Q84 222 74 244 Z" fill="#2a2c32" />
  <path d="M182 236 H280 V256 H190 Z" fill="#2a2c32" />
  <Mirrors x={154} y={90} />
  <Panel d="M118 122 L150 96 L176 110 L190 180 L216 236 L294 244 V272 L200 274 L164 246 L140 196 Z" colour={colour} shade={shade} />
  <path d="M136 134 L160 114 L174 186 L160 208 Z" fill="#17181c" opacity=".6" />
  <Panel d="M108 104 L142 70 L186 74 L192 94 L162 116 L124 120 Z" colour={colour} shade={shade} />
  <path d="M180 82 L210 76" stroke="#1b1c20" strokeWidth="11" /><path d="M112 104 L136 84 L142 94 L122 110 Z" fill="#dff1ff" stroke="#1b1c20" strokeWidth="2.5" />
  <Panel d="M262 250 L272 188 L306 166 L436 132 L424 170 L384 206 L342 216 L314 272 H276 Z" colour={colour} shade={shade} />
  <path d="M282 204 L352 184 L396 166 L360 206 L322 212 L300 252 Z" fill="#17181c" opacity=".55" />
  <path d="M264 180 L276 150 L330 152 L366 126 L432 116 L440 130 L306 170 Z" fill="#1f2025" /><path d="M282 156 L332 158 L370 132 L426 124" stroke="#4a4d55" strokeWidth="2.5" fill="none" />
  <path d="M424 138 L438 134 L430 156 L420 160 Z" fill="#ff3b30" /><path d="M392 206 L424 240" stroke="#2a2c32" strokeWidth="7" />
</>;

/** Draws the calmer bike. */
const StreetBike: Shape = ({ colour, shade }) => <>
  <Wheel x={106} y={250} r={50} spokes={6} /><Wheel x={376} y={250} r={50} spokes={6} />
  <path d="M106 250 L154 112" stroke="#8b909a" strokeWidth="11" /><path d="M118 216 L154 112" stroke="#2a2c32" strokeWidth="14" />
  <path d="M60 214 Q80 190 114 194 Q134 198 144 212 L130 214 Q100 202 70 224 Z" fill="#2a2c32" />
  <path d="M270 226 L376 250" stroke="#4d515a" strokeWidth="15" />
  <Mirrors x={160} y={92} />
  <path d="M180 142 L286 144 L306 206 L262 248 L210 238 L182 190 Z" fill="#25272c" />
  <path d="M190 154 L276 156 L286 196 L214 214 Z" fill="#3c3f47" /><path d="M204 222 L262 236 L296 204" stroke="#6b707b" strokeWidth="4" fill="none" />
  <Panel d="M206 236 L268 244 L318 214 L306 244 L262 262 L216 258 Z" colour={colour} shade={shade} />
  <path d="M322 158 L346 226" stroke="#d13a34" strokeWidth="13" strokeDasharray="5 4" strokeLinecap="butt" /><path d="M322 154 L348 232" stroke="#2a2c32" strokeWidth="4" />
  <Panel d="M164 118 Q214 84 268 108 L298 140 L288 156 L186 152 Z" colour={colour} shade={shade} />
  <path d="M214 112 L262 120 L278 142 L222 140 Z" fill="#17181c" opacity=".55" />
  <Panel d="M288 150 L360 144 L432 110 L424 134 L350 172 L296 168 Z" colour={colour} shade={shade} />
  <path d="M264 116 Q296 138 346 126 L426 98 Q440 104 430 114 L360 148 L292 148 Z" fill="#1f2025" />
  <path d="M424 112 L436 110 L430 126 L420 128 Z" fill="#ff3b30" /><path d="M412 134 L446 190" stroke="#2a2c32" strokeWidth="6" />
  <path d="M160 100 L200 88" stroke="#1b1c20" strokeWidth="11" /><path d="M150 102 L176 94" stroke="#4d515a" strokeWidth="7" />
  <path d="M118 118 Q124 98 148 100 L160 116 L150 138 L128 138 Z" fill="#2a2c32" /><path d="M120 120 Q124 106 138 106 Q144 120 138 134 L128 134 Z" fill="#fff7dd" />
</>;

/** Draws the quicker bike. */
const TrailBike: Shape = ({ colour, shade }) => <>
  <Wheel x={102} y={246} r={52} spokes={8} knobbly /><Wheel x={380} y={246} r={52} spokes={8} knobbly />
  <path d="M102 246 L156 96" stroke="#c8a34a" strokeWidth="12" /><path d="M126 180 L156 96" stroke="#2a2c32" strokeWidth="15" />
  <path d="M272 216 L380 246" stroke="#4d515a" strokeWidth="15" />
  <Mirrors x={162} y={76} />
  <path d="M184 134 L288 138 L308 198 L264 238 L212 230 L186 184 Z" fill="#25272c" />
  <path d="M194 148 L278 150 L288 188 L216 206 Z" fill="#3c3f47" /><path d="M200 232 L268 240 L286 224" stroke="#8b909a" strokeWidth="7" fill="none" />
  <path d="M324 146 L350 218" stroke="#e8b52c" strokeWidth="13" strokeDasharray="5 4" strokeLinecap="butt" /><path d="M324 142 L352 224" stroke="#2a2c32" strokeWidth="4" />
  <Panel d="M58 146 L128 116 L164 122 L150 142 Z" colour={colour} shade={shade} />
  <Panel d="M152 108 L206 74 L262 92 L300 126 L284 146 L226 178 L196 170 Z" colour={colour} shade={shade} />
  <path d="M196 116 L244 112 L268 134 L224 162 Z" fill="#17181c" opacity=".55" />
  <Panel d="M290 138 L362 126 L440 88 L430 114 L356 156 L300 158 Z" colour={colour} shade={shade} />
  <path d="M262 100 Q294 122 344 108 L430 76 Q444 82 434 94 L362 132 L294 138 Z" fill="#1f2025" />
  <path d="M430 90 L442 88 L436 104 L426 106 Z" fill="#ff3b30" /><path d="M408 118 L450 168" stroke="#2a2c32" strokeWidth="6" />
  <path d="M130 100 L150 48 L170 58 L166 100 Z" fill="#a9c4d8" opacity=".6" />
  <path d="M162 86 L206 70" stroke="#1b1c20" strokeWidth="11" /><path d="M118 108 L140 88 L160 98 L152 122 L128 124 Z" fill="#2a2c32" /><path d="M122 108 L138 94 L144 116 L130 120 Z" fill="#fff7dd" />
</>;

const SHAPES: Record<Vehicle["category"], { calm: Shape; quick: Shape; from: number }> = {
  SCOOTER: { calm: CityScooter, quick: SportScooter, from: 80 },
  MOTORCYCLE: { calm: StreetBike, quick: TrailBike, from: 100 },
};

/** The vehicle alone, with nothing behind it. Shown until there is a photo. */
export function Drawing({ vehicle: v }: { vehicle: Vehicle }) {
  const shade = useId();
  const { calm, quick, from } = SHAPES[v.category];
  const Body = (v.topSpeed ?? 0) >= from ? quick : calm;
  return (
    <svg className="drawing" viewBox="30 20 440 290" role="img" aria-label={`Drawing of a ${CATEGORIES[v.category].toLowerCase()}. No photo yet.`} fill="none" strokeLinecap="round" strokeLinejoin="round">
      <defs>
        <linearGradient id={shade} x1="0" y1="0" x2="0" y2="1">
          <stop offset="0" stopColor="#fff" stopOpacity=".42" /><stop offset=".38" stopColor="#fff" stopOpacity="0" />
          <stop offset=".6" stopColor="#000" stopOpacity=".04" /><stop offset="1" stopColor="#000" stopOpacity=".34" />
        </linearGradient>
      </defs>
      <ellipse cx="240" cy="300" rx="196" ry="7" fill="#000" opacity=".28" />
      <Body colour={paint(v.colour)} shade={shade} />
    </svg>
  );
}
