# Test environment

Runs the Pi's web server and a simulated Russound controller on this Mac. No real room is affected.

```sh
dev/start-backend.sh            # start; Q in the dummy stops both
dev/start-backend.sh --reset    # start again with the original rooms and values
```

- Web UI: <http://localhost:8000>. In the app, tap "Use the test environment" in the settings (debug builds
  only). That is `http://10.0.2.2:8000` in the Android emulator and `http://localhost:8000` in the iOS simulator.
- HTTPS with its own CA, like on the Pi: `https://localhost:8443` (Android emulator: `https://10.0.2.2:8443`).
  The script prints the CA's fingerprint to compare in the app. `--reset` creates a new CA, as a reinstalled Pi would.
- The test environment announces itself like a Pi, so the iOS simulator lists it. The Android emulator has its own
  network and does not see it; type the address there.
- The terminal shows the dummy controller. Change power, source or volume there to act like a wall keypad
  (`Tab` switches panes, arrows select, `+`/`-` change). `R` makes the controller stop answering.
- `--no-tui` runs it without the text interface. Put `--reset` first if you use both.
- `WEB_HOST=0.0.0.0 dev/start-backend.sh` also lets devices on your network connect, such as a real phone.
  It then appears in the list of the app's settings.
  Anyone on the network can then use it.

The server code comes from the checkout in `~/Documents/MPDRussoundPi` (branch `develop`), with its
`.venv`. Set `MPDRUSSOUND_DIR` to use another one, for example a worktree with a change to try out.
