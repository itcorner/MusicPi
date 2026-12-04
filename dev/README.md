# Test environment

Runs the Pi's web server and a simulated Russound controller on this Mac. No real room is affected.

```sh
dev/start-backend.sh            # start; Q in the dummy stops both
dev/start-backend.sh --reset    # start again with the original rooms and values
```

- Web UI: <http://localhost:8000>. In the app, tap "Use the test environment" in the settings (debug builds
  only). That is `http://10.0.2.2:8000` in the Android emulator and `http://localhost:8000` in the iOS simulator.
- The terminal shows the dummy controller. Change power, source or volume there to act like a wall keypad
  (`Tab` switches panes, arrows select, `+`/`-` change). `R` makes the controller stop answering.
- `--no-tui` runs it without the text interface. Put `--reset` first if you use both.
- `WEB_HOST=0.0.0.0 dev/start-backend.sh` also lets devices on your network connect, such as a real phone.
  There, enter `http://<address of the Mac>:8000` in the app's settings.
  Anyone on the network can then use it.

The server code comes from `~/Documents/MPDRussoundPi-dummy`, a Git worktree of the branch
`fix/dummy-matches-controller`. Once that is merged, set `MPDRUSSOUND_DIR` to the normal checkout.
