  - name: Set up JDK 17
    uses: actions/setup-java@v4
    with:
      java-version: '17'
      distribution: 'temurin'

  - name: Make gradlew executable
    run: chmod +x gradlew

  - name: Build Debug APK
    run: ./gradlew assembleDebug

  - name: Upload APK
    uses: actions/upload-artifact@v4
    with:
      name: TrackDash3D-debug-apk
      path: app/build/outputs/apk/debug/*.apk
