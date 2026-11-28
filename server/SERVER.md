# Crossbase 3D local server

Run **`server/run.bat`** on Windows or **`sh server/run.sh`** on macOS/Linux
from the extracted package. A JDK 17 or newer is required; no dependencies
need downloading. Both launchers compile UTF-8 and open the system default
browser at http://127.0.0.1:64232/ once the server listens. Ctrl+C stops it.
Use `--no-open` to skip opening the browser or `--port=8766` to change ports.
Use `server/run.bat test` or `sh server/run.sh test` for original and new tests.
Trusted local Java strategies only; never expose as a shared evaluation server.

## Requests from the web client

- GET `/api/state`: latest original snapshot; all positions are `[floor,x,y]`.
- GET `/api/map`: exact original map JSON.
- GET `/api/replay`: array of original snapshots, including tick 0.
- GET `/api/profiles`: active A/B bot IDs and available built-in profiles.
- POST `/api/reset?seed=20261116&botA=rush&botB=combined`: replace game and return tick 0. Invalid IDs leave the current game untouched. Leaving bot IDs out uses the shipped defaults.
- POST `/api/step`: advance one tick with all AI.
- POST `/api/step?player=0`: hold a single chosen bot in place for this tick.
- POST `/api/step?player=0&dx=1&dy=0&dz=0`: move it one grid cell. East is
  +x, south +y, up +z. Only one axis per tick, in −1..1; upstairs/downstairs
  require standing on a staircase. Blocked cells cause a hold while the
  rest of the match advances.
- POST `/api/step?player=0&floor=1&x=4&y=7`: walk one original BFS step
  toward a destination. Repeat destination on subsequent ticks to keep
  moving; send player alone to stop. Jailed bots cannot move.
- Step options use URL query parameters (empty POST body). Each mutation
  returns the latest snapshot. Invalid move arguments do not advance the
  simulation. On match end, tick advancement stops.


See ../README.md for student rules and the editable MyCommander choice hooks.
