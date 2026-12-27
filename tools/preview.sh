#!/bin/bash
# Draws the screens without a device: tools/preview.sh <folder for the pictures> ["Name Name"]
# (the previews are in app/src/debug/.../ui/Previews.kt; needs the Android CLI, `android`)
set -e
cd "$(dirname "$0")/.."
out="${1:?where to put the pictures}"; mkdir -p "$out"
P=com.jeiel85.jangdan.ui.PreviewsKt
android preview render --output "$(cygpath -w "$out" 2>/dev/null || echo "$out")" \
  $(for name in ${2:-First Count Going Missed Quick Paused Again Over Pick Rules Wide WideFirst Small Large Mark Menu MenuGoing Sweep HowTo Setting SettingSale SettingOwned Credit MenuWide HowToWide MenuSmall MenuLarge HowToLarge MenuTablet}; do echo "--fqn $P.$name"; done) :app
