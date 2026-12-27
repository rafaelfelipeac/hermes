# H2b · Android runtime proof

Use the H1 host prerequisites and a fresh, booted English API 32 Google APIs emulator on an isolated ADB server. Set `HERMES_DISPOSABLE_SERIAL` to its emulator serial. This authorizes installation and restart of the debug app. Never select a personal device. Keep the same SDK, ADB endpoint and temporary directory across harness processes so they share the serial lock.

Run `./hermes smoke` and then `./hermes review --profile smoke`. Keep the debug APK in place for review. The result records both SHA-256 digests, the serial, launch activity and selected Home tab. A runtime failure appends the sanitized crash buffer to smoke.log. A new run after a rebuild needs its own proof.

Full verification and changed runs routed to full require smoke before instrumentation. Standalone smoke proves startup only. Require matching runtime proof before capturing screenshots or accepting device integration. Host CI and the three-class migration job remain separate and cannot establish full coverage.
