#!/bin/sh
# Prints the text of the GitHub release for one version: its part of CHANGELOG.md and how to install it.
# Usage: .github/release-notes.sh [version], which is the one in gradle.properties when left out.
set -eu
cd "$(dirname "$0")/.."
value() { sed -n "s/^$1=//p" gradle.properties | tr -d '\r'; }
version="${1:-$(value version)}"
notes="$(awk -v head="## $version" '{ sub(/\r$/, "") } $0 == head { on = 1; next } /^## / { on = 0 } on' CHANGELOG.md)"
if ! printf '%s\n' "$notes" | grep -q '^- '; then
	echo "CHANGELOG.md says nothing about $version. Add a part that starts with: ## $version" >&2
	exit 1
fi
cat <<END
$(printf '%s\n' "$notes" | sed '/./,$!d')

### Install

1. You need Minecraft $(value minecraft_version) with [Fabric Loader](https://fabricmc.net/use/installer/) $(value loader_version) or newer and [Fabric API](https://modrinth.com/mod/fabric-api).
2. Download \`skymochi-$version.jar\` below.
3. Put it in your \`mods\` folder and remove any older SkyMochi or Loadout Swapper from it.
END
