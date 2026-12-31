// YouTube descriptions carry a header block written for viewers ON YouTube:
//
//   📘 Free notes, quiz & course test for this lecture: <this site's lecture page>
//   ▶️ Full course, in order: <the playlist>
//   ⏭️ Next lecture: … — <youtube.com link>
//   📱 Take the course with you: the Timpson Lyceum app — <link>
//
// On the site that block points back at the page you're already on (and at
// YouTube), so it is stripped before a description is stored or shown. The
// summary and the VIDEO CONTENTS / Chapters text below it are kept.
//
// The block is "the run of leading lines that start with one of these emoji";
// keep the list in step with HEADER_EMOJI in the metadata-refresh tooling.

const HEADER_EMOJI = ["📘", "🎬", "▶️", "▶", "⏭️", "⏭", "⏮️", "⏮", "📚", "📱"];

function isHeaderLine(line: string): boolean {
  const t = line.trimStart();
  return HEADER_EMOJI.some((e) => t.startsWith(e));
}

/** Remove the leading YouTube header block (and the blank lines after it). */
export function stripYouTubeHeader(description: string): string {
  const lines = description.replace(/\r\n/g, "\n").split("\n");
  let i = 0;
  while (i < lines.length && lines[i].trim() === "") i++;
  if (i >= lines.length || !isHeaderLine(lines[i])) return description;
  while (i < lines.length && isHeaderLine(lines[i])) i++;
  while (i < lines.length && lines[i].trim() === "") i++;
  return lines.slice(i).join("\n");
}
