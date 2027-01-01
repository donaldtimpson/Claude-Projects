/**
 * Concept-thumbnail diagrams. Ported from the prototype (.parity/yt-thumbs2),
 * with the same rule: every picture is computed, never drawn by eye, so the
 * numbers on it are the numbers in the maths.
 *
 * Each diagram is one self-contained function `(w, h, params) => svg` and is
 * registered in DIAGRAMS below. Task 5 adds a type by adding one entry.
 *
 * Colours: the root <svg> defines --dg-* variables from params (`ink`, `accent`,
 * `accent2`, `bg`). Defaults suit the parchment concept layout; `accent` falls
 * back to the page's --subject-ink so a diagram picks up the subject colour.
 * Labels are KaTeX in <foreignObject>, so the page must load katex.min.css.
 */
import katex from "katex";

export type DiagramParams = Record<string, unknown>;
type DiagramFn = (w: number, h: number, p: DiagramParams) => string;

/** Default drawing box: matches the concept layout's hero area. */
const W = 880;
const H = 316;

// ------------------------------------------------------------------ helpers
const esc = (s: string) => s.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");
const num = (p: DiagramParams, k: string, d: number) => (typeof p[k] === "number" ? (p[k] as number) : d);
const str = (p: DiagramParams, k: string, d: string) => (typeof p[k] === "string" ? (p[k] as string) : d);
const pair = (p: DiagramParams, k: string, d: [number, number]): [number, number] => {
  const v = p[k];
  return Array.isArray(v) && v.length === 2 && v.every((x) => typeof x === "number") ? [v[0], v[1]] : d;
};
const f1 = (n: number) => Math.round(n * 10) / 10;

function tex(src: string, display = false): string {
  return katex.renderToString(src, { displayMode: display, throwOnError: true, strict: false });
}

interface Style {
  stroke?: string;
  sw?: number;
  fill?: string;
  dash?: string;
  op?: number;
  rx?: number;
  head?: number;
  headw?: number;
}
function sty(o: Style): string {
  const parts: string[] = [];
  if (o.stroke) parts.push(`stroke:${o.stroke}`);
  if (o.sw) parts.push(`stroke-width:${o.sw}`);
  parts.push(`fill:${o.fill ?? "none"}`);
  if (o.dash) parts.push(`stroke-dasharray:${o.dash}`);
  if (o.op != null) parts.push(`opacity:${o.op}`);
  parts.push("stroke-linecap:round;stroke-linejoin:round");
  return parts.join(";");
}

const INK = "var(--dg-ink)";
const S = {
  line: (x1: number, y1: number, x2: number, y2: number, st: Style = {}) =>
    `<line x1="${f1(x1)}" y1="${f1(y1)}" x2="${f1(x2)}" y2="${f1(y2)}" style="${sty({ stroke: INK, sw: 4, ...st })}"/>`,
  path: (d: string, st: Style = {}) => `<path d="${d}" style="${sty({ stroke: INK, sw: 4, ...st })}"/>`,
  circle: (cx: number, cy: number, r: number, st: Style = {}) =>
    `<circle cx="${f1(cx)}" cy="${f1(cy)}" r="${r}" style="${sty({ stroke: "none", fill: INK, ...st })}"/>`,
  rect: (x: number, y: number, w: number, h: number, st: Style = {}) =>
    `<rect x="${f1(x)}" y="${f1(y)}" width="${f1(w)}" height="${f1(h)}" rx="${st.rx ?? 0}" style="${sty({ stroke: "none", fill: INK, ...st })}"/>`,
  poly: (pts: [number, number][], st: Style = {}) =>
    `<polygon points="${pts.map((q) => `${f1(q[0])},${f1(q[1])}`).join(" ")}" style="${sty({ stroke: "none", fill: "var(--dg-fill)", ...st })}"/>`,
  /** Line from (x1,y1) to (x2,y2) with a filled head at the end. */
  arrow(x1: number, y1: number, x2: number, y2: number, st: Style = {}): string {
    const sw = st.sw ?? 5;
    const color = st.stroke ?? INK;
    const hl = st.head ?? sw * 3.6;
    const hw = st.headw ?? sw * 2.2;
    const dx = x2 - x1, dy = y2 - y1, L = Math.hypot(dx, dy), ux = dx / L, uy = dy / L;
    const bx = x2 - ux * hl, by = y2 - uy * hl;
    const p1 = [bx - uy * hw, by + ux * hw], p2 = [bx + uy * hw, by - ux * hw];
    return (
      `<line x1="${f1(x1)}" y1="${f1(y1)}" x2="${f1(bx + ux * 2)}" y2="${f1(by + uy * 2)}" style="${sty({ stroke: color, sw, dash: st.dash })}"/>` +
      `<polygon points="${f1(x2)},${f1(y2)} ${f1(p1[0])},${f1(p1[1])} ${f1(p2[0])},${f1(p2[1])}" style="fill:${color}"/>`
    );
  },
};

function plot(f: (x: number) => number, x0: number, x1: number, X: (x: number) => number, Y: (y: number) => number, n = 200): string {
  let d = "";
  for (let i = 0; i <= n; i++) {
    const x = x0 + ((x1 - x0) * i) / n;
    d += (i ? "L" : "M") + X(x).toFixed(1) + "," + Y(f(x)).toFixed(1);
  }
  return d;
}

interface LabOpts {
  size?: number;
  color?: string;
  ax?: 0 | 0.5 | 1;
  ay?: 0 | 0.5 | 1;
  /** `html` = already-markup; `text` = plain text in the heading font; default = TeX */
  html?: boolean;
  text?: boolean;
  style?: string;
}
const BOX_W = 900;
const BOX_H = 220;
/** A label anchored at (x,y): ax/ay say which point of the label sits there (0 start, .5 centre, 1 end). */
function lab(x: number, y: number, content: string, o: LabOpts = {}): string {
  const ax = o.ax ?? 0.5, ay = o.ay ?? 0.5;
  const inner = o.html ? content : o.text ? `<span style="font-family:'Archivo Black',sans-serif">${esc(content)}</span>` : tex(content);
  const jc = ax === 0 ? "flex-start" : ax === 1 ? "flex-end" : "center";
  const ai = ay === 0 ? "flex-start" : ay === 1 ? "flex-end" : "center";
  return (
    `<foreignObject x="${f1(x - ax * BOX_W)}" y="${f1(y - ay * BOX_H)}" width="${BOX_W}" height="${BOX_H}" style="overflow:visible">` +
    `<div xmlns="http://www.w3.org/1999/xhtml" style="width:${BOX_W}px;height:${BOX_H}px;display:flex;justify-content:${jc};align-items:${ai};` +
    `font-size:${o.size ?? 36}px;line-height:1;white-space:nowrap;color:${o.color ?? INK};-webkit-text-stroke:.02em currentColor;${o.style ?? ""}">${inner}</div></foreignObject>`
  );
}

