# DiscSim 3D
Standalone 3D disc-golf flight simulator (pure Java 6-DOF core + demo Android app). Separate from DiscFlight; to be merged later.
- Core: `Vec3`, `DiscParams`, `FlightSim` (RK4), `SimCalibration`; view: `SimView`; UI: `MainActivity`.
- Turn/fade: phenomenological moments (turn early, fade late), calibrated in `test/`.
- Known issues: hard throws (60+ mph) with turn discs don't fade back; fast-driver carry 20-40 ft short of DiscFlight.
- Data notes: Kamaruddin 2011 wind-tunnel coefficients not yet used. No Play Services, no INTERNET.
Version 0.4.
