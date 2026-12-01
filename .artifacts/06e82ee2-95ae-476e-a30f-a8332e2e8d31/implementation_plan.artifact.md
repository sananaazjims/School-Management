# Implementation Plan - Fix Render Issue: assetStream is null

The goal is to resolve the `NullPointerException` occurring during preview inflation. The error `Cannot invoke "java.io.InputStream.available()" because "assetStream" is null` typically indicates a failure to load a font or asset that doesn't exist.

## Proposed Changes

### [Component Name] Themes and Styles

#### [MODIFY] [themes.xml](file:///C:/Users/aijaz/AndroidStudioProjects/SchoolMgmt/app/src/main/res/values/themes.xml)
- Change `android:fontFamily` from `sans` to `sans-serif`. `sans` is not a recognized system font family in this context and triggers a failed asset lookup.

### [Component Name] UI Theme

#### [MODIFY] [Theme.kt](file:///C:/Users/aijaz/AndroidStudioProjects/SchoolMgmt/app/src/main/java/com/example/schoolmgmt/ui/theme/Theme.kt)
- Update `SchoolMgmtTheme` to disable dynamic colors when in inspection mode (preview). This prevents the previewer from attempting to access system resources that might not be available.

### [Component Name] Layouts

#### [MODIFY] [activity_admin_dashboard.xml](file:///C:/Users/aijaz/AndroidStudioProjects/SchoolMgmt/app/src/main/res/layout/activity_admin_dashboard.xml)
- Add `tools:context` to help the Layout Editor correctly resolve themes and resources.

## Verification Plan

### Manual Verification
- Render the `GreetingPreview` in `MainActivity.kt` using `render_compose_preview`.
- Verify that the XML preview for `activity_admin_dashboard.xml` no longer shows the "Error inflating the preview" message (this will be done by the user in the IDE).
