# Collections Host (native Android)
1. Put these files at the root of a GitHub repo (including the hidden .github folder) and push to `main`.
2. Actions tab > "Build Android APK". Download the APK from Artifacts, or push a tag (`git tag v2.0 && git push origin v2.0`) to get it under Releases.
3. Server address: set the repository variable `SERVER_URL` to your server's https address.
4. Install. On Android 13+: App info > three dots > Allow restricted settings, then allow SMS.
If a previous version will not update, uninstall it first.
