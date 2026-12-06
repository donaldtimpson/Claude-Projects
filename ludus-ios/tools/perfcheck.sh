#!/bin/zsh
# Ludus perf check — app + render-server CPU per screen on a booted simulator.
#
#   tools/perfcheck.sh <udid> [seconds=15] [game ...]          (default: every game, then the idle screens)
#   IDLE_ONLY=1 tools/perfcheck.sh <udid>                      (just the idle screens)
#
# Install a Release (-O) build first, with the DEBUG hooks compiled in:
#   xcodebuild -project Ludus.xcodeproj -scheme Ludus -configuration Release \
#     -destination 'generic/platform=iOS Simulator' -derivedDataPath build/perf \
#     SWIFT_ACTIVE_COMPILATION_CONDITIONS=DEBUG CODE_SIGNING_ALLOWED=NO build
#   xcrun simctl install <udid> build/perf/Build/Products/Release-iphonesimulator/Ludus.app
#
# Each run launches the app with LUDUS_* env, waits WARM seconds (default 4), then samples the app's
# and the simulator's backboardd (the render server) cumulative CPU time once a second. A game played
# by the bot (LUDUS_BOT=0.85) is flagged over 20% app CPU; an idle screen (home, a world page, the full
# album, a paused game, a game's intro card) over 2%. The render column is informational: it counts
# compositing work, incl. Core Animation ambience, which costs the app nothing.
set -u
U=${1:?usage: perfcheck.sh <udid> [seconds] [game ...]}; shift
SECS=${1:-15}; [ $# -gt 0 ] && shift
WARM=${WARM:-4}
APP=com.timpsonlyceum.Ludus
BB=$(xcrun simctl spawn $U launchctl list 2>/dev/null | awk '/com.apple.backboardd$/ {print $1}')
GAMES=(ballista omnibus timesTableNinja fountain libra flagFrenzy pharosBeam zooFerry pigeonPost agrippaMap
       polyphemus scrollCatcher minervaOwl wordBridge synonymSnake portaCustos torches chariotCode whereLeo mosaicMender
       critterSort dressMarcus zookeeper seesaw forge timeGuard caesarWheel milestone dig chariot
       figStall porcus clockTower bakery donkeyDeal pianoMouse maestroMouse comedyTragedy galleyDrum echoCave)
[ $# -gt 0 ] && GAMES=("$@")
[ -n "${IDLE_ONLY:-}" ] && GAMES=()
FLAGS=0

secs_of() { perl -e 'my $v=0; $v=$v*60+$_ for split /:/, shift; print $v' "$1"; }

# measure <label> <limit%> KEY=VAL ...
measure() {
  local label=$1 limit=$2; shift 2
  xcrun simctl terminate $U $APP >/dev/null 2>&1; sleep 1
  local envs=(); for kv in "$@"; do envs+=("SIMCTL_CHILD_$kv"); done
  local out; out=$(env $envs xcrun simctl launch $U $APP 2>&1); local pid=${out##*: }
  sleep $WARM
  local a0 b0 t0 a1 b1 t1
  a0=$(ps -o time= -p $pid 2>/dev/null); b0=$(ps -o time= -p $BB 2>/dev/null)
  t0=$(perl -MTime::HiRes=time -e 'printf "%.3f", time')
  [ -z "$a0" ] && { printf "%-22s DIED\n" $label; FLAGS=$((FLAGS + 1)); return; }
  sleep $SECS
  a1=$(ps -o time= -p $pid 2>/dev/null); b1=$(ps -o time= -p $BB 2>/dev/null)
  t1=$(perl -MTime::HiRes=time -e 'printf "%.3f", time')
  [ -z "$a1" ] && { printf "%-22s DIED\n" $label; FLAGS=$((FLAGS + 1)); return; }
  local app rnd
  app=$(perl -e 'printf "%.1f", 100*($ARGV[1]-$ARGV[0])/($ARGV[3]-$ARGV[2])' $(secs_of $a0) $(secs_of $a1) $t0 $t1)
  rnd=$(perl -e 'printf "%.1f", 100*($ARGV[1]-$ARGV[0])/($ARGV[3]-$ARGV[2])' $(secs_of $b0) $(secs_of $b1) $t0 $t1)
  local mark=""
  if perl -e 'exit !($ARGV[0] > $ARGV[1])' $app $limit; then mark="  <-- over ${limit}%"; FLAGS=$((FLAGS + 1)); fi
  printf "%-22s app %5s%%   render %5s%%%s\n" $label $app $rnd "$mark"
}

for g in $GAMES; do
  measure $g 20 LUDUS_GAME=$g LUDUS_AUTOPLAY=1 LUDUS_BOT=0.85 LUDUS_MUTE=1
done
measure idle:home 2 LUDUS_MUTE=1 LUDUS_NO_ONBOARD=1
measure idle:players 2 LUDUS_MUTE=1 LUDUS_SCREEN=players
measure idle:world 2 LUDUS_MUTE=1 LUDUS_WORLD=Math
measure idle:album_full 2 LUDUS_MUTE=1 LUDUS_SCREEN=album LUDUS_ALBUM=full
for g in ${=PAUSED:-flagFrenzy pharosBeam zooFerry wordBridge forge critterSort}; do
  measure idle:pause_$g 2 LUDUS_GAME=$g LUDUS_PAUSE=1 LUDUS_MUTE=1
done
measure idle:intro_wordBridge 2 LUDUS_GAME=wordBridge LUDUS_MUTE=1
xcrun simctl terminate $U $APP >/dev/null 2>&1
echo "$FLAGS flagged"
exit $(( FLAGS > 0 ))
