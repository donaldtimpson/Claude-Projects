"""Canonical lesson number for each slide-lesson slug.

Numbers follow the course sequence (L1..L20), matching the numbered homework
drills in content/grammar/drills/lesson-NN.json. Generated files are prefixed
with the zero-padded number (e.g. 02_the-noun.pptx) so lessons sort and are
easy to locate. Add new lessons here.
"""

LESSON_NUMBERS = {
    "foundations": 1,
    "the-noun": 2,
    "the-verb": 3,
    "adjectives-participles": 4,
    "pronouns-1": 5,
    "pronouns-2": 6,
    "the-adverb": 7,
    "prepositions-phrases": 8,
    "conjunctions": 9,
    "sentences-interjection": 10,
    "noun-in-depth": 11,
    "pronouns-depth": 12,
    "adjectives-depth": 13,
    "verb-depth-1": 14,
    "verb-depth-2": 15,
    "adverbs-prepositions-depth": 16,
    "conjunctions-analysis": 17,
    "syntax-letters": 18,
    "punctuation": 19,
    "reference-verbs-capitals": 20,
}


def numbered_stem(slug, suffix=""):
    """Return the output filename stem, prefixed with the zero-padded lesson
    number when known (e.g. numbered_stem('the-noun') -> '02_the-noun').
    Falls back to the bare slug for any unmapped lesson."""
    n = LESSON_NUMBERS.get(slug)
    prefix = f"{n:02d}_" if n else ""
    return f"{prefix}{slug}{suffix}"
