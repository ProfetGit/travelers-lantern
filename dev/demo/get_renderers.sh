#!/bin/sh
# The Sodium and Embeddium jars the "embeddium", "sodium" and "sodium_neoforge" test addons load (not shipped, not
# committed): one per family of light pipeline the mod hooks, on the versions Sodium's 26.x test addons don't cover.
set -e
dir="$(dirname "$0")/.work/renderers"
mkdir -p "$dir"
base=https://api.modrinth.com/maven/maven/modrinth
for v in embeddium:0.3.31+mc1.20.1:embeddium-0.3.31+mc1.20.1 embeddium:1.0.15+mc1.21.1:embeddium-1.0.15+mc1.21.1 \
    sodium:mc1.20.1-0.5.13-fabric:sodium-fabric-0.5.13+mc1.20.1 sodium:mc1.21.1-0.8.13-fabric:sodium-fabric-0.8.13+mc1.21.1 \
    sodium:mc1.21.11-0.8.14-fabric:sodium-fabric-0.8.14+mc1.21.11 sodium:mc1.21.1-0.8.13-neoforge:sodium-neoforge-0.8.13+mc1.21.1; do
    project="${v%%:*}"
    rest="${v#*:}"
    version="${rest%%:*}"
    file="$dir/${rest#*:}.jar"
    [ -f "$file" ] || curl -fsSL -o "$file" "$base/$project/$version/$project-$version.jar"
done
ls "$dir"
