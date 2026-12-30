#!/usr/bin/env bash
set -euo pipefail

dpkg-deb --info dist/*.deb
timeout 90s sudo apt-get -o Acquire::Retries=0 install -y --no-install-recommends openbox gnome-keyring libsecret-tools

node --test --test-timeout=120000 matching.test.cjs telegram.test.cjs

# Give Electron a real, isolated desktop keyring for the fake Telegram account in the smoke test.
XDG_CURRENT_DESKTOP=GNOME dbus-run-session -- xvfb-run -a bash -ec '
  openbox &
  printf "%s" "wavefold-ci-test-keyring" | gnome-keyring-daemon --unlock --components=secrets
  printf "%s" "ready" | secret-tool store --label="Wavefold CI" app wavefold-ci
  test "$(secret-tool lookup app wavefold-ci)" = ready
  node smoke.test.cjs ./dist/linux-unpacked/wavefold
'
