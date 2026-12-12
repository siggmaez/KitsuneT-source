#!/bin/sh
# KitsuStore's release: built by Gradle, shrunk, then signed with the store's
# own key. Until 2.0 it was signed with uber-apk-signer's public debug key, the
# one anybody can sign anything with; phone makers' scanners know it from
# malware and refused the store as a virus. Since 2.1 the store is
# cat.narezany.store with a key of its own (keys/, kept out of git, a copy on
# the Prague server in /root/keys/kitsustore).
set -e
here=$(cd "$(dirname "$0")" && pwd)
: "${JAVA_HOME:=$HOME/.zcode/android-build/jdk-17.0.20.1+1}"
export JAVA_HOME
gradle=${GRADLE:-$(ls -d "$HOME"/.gradle/wrapper/dists/gradle-8.11.1-bin/*/gradle-8.11.1/bin/gradle | head -1)}
cd "$here"
"$gradle" -q :app:assembleRelease
out="$here/../build"
mkdir -p "$out"
version=$(grep -o 'versionName = "[^"]*"' app/build.gradle.kts | cut -d'"' -f2)
cp app/build/outputs/apk/release/app-release-unsigned.apk "$out/kitsustore-$version.apk"
keys="$here/../keys"
pass=$(cat "$keys/store.pass")
java -jar "${SIGNER:-$HOME/MargyT/tools/uber-apk-signer.jar}" -a "$out/kitsustore-$version.apk" --allowResign --overwrite \
    --ks "$keys/store.jks" --ksAlias store --ksPass "$pass" --ksKeyPass "$pass" > /dev/null
echo "$out/kitsustore-$version.apk"