function svgBox(w: number, h: number, p: DiagramParams, body: string): string {
  const ink = str(p, "ink", "#1a0909");
  const accent = str(p, "accent", "var(--subject-ink, #4a1a1a)");
  const accent2 = str(p, "accent2", "#8f5f06");
  const bg = str(p, "bg", "#f5ecd8");
  const vars =
    `--dg-ink:${ink};--dg-accent:${accent};--dg-accent2:${accent2};--dg-bg:${bg};` +
    `--dg-muted:color-mix(in srgb,${ink} 32%,transparent);--dg-muted2:color-mix(in srgb,${ink} 68%,transparent);` +
    `--dg-fill:color-mix(in srgb,${accent} 18%,transparent);--dg-fill2:color-mix(in srgb,${accent2} 28%,transparent)`;
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${w} ${h}" width="${w}" height="${h}" style="${vars};display:block;width:100%;height:100%;overflow:visible">${body}</svg>`;
}

const AC = "var(--dg-accent)", AC2 = "var(--dg-accent2)", MUTED = "var(--dg-muted)", MUTED2 = "var(--dg-muted2)", FILL = "var(--dg-fill)", FILL2 = "var(--dg-fill2)", BG = "var(--dg-bg)";
const SERIF = (t: string) => `<span style="font-family:'Source Serif 4',serif;font-weight:700;font-style:italic">${esc(t)}</span>`;

