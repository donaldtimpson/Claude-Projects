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

  /** Reed-Kellogg diagram of a subject / linking verb / attribute sentence. */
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
    labels += tag((x0 + d1) / 2, "subject") + tag((d1 + d2 - 42) / 2, "verb") + tag((d2 + x1) / 2 + 8, "attribute");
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
