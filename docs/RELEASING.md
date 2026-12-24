# Releasing

1. Build and test-patch each bundle (no `--force`), record verification honestly.
2. Update README table, CHANGELOG.md and patches-bundle.json version/description.
3. Commit, then create a GitHub release tagged `vX.Y.Z` with every `.mpp` attached.
4. Morphe Manager sources tracking this repo pick up the new release automatically.
5. State device-test status in the release notes. Patch-time success is not runtime success.

Source code publication is pending: bundles are currently built in a local workspace.
