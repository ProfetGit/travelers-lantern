#!/bin/sh
# The Curios jars the "curios" test addon and mp cases load (not shipped, not committed). 1.21.1 stays on 9.5.1:
# 9.6 needs NeoForge 21.1.265 and the test loader is 21.1.252.
set -e
dir="$(dirname "$0")/.work/curios"
mkdir -p "$dir"
base=https://maven.theillusivec4.top/top/theillusivec4/curios
for v in neoforge:17.0.2+26.3 neoforge:16.0.0+26.2 neoforge:15.0.0+26.1.2 neoforge:14.0.0+1.21.11 neoforge:9.5.1+1.21.1 forge:5.14.1+1.20.1; do
    name="curios-${v%%:*}"
    version="${v#*:}"
    [ -f "$dir/$name-$version.jar" ] || curl -fsS -o "$dir/$name-$version.jar" "$base/$name/$version/$name-$version.jar"
done
ls "$dir"
