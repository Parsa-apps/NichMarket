# Release APK Validation Checklist

This checklist applies to the independent development branch
`feature/free-first-backend-foundation`. It does not authorize merging into `main`
or publishing an APK.

## Required CI checks

- [ ] Confirm the Debug APK job completes successfully.
- [ ] Confirm the signed Release APK job completes successfully.
- [ ] Confirm the release artifact is uploaded as `NichMarket-release-apk`.
- [ ] Verify the APK signature with Android build tools.
- [ ] Verify the application ID and version metadata.
- [ ] Install and smoke-test the release build on a physical Android device.

## Signing and publication safeguards

- Keep keystore files and passwords in GitHub Actions secrets only.
- Never commit signing credentials or the decoded keystore.
- Do not replace or publish the currently released application until the
  release artifact has been verified and explicitly approved.
