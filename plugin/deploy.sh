#!/usr/bin/env bash
# Build the plugin and install/upgrade it on a SageTV test server via SSH + the sagex API.
#   SAGE_SSH=root@host SAGE_SERVER_DIR=/mnt/user/sagetest/appdata/sagetv-test/server \
#   SAGE_API=http://host:8180/sagex/api SAGE_API_AUTH=user:pass ./deploy.sh
# Requires JDK 11-17 (JAVA_HOME) and lib/Sage.jar. Bumps nothing: set version in build.gradle.
set -euo pipefail
cd "$(dirname "$0")"
: "${SAGE_SSH:?set SAGE_SSH=user@host}"
: "${SAGE_SERVER_DIR:?set SAGE_SERVER_DIR=/path/to/sagetv/server}"
: "${SAGE_API:?set SAGE_API=http://host:port/sagex/api}"
: "${SAGE_API_AUTH:?set SAGE_API_AUTH=user:pass}"

rm -rf build/dist
./gradlew --no-daemon -q test manifest
zip=build/dist/$(grep -o 'librarian-[0-9.]*\.zip' build/dist/librarian-dev.xml | head -1)
ssh "$SAGE_SSH" "mkdir -p '$SAGE_SERVER_DIR/SageTVPluginsDev.d/packages'"
scp -q "$zip" "$SAGE_SSH:$SAGE_SERVER_DIR/SageTVPluginsDev.d/packages/"
scp -q build/dist/librarian-dev.xml "$SAGE_SSH:$SAGE_SERVER_DIR/SageTVPluginsDev.d/librarian-dev.xml"
ssh "$SAGE_SSH" "chown -R --reference='$SAGE_SERVER_DIR/Sage.properties' '$SAGE_SERVER_DIR/SageTVPluginsDev.d'"

api() { curl -s -u "$SAGE_API_AUTH" "$SAGE_API?c=EvaluateExpression&1=$1"; }
api "RefreshAvailablePlugins()" >/dev/null
sleep 3
echo "available: $(api 'GetPluginVersion(GetAvailablePluginForID(%22librarian%22))' | grep -o 'CDATA\[[^]]*' | cut -c7-)"
echo "install:   $(api 'InstallPlugin(GetAvailablePluginForID(%22librarian%22))' | grep -o 'CDATA\[[^]]*' | cut -c7-)"
sleep 5
ssh "$SAGE_SSH" "grep -h '\[Librarian\]' '$SAGE_SERVER_DIR/sagetv_0.txt' | tail -5 | cut -c1-200"
