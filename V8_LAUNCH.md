# ShadowFox Ultra Cleaner 8.0.0

Android TV stable upgrade candidate, version code 198. This branch builds a signed APK as a workflow artifact only. The existing beta branch and beta feed stay separate.

The production package is ca.shadowfoxtv.taskkiller. The initial upgrade from 7.2.9 uses Platinum Setup or a signed direct install. Version 8 reads the signed Platinum Setup catalogue, selects only the stable cleaner entry and verifies the release file and original app signer before installation.

The release tag must be v8.0.0 and the asset must be ShadowFox-TV-Cache-Cleaner-v8.0.0.apk. Publish the signed catalogue only after checking the released asset. Never reuse a version code for another binary.
