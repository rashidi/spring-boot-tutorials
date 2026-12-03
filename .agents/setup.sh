#!/usr/bin/env bash
set -euo pipefail

find_jdk25_home() {
  local dir
  shopt -s nullglob
  for dir in /usr/lib/jvm/java-25-openjdk-*; do
    if [ -x "$dir/bin/javac" ]; then
      shopt -u nullglob
      printf '%s\n' "$dir"
      return 0
    fi
  done
  shopt -u nullglob
  return 1
}

JAVA25_HOME="$(find_jdk25_home || true)"
if [ -z "$JAVA25_HOME" ]; then
  sudo apt-get update
  sudo DEBIAN_FRONTEND=noninteractive apt-get install -y openjdk-25-jdk
  JAVA25_HOME="$(find_jdk25_home || true)"
fi

if [ -z "$JAVA25_HOME" ] || [ ! -x "$JAVA25_HOME/bin/javac" ]; then
  echo "Failed to locate OpenJDK 25 JDK installation under /usr/lib/jvm" >&2
  exit 1
fi

export JAVA_HOME="$JAVA25_HOME"
export PATH="$JAVA_HOME/bin:$PATH"

touch "$HOME/.bashrc"
sed -i '/case \$- in/,/esac/d' "$HOME/.bashrc" 2>/dev/null || true
grep -qxF "export JAVA_HOME=\"$JAVA25_HOME\"" "$HOME/.bashrc" || echo "export JAVA_HOME=\"$JAVA25_HOME\"" >> "$HOME/.bashrc"
grep -qxF 'export PATH="$JAVA_HOME/bin:$PATH"' "$HOME/.bashrc" || echo 'export PATH="$JAVA_HOME/bin:$PATH"' >> "$HOME/.bashrc"

mkdir -p "$HOME/.gradle/init.d"
cat <<'EOF' > "$HOME/.gradle/init.d/maven-central-mirror.gradle.kts"
import org.gradle.api.artifacts.dsl.RepositoryHandler
import org.gradle.api.artifacts.repositories.MavenArtifactRepository
import java.net.URI

val mirrorUrl = URI("https://maven-central.storage-download.googleapis.com/maven2")

fun RepositoryHandler.rewriteMavenCentral() {
    all {
        if (this is MavenArtifactRepository) {
            val host = url?.host?.lowercase()
            if (host == "repo.maven.apache.org" || host == "repo1.maven.org") {
                url = mirrorUrl
            }
        }
    }
}

fun RepositoryHandler.prependMirrorBeforePluginPortal() {
    val hasPluginPortal = any {
        it is MavenArtifactRepository && it.url?.host?.lowercase() == "plugins.gradle.org"
    }
    if (hasPluginPortal) {
        val mirror = maven {
            name = "GoogleMavenCentralMirror"
            url = mirrorUrl
        }
        remove(mirror)
        addFirst(mirror)
    }
}

gradle.settingsEvaluated {
    pluginManagement.repositories.apply {
        rewriteMavenCentral()
        if (isEmpty()) {
            maven {
                name = "GoogleMavenCentralMirror"
                url = mirrorUrl
            }
            gradlePluginPortal()
        } else {
            prependMirrorBeforePluginPortal()
        }
    }
    dependencyResolutionManagement.repositories.rewriteMavenCentral()
}

gradle.beforeProject {
    buildscript.repositories.rewriteMavenCentral()
    repositories.rewriteMavenCentral()
}

gradle.afterProject {
    buildscript.repositories.prependMirrorBeforePluginPortal()
    repositories.prependMirrorBeforePluginPortal()
}
EOF

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
"$REPO_ROOT/gradlew" --version
