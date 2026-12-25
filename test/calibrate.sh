#!/bin/bash
# Fit the simulator's tuning constants to the app's current flight model.
set -e
cd "$(dirname "$0")/.."
O=$(mktemp -d)
mkdir -p $O/ref && sed 's/^package com.buddyapps.discflight;//' /dev/null
javac -d "$O" test/ref/FlightModel.java java/com/buddyapps/discsim/Vec3.java java/com/buddyapps/discsim/DiscParams.java java/com/buddyapps/discsim/FlightSim.java java/com/buddyapps/discsim/SimCalibration.java test/Calibrate.java
java -cp "$O" Calibrate "$@"
rm -rf "$O"
