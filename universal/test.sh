#!/bin/bash
set -eu
cd "$(dirname "$0")/.."
mkdir -p build
b=$(mktemp -d build/universal-check.XXXXXX)
javac -encoding UTF-8 --release 8 -d "$b" src/{Appearance,DockSlots,Compatibility,EvMode,Fuel,ObdValues,HybridData,Place,TripStats,Elm327,ObdChoices,Tile}.java tests/*.java
for check in AppearanceCheck DockCheck UniversalCheck EvCheck HybridCheck ObdCheck PlaceCheck TripCheck ElmCheck ObdChoicesCheck TileCheck; do
    java -ea -cp "$b" "tw.hrv.v9.$check"
done
if [ -f universal/test_amap.py ]; then python3 -B universal/test_amap.py; fi
