#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
cd "$REPO_ROOT"

if [[ ! -f "$REPO_ROOT/local.properties" && -z "${ANDROID_HOME:-}" && -z "${ANDROID_SDK_ROOT:-}" && -d "/home/tazztone/Android/Sdk" ]]; then
  export ANDROID_HOME="/home/tazztone/Android/Sdk"
fi

IDS=""
PACK=""
ALL="false"
MODES=()
FPS="24"
DEBUG_HUD="false"
BACK_ANGLE="false"
OUT_DIR="$REPO_ROOT/captures/anim-inspect"

usage() {
  cat <<'EOF'
Usage: ./scripts/inspect-animations.sh [SELECTION] [MODES] [OPTIONS]

Selection (pick one; defaults to --all):
  --all                 Export all 150 animations across 15 packs
  --pack <csv>          One or more pack keys (e.g. squat,pull_gymnastics,strength_gym)
  --ids <csv>           Specific exercise IDs (e.g. air_squat,dl_bb,clean_bb)

Modes (combine any; defaults to --report --sheets):
  --report              Generate ranked biomechanical triage report (report.md + report.json)
  --overview            Generate per-pack overview grid PNGs (packs/<pack>_overview.png)
  --sheets              Generate cue-annotated 3-angle contact sheets (sheets/<pack>/<id>.png)
  --snapshot            Save contact sheets into baseline/ for later --diff comparison
  --diff                Generate stacked BEFORE vs AFTER sheets into diffs/<id>_diff.png
  --mp4                 Generate synced 3-angle H.264 MP4 loops into clips/<id>.mp4 (via ffmpeg)
  --turntable           Generate 360-degree rotating H.264 MP4 loops into clips/<id>_turntable.mp4

Options:
  --fps <n>             MP4 framerate (default: 24)
  --debug-hud           Overlay hip/knee/head Y coordinates on contact sheet tiles
  --back-angle          Include a 4th BACK 3/4 (-135 deg) row on contact sheets
  --out-dir <path>      Output directory (default: captures/anim-inspect)
  -h, --help            Show this help

Pack keys:
  squat, lunge_box, hinge_row, olympic, press_push, push_inverted,
  pull_gymnastics, gymnastics_skills, core_floor, plank_iso,
  dynamic_core, cardio_plyo, locomotion, machine_cardio, strength_gym
EOF
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --all) ALL="true"; shift ;;
    --pack) PACK="$2"; shift 2 ;;
    --ids) IDS="$2"; shift 2 ;;
    --report) MODES+=("report"); shift ;;
    --overview) MODES+=("overview"); shift ;;
    --sheets) MODES+=("sheets"); shift ;;
    --snapshot) MODES+=("snapshot"); shift ;;
    --diff) MODES+=("diff"); shift ;;
    --mp4) MODES+=("mp4"); shift ;;
    --turntable) MODES+=("turntable"); shift ;;
    --fps) FPS="$2"; shift 2 ;;
    --debug-hud) DEBUG_HUD="true"; shift ;;
    --back-angle) BACK_ANGLE="true"; shift ;;
    --out-dir) OUT_DIR="$2"; shift 2 ;;
    -h|--help) usage; exit 0 ;;
    *) echo "Unknown argument: $1" >&2; usage; exit 2 ;;
  esac
done

if [[ ${#MODES[@]} -eq 0 ]]; then
  MODES=("report" "sheets")
fi
MODES_CSV="$(IFS=,; echo "${MODES[*]}")"

GRADLE_ARGS=(
  ":app:testDebugUnitTest"
  "--rerun"
  "--tests" "com.wodgen.ultimate.engine.animation.AnimationInspectionExporterTest"
  "-Danim.inspect.enabled=true"
  "-Danim.inspect.outDir=$OUT_DIR"
  "-Danim.inspect.modes=$MODES_CSV"
  "-Danim.inspect.fps=$FPS"
  "-Danim.inspect.debugHud=$DEBUG_HUD"
  "-Danim.inspect.backAngle=$BACK_ANGLE"
)

if [[ -n "$IDS" ]]; then
  GRADLE_ARGS+=("-Danim.inspect.ids=$IDS")
elif [[ -n "$PACK" ]]; then
  GRADLE_ARGS+=("-Danim.inspect.pack=$PACK")
else
  GRADLE_ARGS+=("-Danim.inspect.all=true")
fi

exec ./gradlew "${GRADLE_ARGS[@]}"