// ------------------------------------------------------------------ diagrams
const DIAGRAMS: Record<string, DiagramFn> = {
  /** Limit point: A = {1/n} accumulates at 0, which is not in A. */
  "limit-points"(w, h, p) {
    const a = -0.18, b = 1.08, pl = 40, pr = 40, ly = h * 0.46;
    const X = (x: number) => pl + ((x - a) / (b - a)) * (w - pl - pr);
    const eps = 0.13;
    let g = "";
    g += S.rect(X(-eps), ly - 70, X(eps) - X(-eps), 140, { fill: FILL, rx: 14 });
    g += S.arrow(X(a), ly, X(b) + 20, ly, { sw: 5, stroke: MUTED2 });
    for (const s of [-1, 1]) {
      const xx = X(s * eps);
      g += S.path(`M${xx - s * 14},${ly - 52} Q${xx + s * 5},${ly} ${xx - s * 14},${ly + 52}`, { sw: 5, stroke: AC });
    }
    for (let n = 1; n <= 400; n++) g += S.circle(X(1 / n), ly, Math.max(4, 17 - 5.5 * Math.log(n)));
    g += `<circle cx="${f1(X(0))}" cy="${f1(ly)}" r="13" style="fill:${BG};stroke:${AC2};stroke-width:5"/>`;
    let labels = "";
    for (const [x, t] of [[1, "1"], [0.5, "\\tfrac12"], [1 / 3, "\\tfrac13"], [0.25, "\\tfrac14"]] as [number, string][])
      labels += lab(X(x), ly + 26, t, { size: 44, ay: 0 });
    labels += lab(X(0), ly + 24, "0", { size: 46, color: AC2, ay: 0 });
    labels += lab(X(eps) + 6, ly - 72, "\\varepsilon", { size: 40, color: AC, ax: 0, ay: 1 });
    labels += lab(X(1), ly - 36, "A=\\{\\tfrac1n\\}", { size: 46, ax: 1, ay: 1 });
    const eq = str(p, "eq", "");
    if (eq) labels += lab(w * 0.5, h - 6, eq, { size: 46, ay: 1 });
    return svgBox(w, h, p, g + labels);
  },

  /** det [[a,b],[c,d]] as the area of the parallelogram spanned by the columns. */
  "determinant-area"(w, h, p) {
    const a = num(p, "a", 3), b = num(p, "b", 1), c = num(p, "c", 1), d = num(p, "d", 2);
    const u: [number, number] = [a, c], v: [number, number] = [b, d];
    const maxX = Math.max(a, b, a + b, 1), maxY = Math.max(c, d, c + d, 1);
    const gx = Math.ceil(maxX), gy = Math.ceil(maxY);
    const s = Math.min((h - 76) / gy, (w * 0.5) / gx);
    const ox = 50, oy = h - 22;
    const P = (x: number, y: number): [number, number] => [ox + x * s, oy - y * s];
    const tip = P(a + b, c + d);
    let g = "";
    for (let i = 0; i <= gx; i++) g += S.line(...P(i, 0), ...P(i, gy), { sw: 2, stroke: MUTED });
    for (let j = 0; j <= gy; j++) g += S.line(...P(0, j), ...P(gx, j), { sw: 2, stroke: MUTED });
    g += S.poly([P(0, 0), P(...u), tip, P(...v)], { fill: FILL, stroke: AC, sw: 4 });
    g += S.arrow(...P(0, 0), ...P(...u), { sw: 7, stroke: INK });
    g += S.arrow(...P(0, 0), ...P(...v), { sw: 7, stroke: AC2 });
    const det = a * d - b * c;
    const cen = P((a + b) / 2, (c + d) / 2);
    let labels = lab(cen[0], cen[1], `${det}`, { size: 78, color: AC });
    const uEnd = P(...u), vEnd = P(...v);
    labels += lab(uEnd[0] + 12, uEnd[1] + 4, `\\begin{bmatrix}${a}\\\\${c}\\end{bmatrix}`, { size: 34, ax: 0, ay: 0.5 });
    labels += lab(vEnd[0] - 12, vEnd[1] - 4, `\\begin{bmatrix}${b}\\\\${d}\\end{bmatrix}`, { size: 34, color: AC2, ax: 1, ay: 1 });
    const eq = str(p, "eq", `\\det\\!\\begin{bmatrix}${a}&${b}\\\\${c}&${d}\\end{bmatrix}\\!=${det}`);
    labels += lab(w - 20, h * 0.46, eq, { size: 60, ax: 1 });
    return svgBox(w, h, p, g + labels);
  },

  /** Potential-energy well with a ball trapped below the barrier (E < U_max). */
  "potential-well"(w, h, p) {
    const c = 2.5;
    const U = (x: number) => { const s = x + 1; return s < 0 ? s * s : s * s * Math.exp(-(s * s) / c); };
    const x0 = -2.25, x1 = 4.4, Umax = c / Math.E;
    const pad = 60;
    const X = (x: number) => pad + ((x - x0) / (x1 - x0)) * (w - pad - 30);
    const Y = (u: number) => h - 44 - (u / 1.6) * (h - 80);
    const E = 0.62 * Umax;
    const xa = -Math.sqrt(E) - 1;
    let lo = 0, hi = Math.sqrt(c);
    for (let i = 0; i < 60; i++) { const m = (lo + hi) / 2; if (m * m * Math.exp(-(m * m) / c) < E) lo = m; else hi = m; }
    const xb = lo - 1;
    const xp = Math.sqrt(c) - 1;
    let g = "";
    g += S.arrow(X(x0) - 10, Y(0), X(x1) + 10, Y(0), { sw: 4, stroke: MUTED2 });
    g += S.arrow(X(x0) - 10, Y(0), X(x0) - 10, 34, { sw: 4, stroke: MUTED2 });
    let well = `M${f1(X(xa))},${f1(Y(E))}`;
    for (let i = 0; i <= 80; i++) { const x = xa + ((xb - xa) * i) / 80; well += `L${f1(X(x))},${f1(Y(U(x)))}`; }
    g += S.path(well + "Z", { stroke: "none", fill: FILL });
    g += S.path(plot(U, x0, x1, X, Y, 300), { sw: 7 });
    g += S.line(X(x0) - 10, Y(E), X(x1), Y(E), { sw: 4, stroke: AC2, dash: "14 10" });
    g += S.line(X(xp), Y(Umax) - 4, X(xp), Y(0), { sw: 3, stroke: MUTED2, dash: "5 8" });
    const r = 22;
    const dxp = X(xa + 1e-3) - X(xa - 1e-3), dyp = Y(U(xa + 1e-3)) - Y(U(xa - 1e-3));
    const L = Math.hypot(dxp, dyp);
    let nx = dyp / L, ny = -dxp / L;
    if (ny > 0) { nx = -nx; ny = -ny; }
    g += S.circle(X(xa) + nx * (r + 3), Y(E) + ny * (r + 3), r, { fill: AC, stroke: INK, sw: 3 });
    let labels = "";
    labels += lab(X(x0) - 22, 44, "U", { size: 40, color: MUTED2, ax: 1 });
    labels += lab(X(x1) + 18, Y(0), "x", { size: 40, color: MUTED2, ax: 0 });
    labels += lab(X(x0) - 20, Y(E), "E", { size: 46, color: AC2, ax: 1 });
    labels += lab(X(xp), Y(Umax) - 12, "U_{\\max}", { size: 38, ay: 1 });
    const eq = str(p, "eq", "");
    if (eq) labels += lab(w - 10, Y(0) - 20, eq, { size: 44, ax: 1, ay: 1 });
    return svgBox(w, h, p, g + labels);
  },

  /** Positive charge circling in a uniform B field into the page: v = +x at the bottom, F = qv x B = +y (up), so counter-clockwise. */
  "charge-in-B"(w, h, p) {
    let g = "";
    const sp = 56;
    const fw = w * 0.62;
    for (let x = sp / 2; x < fw; x += sp) for (let y = sp / 2; y < h; y += sp) {
      const s = 8;
      g += S.line(x - s, y - s, x + s, y + s, { sw: 3, stroke: MUTED }) + S.line(x - s, y + s, x + s, y - s, { sw: 3, stroke: MUTED });
    }
    const cx = w * 0.32, R = Math.min(h * 0.34, 108), cy = h * 0.4;
    g += `<circle cx="${f1(cx)}" cy="${f1(cy)}" r="${R}" style="fill:none;stroke:${AC};stroke-width:6;stroke-dasharray:18 12"/>`;
    for (const t of [0, Math.PI, Math.PI * 1.5]) {
      const px = cx + R * Math.cos(t), py = cy + R * Math.sin(t);
      const tx = Math.sin(t), ty = -Math.cos(t);
      g += S.arrow(px - tx * 14, py - ty * 14, px + tx * 14, py + ty * 14, { sw: 6, stroke: AC, head: 22, headw: 13 });
    }
    const qx = cx, qy = cy + R;
    g += S.arrow(qx + 24, qy, qx + 150, qy, { sw: 8, stroke: INK });
    g += S.arrow(qx, qy - 26, qx, cy + 16, { sw: 8, stroke: AC2 });
    g += S.circle(qx, qy, 22, { fill: AC2, stroke: INK, sw: 4 });
    let labels = lab(qx, qy, "+", { size: 36, color: BG });
    labels += lab(qx + 156, qy + 4, "\\vec v", { size: 48, ax: 0 });
    labels += lab(qx + 16, cy + 44, "\\vec F", { size: 48, color: AC2, ax: 0 });
    labels += lab(fw + 10, 22, "\\vec B\\ \\text{(into page)}", { size: 36, color: MUTED2, ax: 0 });
    labels += lab(w - 10, h * 0.55, str(p, "eq", "\\vec F = q\\,\\vec v\\times\\vec B"), { size: num(p, "eqSize", 54), ax: 1 });
    return svgBox(w, h, p, g + labels);
  },

  /** 1 + 3 + 5 + ... + (2n-1) = n^2 as nested L-shaped gnomons. */
  "odd-squares"(w, h, p) {
    const n = num(p, "n", 5);
    const cell = Math.min((h - 40) / n, 56), gap = 5;
    const ox = 16, oy = 24;
    let g = "";
    for (let i = 0; i < n; i++) for (let j = 0; j < n; j++) {
      const k = Math.max(i, j);
      g += S.rect(ox + i * cell + gap / 2, oy + (n - 1 - j) * cell + gap / 2, cell - gap, cell - gap, { fill: k % 2 === 0 ? AC : AC2, rx: 7 });
    }
    let labels = "";
    for (let k = 0; k < n; k++) labels += lab(ox + k * cell + cell / 2, oy + (n - 1 - k) * cell + cell / 2, String(2 * k + 1), { size: 28, color: BG, text: true });
    const terms = Array.from({ length: n }, (_, k) => 2 * k + 1).join("+");
    const eq = str(p, "eq", `${terms}=${n * n}=${n}^2`);
    labels += lab(ox + n * cell + 36, h * 0.5, eq, { size: num(p, "eqSize", 54), ax: 0 });
    return svgBox(w, h, p, g + labels);
  },

  /** Reed-Kellogg diagram of a subject / linking verb / attribute sentence. `tags` renames the three labels (e.g. Harvey's subject / copula / predicate). */
  "sentence-diagram"(w, h, p) {
    const words = Array.isArray(p.words) && p.words.length === 3 ? (p.words as string[]) : ["Chalk", "is", "white"];
    const [s, v, c] = words;
    const y = h * 0.58, x0 = 20, x1 = w - 20;
    const d1 = x0 + (x1 - x0) * 0.4, d2 = x0 + (x1 - x0) * 0.66;
    let g = "";
    g += S.line(x0, y, x1, y, { sw: 7 });
    g += S.line(d1, y - 96, d1, y + 50, { sw: 7 });
    g += S.line(d2 - 42, y - 100, d2, y, { sw: 7 });
    const word = (x: number, t: string) => lab(x, y - 14, SERIF(t), { size: 84, html: true, ay: 1 });
    let labels = word((x0 + d1) / 2, s) + word((d1 + d2 - 42) / 2, v) + word((d2 + x1) / 2 + 8, c);
    const tag = (x: number, t: string) =>
      lab(x, y + 20, t, { size: 26, color: AC, html: true, ay: 0, style: "font-family:'Inter',sans-serif;font-weight:800;letter-spacing:.14em;text-transform:uppercase" });
    const tags = Array.isArray(p.tags) && p.tags.length === 3 ? (p.tags as string[]) : ["subject", "verb", "attribute"];
    labels += tag((x0 + d1) / 2, tags[0]) + tag((d1 + d2 - 42) / 2, tags[1]) + tag((d2 + x1) / 2 + 8, tags[2]);
    return svgBox(w, h, p, g + labels);
  },

  /** One word, its inflected forms: root on the left, one arrow per form. */
  "word-forms"(w, h, p) {
    const root = str(p, "root", "write");
    const forms: [string, string][] = Array.isArray(p.forms)
      ? (p.forms as [string, string][])
      : [["writes", "present"], ["wrote", "past"], ["written", "participle"]];
    const n = forms.length;
    const rowH = (h - 20) / n;
    const rootX = 20, rootW = 250, rootH = 120, rootY = h / 2 - rootH / 2;
    const fx = 380;
    let g = S.rect(rootX, rootY, rootW, rootH, { fill: FILL, stroke: AC, sw: 5, rx: 18 });
    let labels = lab(rootX + rootW / 2, h / 2, SERIF(root), { size: 76, html: true });
    forms.forEach(([word, tag], i) => {
      const yy = 10 + rowH * (i + 0.5);
      g += S.arrow(rootX + rootW + 10, h / 2 + (yy - h / 2) * 0.35, fx - 18, yy, { sw: 5, stroke: AC2, head: 22, headw: 12 });
      labels += lab(fx, yy, SERIF(word), { size: Math.min(66, rowH * 0.72), html: true, ax: 0 });
      labels += lab(fx + 330, yy, tag, {
        size: 26, color: AC, html: true, ax: 0,
        style: "font-family:'Inter',sans-serif;font-weight:800;letter-spacing:.14em;text-transform:uppercase",
      });
    });
    return svgBox(w, h, p, g + labels);
  },

  /** u + v by the parallelogram rule; the sum is computed from the inputs. */
  "vectors-sum"(w, h, p) {
    const u = pair(p, "u", [3, 1]), v = pair(p, "v", [1, 2]);
    const sum: [number, number] = [u[0] + v[0], u[1] + v[1]];
    const gx = Math.ceil(sum[0]) + 1, gy = Math.ceil(sum[1]) + 1;
    const s = Math.min((h - 40) / gy, (w * 0.5) / gx);
    const ox = 40, oy = h - 18;
    const P = (x: number, y: number): [number, number] => [ox + x * s, oy - y * s];
    let g = "";
    for (let i = 0; i <= gx; i++) g += S.line(...P(i, 0), ...P(i, gy), { sw: 2, stroke: MUTED });
    for (let j = 0; j <= gy; j++) g += S.line(...P(0, j), ...P(gx, j), { sw: 2, stroke: MUTED });
    g += S.poly([P(0, 0), P(...u), P(...sum), P(...v)], { fill: FILL, stroke: "none" });
    g += S.line(...P(...u), ...P(...sum), { sw: 4, stroke: AC2, dash: "10 8" });
    g += S.line(...P(...v), ...P(...sum), { sw: 4, stroke: INK, dash: "10 8" });
    g += S.arrow(...P(0, 0), ...P(...sum), { sw: 8, stroke: AC });
    g += S.arrow(...P(0, 0), ...P(...u), { sw: 7, stroke: INK });
    g += S.arrow(...P(0, 0), ...P(...v), { sw: 7, stroke: AC2 });
    const uE = P(...u), vE = P(...v), sE = P(...sum);
    let labels = lab(uE[0] + 4, uE[1] + 22, "\\mathbf u", { size: 42, ay: 0, ax: 1 });
    labels += lab(vE[0] - 10, vE[1], "\\mathbf v", { size: 42, color: AC2, ax: 1 });
    labels += lab(sE[0] + 12, sE[1] - 4, "\\mathbf u+\\mathbf v", { size: 42, color: AC, ax: 0, ay: 1 });
    const eq = str(p, "eq", `\\begin{bmatrix}${u[0]}\\\\${u[1]}\\end{bmatrix}+\\begin{bmatrix}${v[0]}\\\\${v[1]}\\end{bmatrix}=\\begin{bmatrix}${sum[0]}\\\\${sum[1]}\\end{bmatrix}`);
    labels += lab(w - 10, h * 0.5, eq, { size: 50, ax: 1 });
    return svgBox(w, h, p, `<desc>u+v=(${sum[0]}, ${sum[1]})</desc>` + g + labels);
  },
  // ---------------------------------------------------------------- added for the Lyceum replacement batch

  /** y = a x^2 + c with its tangent at x0; the slope 2 a x0 is computed and shown on a rise/run triangle. */
  "tangent-slope"(w, h, p) {
    const a = num(p, "a", 1), c = num(p, "c", -1), x0 = num(p, "x0", 1);
    const [xa, xb] = pair(p, "xr", [-1.6, 2.4]);
    const f = (x: number) => a * x * x + c;
    const m = 2 * a * x0;
    const tan = (x: number) => f(x0) + m * (x - x0);
    const ys = [0, f(xa), f(xb), f(0)];
    const ya = Math.min(...ys) - 0.3, yb = Math.max(...ys) + 0.2;
    const pw = w * 0.56, top = 18, bot = h - 26, left = 46;
    const X = (x: number) => left + ((x - xa) / (xb - xa)) * (pw - left);
    const Y = (y: number) => bot - ((y - ya) / (yb - ya)) * (bot - top);
    let g = "";
    g += S.arrow(X(xa), Y(0), X(xb) + 16, Y(0), { sw: 4, stroke: MUTED2 });
    g += S.arrow(X(Math.max(xa, 0)), bot + 8, X(Math.max(xa, 0)), top - 6, { sw: 4, stroke: MUTED2 });
    g += S.path(plot(f, xa, xb, X, Y), { sw: 7 });
    // tangent, clipped to the plot's y range
    let tx0 = Math.max(xa, x0 - 1.3), tx1 = Math.min(xb, x0 + 1.15);
    if (m !== 0) {
      const xAt = (y: number) => x0 + (y - f(x0)) / m;
      const [lo, hi] = [xAt(ya + 0.05), xAt(yb)].sort((u, v) => u - v);
      tx0 = Math.max(tx0, lo); tx1 = Math.min(tx1, hi);
    }
    g += S.line(X(tx0), Y(tan(tx0)), X(tx1), Y(tan(tx1)), { sw: 6, stroke: AC });
    // slope triangle: run 1 (or 0.5 when steep), rise m * run
    const run = Math.abs(m) > 2.5 ? 0.5 : 1;
    const xr = x0 + run;
    g += S.path(`M${f1(X(x0))},${f1(Y(f(x0)))} L${f1(X(xr))},${f1(Y(f(x0)))} L${f1(X(xr))},${f1(Y(tan(xr)))}`, { sw: 4, stroke: AC2, dash: "10 7" });
    g += S.circle(X(x0), Y(f(x0)), 12, { fill: AC, stroke: INK, sw: 3 });
    let labels = lab((X(x0) + X(xr)) / 2, Y(f(x0)) + 8, str(p, "runLabel", run === 1 ? "1" : "\\tfrac12"), { size: 34, color: AC2, ay: 0 });
    labels += lab(X(xr) + 10, (Y(f(x0)) + Y(tan(xr))) / 2, String(m * run), { size: 40, color: AC2, ax: 0 });
    labels += lab(X(xb) + 22, Y(0), str(p, "xLabel", "x"), { size: 38, color: MUTED2, ax: 0 });
    labels += lab(X(Math.max(xa, 0)) + 14, top - 4, str(p, "yLabel", "y"), { size: 38, color: MUTED2, ax: 0, ay: 0 });
    const eq = str(p, "eq", `f'(${x0}) = ${m}`);
    labels += lab(w - 10, h * 0.42, eq, { size: num(p, "eqSize", 58), ax: 1 });
    const eq2 = str(p, "eq2", "");
    if (eq2) labels += lab(w - 10, h * 0.42 + 84, eq2, { size: num(p, "eqSize", 58) * 0.8, ax: 1, color: MUTED2 });
    return svgBox(w, h, p, `<desc>slope=${m}</desc>` + g + labels);
  },

  /** Parallel-plate capacitor: +Q and -Q plates, uniform field from + to - between them. */
  "capacitor"(w, h, p) {
    const px1 = 120, px2 = 400, py0 = 14, py1 = h - 44;
    let g = "";
    g += S.rect(px1 - 14, py0, 14, py1 - py0, { fill: AC2, rx: 4 });
    g += S.rect(px2, py0, 14, py1 - py0, { fill: INK, rx: 4 });
    const n = 5;
    for (let i = 0; i < n; i++) {
      const y = py0 + ((i + 0.5) * (py1 - py0)) / n;
      g += S.arrow(px1 + 14, y, px2 - 14, y, { sw: 5, stroke: AC, head: 20, headw: 11 });
    }
    let labels = "";
    for (let i = 0; i < n; i++) {
      const y = py0 + ((i + 0.5) * (py1 - py0)) / n;
      labels += lab(px1 - 36, y, "+", { size: 46, color: AC2, text: true });
      labels += lab(px2 + 40, y, "−", { size: 46, text: true });
    }
    labels += lab((px1 + px2) / 2, py1 + 2, "\\vec E", { size: 34, color: AC, ay: 0 });
    const eq = str(p, "eq", "C = \\dfrac{\\varepsilon_0 A}{d}");
    labels += lab(w - 10, h * 0.3, eq, { size: num(p, "eqSize", 56), ax: 1 });
    const eq2 = str(p, "eq2", "u = \\tfrac12\\varepsilon_0 E^2");
    if (eq2) labels += lab(w - 10, h * 0.76, eq2, { size: num(p, "eqSize", 56) * 0.9, ax: 1 });
    return svgBox(w, h, p, g + labels);
  },

  /** Charging capacitor q/Q = 1 - e^{-t/RC}; marks t = RC, where it reaches 1 - 1/e = 63%. */
  "rc-charge"(w, h, p) {
    const T = 5;
    const pw = w * 0.6, left = 60, top = 30, bot = h - 40;
    const X = (t: number) => left + (t / T) * (pw - left);
    const Y = (q: number) => bot - q * (bot - top) * 0.8;
    const q = (t: number) => 1 - Math.exp(-t);
    const pct = Math.round(q(1) * 100);
    let g = "";
    g += S.arrow(X(0), bot, X(T) + 20, bot, { sw: 4, stroke: MUTED2 });
    g += S.arrow(X(0), bot, X(0), top - 18, { sw: 4, stroke: MUTED2 });
    g += S.line(X(0), Y(1), X(T), Y(1), { sw: 4, stroke: AC2, dash: "14 10" });
    g += S.line(X(1), bot, X(1), Y(q(1)), { sw: 3, stroke: MUTED2, dash: "6 8" });
    g += S.line(X(0), Y(q(1)), X(1), Y(q(1)), { sw: 3, stroke: MUTED2, dash: "6 8" });
    g += S.path(plot(q, 0, T, X, Y), { sw: 7, stroke: AC });
    g += S.circle(X(1), Y(q(1)), 11, { fill: AC, stroke: INK, sw: 3 });
    let labels = lab(X(1), bot + 6, "RC", { size: 36, ay: 0 });
    labels += lab(X(1) + 16, Y(q(1)) + 8, `${pct}\\%`, { size: 44, ax: 0, ay: 0 });
    labels += lab(X(0) - 12, Y(1), "Q", { size: 40, color: AC2, ax: 1 });
    labels += lab(X(T) + 26, bot, "t", { size: 38, color: MUTED2, ax: 0 });
    labels += lab(X(0) + 14, top - 24, "q", { size: 34, color: MUTED2, ax: 0, ay: 0 });
    const eq = str(p, "eq", "q = Q\\left(1 - e^{-t/RC}\\right)");
    labels += lab(w - 10, h * 0.5, eq, { size: num(p, "eqSize", 50), ax: 1 });
    return svgBox(w, h, p, `<desc>q(RC)/Q=${pct}%</desc>` + g + labels);
  },

  /** Two parallel wires, currents out of the page: B circles counter-clockwise round each, and the wires attract. */
  "parallel-wires"(w, h, p) {
    const cy = h * 0.5, xA = 120, xB = 400;
    let g = "";
    for (const cx of [xA, xB]) {
      for (const r of [50, 88]) {
        g += `<circle cx="${cx}" cy="${f1(cy)}" r="${r}" style="fill:none;stroke:${MUTED2};stroke-width:3"/>`;
        // counter-clockwise as seen (out-of-page current): at angle t, svg tangent is (-sin t, -cos t)
        for (const t of [Math.PI / 2, (3 * Math.PI) / 2]) {
          const x = cx + r * Math.cos(t), y = cy - r * Math.sin(t);
          const tx = -Math.sin(t), ty = -Math.cos(t);
          g += S.arrow(x - tx * 10, y - ty * 10, x + tx * 12, y + ty * 12, { sw: 3, stroke: MUTED2, head: 16, headw: 9 });
        }
      }
      g += S.circle(cx, cy, 26, { fill: BG, stroke: INK, sw: 5 });
      g += S.circle(cx, cy, 7, { fill: INK });
    }
    g += S.arrow(xA + 32, cy, xA + 112, cy, { sw: 8, stroke: AC });
    g += S.arrow(xB - 32, cy, xB - 112, cy, { sw: 8, stroke: AC });
    let labels = lab(xA, cy - 96, "I_1", { size: 40, ay: 1 });
    labels += lab(xB, cy - 96, "I_2", { size: 40, ay: 1 });
    labels += lab(xA + 76, cy + 14, "\\vec F", { size: 38, color: AC, ay: 0 });
    labels += lab(xB - 76, cy + 14, "\\vec F", { size: 38, color: AC, ay: 0 });
    labels += lab(xA - 96, cy + 70, "\\vec B", { size: 34, color: MUTED2, ax: 1 });
    const eq = str(p, "eq", "\\dfrac{F}{L} = \\dfrac{\\mu_0 I_1 I_2}{2\\pi d}");
    labels += lab(w - 10, h * 0.5, eq, { size: num(p, "eqSize", 54), ax: 1 });
    return svgBox(w, h, p, g + labels);
  },

  /** Two lines a1 x + b1 y = c1, a2 x + b2 y = c2 and their intersection, solved by Cramer's rule. */
  "two-lines"(w, h, p) {
    const l1 = (Array.isArray(p.l1) ? p.l1 : [1, 1, 3]) as [number, number, number];
    const l2 = (Array.isArray(p.l2) ? p.l2 : [1, -1, 1]) as [number, number, number];
    const det = l1[0] * l2[1] - l2[0] * l1[1];
    if (det === 0) throw new Error("two-lines: parallel lines");
    const ix = (l1[2] * l2[1] - l2[2] * l1[1]) / det, iy = (l1[0] * l2[2] - l2[0] * l1[2]) / det;
    const [xa, xb] = [Math.floor(ix) - 2, Math.ceil(ix) + 2];
    const [ya, yb] = [Math.floor(iy) - 2, Math.ceil(iy) + 2];
    const pw = w * 0.52;
    const s = Math.min((pw - 30) / (xb - xa), (h - 20) / (yb - ya));
    const ox = 20, oy = h - 10;
    const P = (x: number, y: number): [number, number] => [ox + (x - xa) * s, oy - (y - ya) * s];
    let g = "";
    for (let i = xa; i <= xb; i++) g += S.line(...P(i, ya), ...P(i, yb), { sw: 2, stroke: MUTED });
    for (let j = ya; j <= yb; j++) g += S.line(...P(xa, j), ...P(xb, j), { sw: 2, stroke: MUTED });
    g += S.line(...P(xa, 0), ...P(xb, 0), { sw: 3, stroke: MUTED2 });
    g += S.line(...P(0, ya), ...P(0, yb), { sw: 3, stroke: MUTED2 });
    // each line clipped to the grid box
    const seg = ([a, b, c]: [number, number, number]): [number, number, number, number] => {
      const pts: [number, number][] = [];
      if (b !== 0) for (const x of [xa, xb]) { const y = (c - a * x) / b; if (y >= ya - 1e-9 && y <= yb + 1e-9) pts.push([x, y]); }
      if (a !== 0) for (const y of [ya, yb]) { const x = (c - b * y) / a; if (x >= xa - 1e-9 && x <= xb + 1e-9) pts.push([x, y]); }
      let best: [[number, number], [number, number]] = [pts[0], pts[0]], d = -1;
      for (const u of pts) for (const v of pts) { const dd = Math.hypot(u[0] - v[0], u[1] - v[1]); if (dd > d) { d = dd; best = [u, v]; } }
      return [...P(...best[0]), ...P(...best[1])];
    };
    g += S.line(...seg(l1), { sw: 7, stroke: INK });
    g += S.line(...seg(l2), { sw: 7, stroke: AC2 });
    g += S.circle(...P(ix, iy), 14, { fill: AC, stroke: INK, sw: 3 });
    const fmt = (n: number) => String(Math.round(n * 100) / 100);
    const eqn = ([a, b, c]: [number, number, number]) => {
      const t = (k: number, v: string, first: boolean) => k === 0 ? "" : `${k < 0 ? "-" : first ? "" : "+"}${Math.abs(k) === 1 ? "" : Math.abs(k)}${v}`;
      return `${t(a, "x", true)}${t(b, "y", a === 0)}=${c}`;
    };
    const [px, py] = P(ix, iy);
    let labels = lab(px + 26, py, `(${fmt(ix)},\\ ${fmt(iy)})`, { size: 38, color: AC, ax: 0 });
    labels += lab(w - 10, h * 0.3, eqn(l1), { size: 56, ax: 1 });
    labels += lab(w - 10, h * 0.66, eqn(l2), { size: 56, color: AC2, ax: 1 });
    return svgBox(w, h, p, `<desc>intersection=(${fmt(ix)}, ${fmt(iy)})</desc>` + g + labels);
  },

  /** The unit square and its image under rotation by theta (degrees): e1 -> (cos, sin), e2 -> (-sin, cos). */
  "rotate-square"(w, h, p) {
    const th = (num(p, "deg", 30) * Math.PI) / 180;
    const c = Math.cos(th), s = Math.sin(th);
    const e1: [number, number] = [c, s], e2: [number, number] = [-s, c];
    const xa = -0.8, ya = -0.15, yb = 1.45;
    const sc = (h - 24) / (yb - ya);
    const ox = 90 - xa * sc, oy = h - 12 + ya * sc;
    const P = (x: number, y: number): [number, number] => [ox + x * sc, oy - y * sc];
    let g = "";
    g += S.arrow(...P(xa, 0), ...P(1.5, 0), { sw: 3, stroke: MUTED2, head: 14, headw: 8 });
    g += S.arrow(...P(0, ya), ...P(0, yb), { sw: 3, stroke: MUTED2, head: 14, headw: 8 });
    g += S.poly([P(0, 0), P(1, 0), P(1, 1), P(0, 1)], { fill: "none", stroke: MUTED2, sw: 3, dash: "9 7" });
    g += S.poly([P(0, 0), P(...e1), P(e1[0] + e2[0], e1[1] + e2[1]), P(...e2)], { fill: FILL, stroke: AC, sw: 4 });
    g += S.arrow(...P(0, 0), ...P(...e1), { sw: 7, stroke: INK });
    g += S.arrow(...P(0, 0), ...P(...e2), { sw: 7, stroke: AC2 });
    const r = 0.42 * sc;
    const [ax0, ay0] = P(0.42, 0), [ax1, ay1] = [ox + r * c, oy - r * s];
    g += `<path d="M${f1(ax0)},${f1(ay0)} A${f1(r)},${f1(r)} 0 0 0 ${f1(ax1)},${f1(ay1)}" style="${sty({ stroke: AC, sw: 4 })}"/>`;
    const [m0, m1] = [ox + (r + 26) * Math.cos(th / 2), oy - (r + 26) * Math.sin(th / 2)];
    let labels = lab(m0, m1, "\\theta", { size: 38, color: AC });
    const E1 = P(...e1), E2 = P(...e2);
    labels += lab(E1[0] + 6, E1[1] + 14, "T(\\mathbf e_1)", { size: 36, ax: 0.5, ay: 0 });
    labels += lab(E2[0] - 10, E2[1] - 6, "T(\\mathbf e_2)", { size: 36, color: AC2, ax: 1, ay: 1 });
    const eq = str(p, "eq", "\\begin{bmatrix}\\cos\\theta & -\\sin\\theta\\\\ \\sin\\theta & \\cos\\theta\\end{bmatrix}");
    labels += lab(w - 10, h * 0.5, eq, { size: num(p, "eqSize", 46), ax: 1 });
    const r3 = (n: number) => Math.round(n * 1000) / 1000;
    return svgBox(w, h, p, `<desc>T(e1)=(${r3(e1[0])}, ${r3(e1[1])}) T(e2)=(${r3(e2[0])}, ${r3(e2[1])})</desc>` + g + labels);
  },

  /** Rows of words, each word over a small tag; `hi` lists word indexes to set in the accent colour. */
  "tagged-phrase"(w, h, p) {
    type Row = { words: string[]; tags?: string[]; hi?: number[] };
    const rows: Row[] = Array.isArray(p.rows)
      ? (p.rows as Row[])
      : [{ words: ["lovely", "little", "old", "red", "wooden", "desk"], tags: ["opinion", "size", "age", "colour", "material", "noun"] }];
    const chars = Math.max(...rows.map((r) => r.words.join(" ").length + r.words.length * 0.6));
    const tagged = rows.some((r) => r.tags);
    const rowH = (h - 10) / rows.length;
    const size = Math.round(Math.min(num(p, "size", 86), (w - 20) / (chars * 0.38), rowH * (tagged ? 0.55 : 0.7)));
    const tagSize = Math.max(17, Math.round(size * 0.3));
    const body = rows
      .map((r) => {
        const cells = r.words
          .map((wd, i) => {
            const on = r.hi?.includes(i);
            const word = `<div style="font-family:'Source Serif 4',serif;font-weight:700;font-style:italic;font-size:${size}px;line-height:1.05;color:${on ? AC : INK}">${esc(wd)}</div>`;
            const tg = r.tags?.[i]
              ? `<div style="margin-top:6px;font-family:'Inter',sans-serif;font-weight:800;font-size:${tagSize}px;letter-spacing:.1em;text-transform:uppercase;color:${AC2}">${esc(r.tags[i])}</div>`
              : "";
            const bar = on ? `border-bottom:6px solid ${AC};` : "";
            return `<div style="display:flex;flex-direction:column;align-items:center;padding-bottom:4px;${bar}">${word}${tg}</div>`;
          })
          .join("");
        return `<div style="display:flex;gap:${Math.round(size * 0.28)}px;align-items:flex-start;height:${f1(rowH)}px;align-content:center;flex-wrap:nowrap;align-items:center">${cells}</div>`;
      })
      .join("");
    const fo = `<foreignObject x="0" y="0" width="${w}" height="${h}"><div xmlns="http://www.w3.org/1999/xhtml" style="width:${w}px;height:${h}px;display:flex;flex-direction:column;justify-content:center;white-space:nowrap">${body}</div></foreignObject>`;
    return svgBox(w, h, p, fo);
  },

  /** Reed-Kellogg compound sentence: two members stacked, verbs joined by a dotted line with the conjunction on a step. */
  "compound-sentence"(w, h, p) {
    type Member = { s: string; v: string; c?: string; sMod?: string };
    const top: Member = (p.top as Member) ?? { s: "wind", v: "blew", sMod: "The" };
    const bottom: Member = (p.bottom as Member) ?? { s: "ship", v: "was", c: "safe", sMod: "the" };
    const conj = str(p, "conj", "but");
    const x0 = 20, x1 = w * 0.8, dv = x0 + (x1 - x0) * 0.4, dc = x0 + (x1 - x0) * 0.72;
    const ys = [h * 0.3, h * 0.76];
    let g = "", labels = "";
    const word = (x: number, y: number, t: string) => lab(x, y - 10, SERIF(t), { size: 62, html: true, ay: 1 });
    const verbX: number[] = [];
    [top, bottom].forEach((m, k) => {
      const y = ys[k];
      g += S.line(x0, y, x1, y, { sw: 6 });
      g += S.line(dv, y - 74, dv, y + 26, { sw: 6 });
      labels += word((x0 + dv) / 2 + 20, y, m.s);
      if (m.c) {
        g += S.line(dc - 34, y - 76, dc, y, { sw: 6 });
        labels += word((dv + dc - 34) / 2, y, m.v) + word((dc + x1) / 2 + 6, y, m.c);
      } else {
        labels += word((dv + dc - 34) / 2, y, m.v);
      }
      verbX.push(dv + 46 + k * 110);
      if (m.sMod) {
        // modifier on a slanted line below the subject, text running along the slant
        const sx = x0 + 70, ex = sx + 50, ey = y + 60;
        g += S.line(sx, y, ex, ey, { sw: 4 });
        const ang = (Math.atan2(ey - y, ex - sx) * 180) / Math.PI;
        const a = Math.atan2(ey - y, ex - sx);
        const mx = (sx + ex) / 2 + Math.sin(a) * 9, my = (y + ey) / 2 - Math.cos(a) * 9;
        g += `<text x="${f1(mx)}" y="${f1(my)}" transform="rotate(${f1(ang)} ${f1(mx)} ${f1(my)})" text-anchor="middle" style="font-family:'Source Serif 4',serif;font-weight:700;font-style:italic;font-size:28px;fill:${INK}">${esc(m.sMod)}</text>`;
      }
    });
    // dotted connector from verb to verb, stepped, with the conjunction on the solid step
    const mid = (ys[0] + ys[1]) / 2 - 18;
    g += S.path(`M${f1(verbX[0])},${f1(ys[0] + 4)} L${f1(verbX[0])},${f1(mid)}`, { sw: 4, dash: "3 9" });
    g += S.line(verbX[0], mid, verbX[1], mid, { sw: 5 });
    g += S.path(`M${f1(verbX[1])},${f1(mid)} L${f1(verbX[1])},${f1(ys[1] - 4)}`, { sw: 4, dash: "3 9" });
    labels += lab((verbX[0] + verbX[1]) / 2, mid - 4, SERIF(conj), { size: 40, html: true, ay: 1, color: AC });
    return svgBox(w, h, p, g + labels);
  },

  /** Projectiles launched at the same speed and several angles; ranges R = v0^2 sin(2 theta)/g are computed, so 45 deg goes farthest and complementary angles land together. */
  "projectile"(w, h, p) {
    const angles = (Array.isArray(p.angles) ? p.angles : [15, 30, 45, 60, 75]) as number[];
    const v0 = 1, gr = 1;
    const range = (deg: number) => (v0 * v0 * Math.sin((2 * deg * Math.PI) / 180)) / gr;
    const peak = (deg: number) => (v0 * Math.sin((deg * Math.PI) / 180)) ** 2 / (2 * gr);
    const Rmax = Math.max(...angles.map(range)), Hmax = Math.max(...angles.map(peak));
    const pw = w * 0.6, left = 30, bot = h - 34, top = 20;
    const sc = Math.min((pw - left - 20) / Rmax, (bot - top) / Hmax);
    const X = (x: number) => left + x * sc, Y = (y: number) => bot - y * sc;
    let g = S.line(left - 10, bot, X(Rmax) + 30, bot, { sw: 4, stroke: MUTED2 });
    const best = angles.reduce((a, b) => (range(b) > range(a) ? b : a));
    let labels = "";
    for (const deg of angles) {
      const t = (deg * Math.PI) / 180;
      const y = (x: number) => x * Math.tan(t) - (gr * x * x) / (2 * v0 * v0 * Math.cos(t) ** 2);
      const on = deg === best;
      g += S.path(plot(y, 0, range(deg), X, Y, 160), { sw: on ? 7 : 4, stroke: on ? AC : MUTED2 });
    }
    // landing labels: complementary angles share one spot
    const spots = new Map<string, number[]>();
    for (const deg of angles) {
      const k = range(deg).toFixed(6);
      spots.set(k, [...(spots.get(k) ?? []), deg]);
    }
    for (const [k, degs] of spots) {
      const x = X(Number(k)), on = degs.includes(best);
      g += S.circle(x, bot, on ? 9 : 6, { fill: on ? AC : MUTED2 });
      if (on) labels += lab(x + 14, bot - 10, degs.map((d) => `${d}^\\circ`).join("\\,\\&\\,"), { size: 36, color: AC, ax: 0, ay: 1 });
      else if (degs.length > 1) labels += lab(x, bot + 6, degs.map((d) => `${d}^\\circ`).join("\\,\\&\\,"), { size: 24, color: MUTED2, ay: 0 });
    }
    const eq = str(p, "eq", "R = \\dfrac{v_0^2 \\sin 2\\theta}{g}");
    labels += lab(w - 10, h * 0.45, eq, { size: num(p, "eqSize", 54), ax: 1 });
    return svgBox(w, h, p, `<desc>best=${best}</desc>` + g + labels);
  },

  /** Falling with linear drag: v = v_t (1 - e^{-t/tau}), v_t = mg/k, tau = m/k; the tangent at t = 0 has slope g and meets v_t at tau. */
  "terminal-velocity"(w, h, p) {
    const T = 4.2;
    const pw = w * 0.6, left = 60, top = 34, bot = h - 34;
    const X = (t: number) => left + (t / T) * (pw - left);
    const Y = (v: number) => bot - v * (bot - top) * 0.82;
    const v = (t: number) => 1 - Math.exp(-t);
    let g = "";
    g += S.arrow(X(0), bot, X(T) + 20, bot, { sw: 4, stroke: MUTED2 });
    g += S.arrow(X(0), bot, X(0), top - 20, { sw: 4, stroke: MUTED2 });
    g += S.line(X(0), Y(1), X(T), Y(1), { sw: 4, stroke: AC2, dash: "14 10" });
    // initial slope dv/dt = v_t / tau = g reaches v_t at t = tau (= 1 here)
    g += S.line(X(0), Y(0), X(1), Y(1), { sw: 3, stroke: MUTED2, dash: "6 8" });
    g += S.path(plot(v, 0, T, X, Y), { sw: 7, stroke: AC });
    let labels = lab(X(0) - 12, Y(1), "v_t", { size: 40, color: AC2, ax: 1 });
    labels += lab(X(0.5) - 10, Y(0.5) - 4, "g", { size: 34, color: MUTED2, ax: 1, ay: 1 });
    labels += lab(X(T) + 26, bot, "t", { size: 38, color: MUTED2, ax: 0 });
    labels += lab(X(0) + 14, top - 22, "v", { size: 38, color: MUTED2, ax: 0, ay: 0 });
    const eq = str(p, "eq", "v_t = \\dfrac{mg}{k}");
    labels += lab(w - 10, h * 0.45, eq, { size: num(p, "eqSize", 58), ax: 1 });
    return svgBox(w, h, p, `<desc>v(tau)/v_t=${v(1).toFixed(3)}</desc>` + g + labels);
  },
};

// ------------------------------------------------------------------ public API
export const DIAGRAM_TYPES: string[] = Object.keys(DIAGRAMS);

/** SVG markup for a diagram. Size defaults to the concept hero box; override with params.w / params.h. */
export function diagramSvg(type: string, params: DiagramParams = {}): string {
  const fn = Object.prototype.hasOwnProperty.call(DIAGRAMS, type) ? DIAGRAMS[type] : undefined;
  if (!fn) throw new Error(`Unknown diagram type: ${type}`);
  return fn(num(params, "w", W), num(params, "h", H), params);
}

/** KaTeX display rows, for specs that have formulas but no diagram. */
export function texRows(rows: string[]): string {
  return rows.map((t) => `<div class="row">${tex(t, true)}</div>`).join("");
}
