# ShadowFox Ultra Cleaner 8.0 beta 8

Isolated package: ca.shadowfoxtv.taskkiller.beta. This branch produces a signed CI artifact only. Do not merge this branch or publish an ordinary GitHub release until beta QA is complete. Production updater checks are disabled for beta.

## Beta 8
- Carries the detailed instrument deck, soft focus light and signed V8 updater from Beta 7. Adds specific icons for update and dialog navigation controls.
- Forward release used for device verification of the complete signed-feed, APK download and in-place self-update path from Beta 7.

## Beta 7
- Adds a signed, isolated V8 update feed with automatic startup checks and Settings controls. APK size/hash, package/version and the original signing certificate must all match before an in-place update. Supported root installs reopen the app; other devices use Android's installer and unknown-source permission flow.
- Replaces selection corner frames and default grey focus fills with a restrained cyan light below the focused control. Support dialog actions share the same treatment.
- More intricate glossy instruments: 100 graduations, ten-point scale labels, machined bezel details, concentric index rings, engraved legends and a small percentage-free inset derived from the actual main reading.
- Preserves the approved layout, flat submenus and foreground-only telemetry cadence. No additional sensor polling or fabricated measurements.

## Beta 6
- Extends the approved console design through Streaming, Applications, Device Center, Settings, results and support: flat sections and dividers replace nested bordered cards.
- Compact app rows show real app icons and inline controls; icon loading stays off the UI thread. Device and network details use open readouts. History and diagnostic lines support remote focus and scrolling.
- Support tools use the same custom controls and cut-corner dialog surface. Cleanup, app protection, maintenance, reporting and export behavior are unchanged.

## Beta 5
- Rebalanced console proportions with slim text/icon navigation and an underline selection marker.
- Custom cut-corner primary control, smaller tool controls and independent D-pad focus brackets replace the repeated filled button blocks.
- Larger floating glossy instruments and unboxed system status remove the repeated dashboard-card layout. Existing cleanup behavior is unchanged.

## Beta 4
- Saturated electric-blue/cyan and orange/gold dial faces, colored halos, polished chrome rims and static glass highlights make the instruments stand out.
- Rich instrument graphics: machined metallic bezels, segmented illuminated rings, numbered scales, shaded needles, lens highlights and digital inset readouts.
- Custom vector navigation/action icons and illustrated connectivity, thermal and access tiles over a subtle engineering-grid background.
- Retains real RAM/storage measurements and 15-second foreground sampling; decorative graphics are static and do not simulate sensor readings.

## Beta 3
- New graphical dashboard with round memory and storage instrument dials, segmented ticks, smooth needles and large numerical readings.
- Storage percentage uses the device's measured total and available storage; missing readings show a dash instead of a fabricated value.
- Cyan memory / copper storage accents, graphite instrument faces, system connectivity / thermal / access panel and a compact TV action row.
- Retains lifecycle-aware 15-second sampling, existing cleanup behavior and the isolated beta package. No additional background telemetry or network polling.

## Beta 2
- Skip restricted Android 14+ RAM operations rather than scanning or pretending to stop apps; Smart Optimize still clears own cache.
- Stop periodic dashboard telemetry while backgrounded and reduce sampling frequency to 15 seconds.
- Reuse cached application metadata but refresh running/protected flags on each list visit; refresh visible storage after cleanup.
- Center wide layouts and respect system display insets. Build artifacts use the Gradle version automatically.

## Beta 1 changes
- Shared responsive Compose performance center for TV, tablet and mobile with six sections, remote focus outline, official logo, no background IP weather lookups, and lightweight memory/storage/network telemetry.
- Shared serialized optimization entry point with shorter root discovery; Google TV Streamer bypasses root detection; faster ps-first root process discovery; Android 14+ standard mode does not falsely report app stops.
- Cache and RAM outcomes are observed, not guaranteed. Root app stopping remains force-stop, not app uninstallation; protected apps, launchers, VPN services, and ShadowFox packages are excluded.
- Explicit streaming preparation protects selected player and avoids cache clearing. Daily opt-in maintenance clears only this app's cache.
- Beta and production packages can coexist; separate preferences, app protection settings and history.

## Physical device acceptance checks (not executed by CI)
- Google TV Streamer: startup with no root prompt; boost/scan/optimizer; D-pad every tab and back navigation.
- Tanix: measure elapsed seconds for cold and warm optimizations, confirm no frozen focus at 720p and 1080p.
- Rooted tablet and phone: root permission prompt, accept/deny; protect an application then verify it is not force-stopped.
- Non-root Fire TV and Android phone/tablet: confirm honest process visibility and background cleanup limitations; test settings and player launch.
- Check both stable and beta installed simultaneously and that stable production update flow is unaffected.
