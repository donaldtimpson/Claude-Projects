import fs from "node:fs";
import { approvedIds } from "../../lib/thumbs/reviewed";

// Turns the review page's exported db docs into upload.ts's --approved file.
// Input: a JSON array of { id, choice } (the `review` collection). choice "keep" = approved
// ("Use new" / "Use in test"); "swap" = redo. Prints the approved ids as a JSON array.
//
// Usage (from edu-web/):
//   npx tsx scripts/thumbs/approved-ids.ts review-docs.json > approved.json

const file = process.argv[2];
if (!file) {
  console.error("usage: approved-ids.ts <review-docs.json>");
  process.exit(1);
}
const docs = JSON.parse(fs.readFileSync(file, "utf8")) as { id: string; choice?: string }[];
if (!Array.isArray(docs)) throw new Error("expected a JSON array of { id, choice }");
const ids = approvedIds(docs);
console.log(JSON.stringify(ids, null, 2));
console.error(`${ids.length} approved of ${docs.length} reviewed`);
