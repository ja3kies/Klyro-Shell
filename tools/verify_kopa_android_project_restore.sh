#!/usr/bin/env bash
# Builds only a trusted fixture generated here; Kopa itself never executes an imported project.
set -euo pipefail
root="${1:?repository source root required}"
work="$(mktemp -d)"
trap 'rm -rf -- "$work"' EXIT
source="$work/home/projects/Demo"
mkdir -p "$source/src/main/res/values" "$source/src/main/java/org/kopa/transfer/fixture" "$source/gradle" "$work/private/cache" "$work/private/restores" "$work/classes"
sdk="${KOPA_FIXTURE_SDK:-36}"
agp="${KOPA_FIXTURE_AGP:-9.2.1}"
[[ "$sdk" =~ ^[0-9]+$ && "$agp" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]
cat > "$source/settings.gradle.kts" <<'EOF'
pluginManagement {
    resolutionStrategy { eachPlugin {
        if (requested.id.id == "com.android.application") {
            useModule("com.android.tools.build:gradle:${requested.version}")
        } else if (requested.id.id == "org.jetbrains.kotlin.android") {
            useModule("org.jetbrains.kotlin:kotlin-gradle-plugin:${requested.version}")
        }
    } }
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement { repositories { google(); mavenCentral() } }
rootProject.name = "KopaTransferFixture"
EOF
cat > "$source/gradle/libs.versions.toml" <<EOF
[versions]
sdk = "$sdk"
agp = "$agp"
kotlin = "2.4.21"
[plugins]
android = { id = "com.android.application", version.ref = "agp" }
kotlin-android = { id = "org.jetbrains.kotlin.android", version.ref = "kotlin" }
EOF
cat > "$source/build.gradle.kts" <<'EOF'
plugins {
    alias(libs.plugins.android)
    alias(libs.plugins.kotlin.android) apply false
}
android {
    namespace = "org.kopa.transfer.fixture"
    compileSdk = libs.versions.sdk.get().toInt()
    defaultConfig {
        applicationId = "org.kopa.transfer.fixture"
        minSdk = 26
    }
}
EOF
cat > "$source/src/main/AndroidManifest.xml" <<'EOF'
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application android:label="@string/restored_label">
        <activity android:name=".RestoredActivity" android:exported="false" />
    </application>
</manifest>
EOF
cat > "$source/src/main/res/values/strings.xml" <<'EOF'
<resources><string name="restored_label">Restored project fixture</string></resources>
EOF
cat > "$source/src/main/java/org/kopa/transfer/fixture/RestoredActivity.java" <<'EOF'
package org.kopa.transfer.fixture;
public final class RestoredActivity extends android.app.Activity {
    public CharSequence restoredTitle() {
        return getString(R.string.restored_label);
    }
}
EOF
cat > "$work/RestoreFixture.java" <<'EOF'
import com.oryn.terminal.workspace.KopaProjectBackup;
import java.nio.file.Files;
import java.nio.file.Path;

public final class RestoreFixture {
    public static void main(String[] args) throws Exception {
        Path work = Path.of(args[0]);
        Path archive = work.resolve("transferred-project.kopa");
        Path cache = work.resolve("private/cache");
        try (var output = Files.newOutputStream(archive)) {
            var out = KopaProjectBackup.exportProject(work.resolve("home"), "Demo", cache, output);
            if (out.files.size() != 6 || out.skippedEntries != 0) throw new AssertionError("Wrong archive scope");
        }
        KopaProjectBackup.Preview reviewed;
        try (var input = Files.newInputStream(archive)) {
            reviewed = KopaProjectBackup.preview(input);
        }
        try (var input = Files.newInputStream(archive)) {
            KopaProjectBackup.restore(input, reviewed, cache, work.resolve("private/restores"), "Demo");
        }
    }
}
EOF
javac --release 17 -d "$work/classes" \
  "$root/app/src/main/java/com/oryn/terminal/workspace/KopaProjectBackup.java" "$work/RestoreFixture.java"
java -cp "$work/classes" RestoreFixture "$work"
restored="$work/private/restores/Demo"
diff -r -- "$source" "$restored"
[[ ! -e "$restored/build" && ! -e "$source/build" ]]
export ANDROID_USER_HOME="$work/android-user"
mkdir -p "$ANDROID_USER_HOME"
"${GRADLE_BIN:-gradle}" -p "$restored" --offline --no-daemon :assembleDebug
apk="$restored/build/outputs/apk/debug/Demo-debug.apk"
if [[ ! -s "$apk" ]]; then apk="$restored/build/outputs/apk/debug/KopaTransferFixture-debug.apk"; fi
test -s "$apk"
aapt="$ANDROID_HOME/build-tools/${KOPA_FIXTURE_BUILD_TOOLS:-36.0.0}/aapt"
"$aapt" dump badging "$apk" > "$work/apk.badging"
grep -F "package: name='org.kopa.transfer.fixture'" "$work/apk.badging"
grep -F "application-label:'Restored project fixture'" "$work/apk.badging"
[[ ! -e "$source/build" ]]
