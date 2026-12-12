## Summary

<!-- Describe what this PR changes and why. -->

## Related Issue(s)

<!-- e.g. Closes #12 -->

## Platforms Tested

- [ ] Shared `:shared` (`./gradlew :shared:testDebugUnitTest :shared:jvmTest`)
- [ ] Desktop (`./gradlew :desktopApp:test :desktopApp:compileKotlin`)
- [ ] Android (`./gradlew :androidApp:assembleDebug`)
- [ ] iOS (`xcodegen` / `swiftc -typecheck` / simulator build)

## Checklist

- [ ] Code preserves 100% local-first storage (no accounts, tracking, or cloud dependency).
- [ ] Room schema version bumped, schema JSON exported, and migration tests updated (if DB entities changed).
- [ ] New or updated unit/UI tests added for the behavior.
- [ ] `CHANGELOG.md` updated if user-facing behavior changed.
