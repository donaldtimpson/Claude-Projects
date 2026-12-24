#!/bin/zsh
# Regenerates app/src/main/assets/ios_advances.txt and ios_kerning.txt on a Mac (the system SF Rounded
# and New York are the iOS ones). IosLines reads them to break lines where iOS does.
#   advances: every character's advance (em) per family, weight and size — tracking included
#   kerning:  pair kerning (em); SF Rounded kerns the same at every size, New York by optical size
#             (5 sizes, interpolated between: within ~0.002 pt of every size in between)
set -e
cd "$(dirname "$0")"
A=../../app/src/main/assets
T=$(mktemp -d)
swiftc -O advances.swift -o $T/advances
swiftc -O kerning.swift -o $T/kerning
CHARS=$(head -1 $A/ios_advances.txt | cut -d' ' -f2)   # the character set stays as it is
SIZES="9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,28,30,32,34,36,38,40,42,46,48,56,64"
{ echo "chars $CHARS"; echo "sizes $SIZES"; $T/advances $CHARS $SIZES 5; } > $T/adv.txt
$T/kerning $CHARS 20 5 rounded > $T/kern.txt
for z in 9 13 20 32 64; do $T/kerning $CHARS $z 5 serif $z >> $T/kern.txt; done
mv $T/adv.txt $A/ios_advances.txt
mv $T/kern.txt $A/ios_kerning.txt
rm -rf $T
