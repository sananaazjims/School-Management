# Fix Type Mismatch in `app/build.gradle.kts`

The user is encountering a sync error: `Argument type mismatch: actual type is 'Double', but 'Int' was expected` at line 10, column 27 of `app/build.gradle.kts`. This corresponds to the `37` in `version = release(37)`.

## User Review Required

> [!IMPORTANT]
> The current `compileSdk` configuration uses `release(37)`, but Android 16 is API 36. It is highly likely that `36` should be used instead of `37`, as API 37 (Android 17) is not yet released or supported in the current AGP version's `release()` DSL in the same way.

## Proposed Changes

### `app` module

#### [MODIFY] [build.gradle.kts](file:///C:/Users/aijaz/AndroidStudioProjects/SchoolMgmt/app/build.gradle.kts)

- Change `release(37)` to `release(36)` to match the supported Android 16 API level.
- Alternatively, if `37` was intended, ensure it is explicitly treated as an `Int` (though literal `37` is already an `Int`, the mismatch suggests a potential shadowing or DSL resolution issue). I will try changing it to `36` first as it is the most likely intended value for a minor API level setup (36.1).

## Verification Plan

### Automated Tests
- Run `gradle_sync` to ensure the project syncs without the type mismatch error.
- Run `gradle_build` (specifically `:app:assembleDebug`) to verify the build completes.

### Manual Verification
- None required.
