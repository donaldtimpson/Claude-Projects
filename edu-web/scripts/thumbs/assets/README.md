# Thumbnail assets

Images that thumbnail specs may reference: historical art, portraits and Donald's own lecture frames or cut-outs. Paths in specs are relative to this folder, and every file here must have a row in `sources.json` (`source` URL, `licence`, and `credit` where required). Allowed licences are `PD`, `CC0`, `CC-BY-4.0`, `CC-BY-SA-4.0` (attribution recorded in `credit`) and `own`; anything else, or anything whose status cannot be confirmed on its source page, does not belong here. `tests/thumbs-assets.test.ts` enforces this.
