#!/bin/bash
# Prints class signatures, and the instructions of single methods as "Class#method".
jar=$(find ~/.gradle .gradle build -name '*.jar' 2>/dev/null | grep -i minecraft | grep -iE 'client|merged|minecraft-' | xargs ls -S | head -1)
echo "JAR $jar"
find ~/.gradle .gradle -name '*.jar' | grep -i minecraft | head -20
unzip -l "$jar" | awk '{print $4}' | grep '\.class$' | grep -v '\$[0-9]*\.class$' > /tmp/classes
grep -E 'client/renderer/(entity|item|feature|state|Submit|Item|Screen|Level|Game)|client/(Camera|Options)|client/gui/(Gui|Hud)|client/particle/' /tmp/classes | sed 's/.class$//' | grep -vE 'layers/|/[A-Z][a-z]+Renderer$' > /tmp/list
echo "=== NAMES"; cat /tmp/list
while read -r c; do
  [ -z "$c" ] && continue
  case "$c" in
    *#*) k=${c%%#*}; m=${c##*#}
      f=$(grep -E "(^|/)$k\.class$" /tmp/classes | head -1); echo "=== CODE $f#$m"
      javap -p -c -cp "$jar" "$(echo "${f%.class}" | tr / .)" | awk -v m="$m" '/^  [a-z].*\(.*\).*;$/ {on = ($0 ~ ("[ .]" m "\\("))} /^  static \{\}/ {on=0} on' | sed -E 's/^ +([0-9]+: [a-z_0-9]+) +(#[0-9]+)?(, +[0-9]+)? */ \1 /; s/\/\/ //' ;;
    *) f=$(grep -E "(^|/)$c\.class$" /tmp/classes | head -1); echo "=== SIGN $f"
      javap -p -cp "$jar" "$(echo "${f%.class}" | tr / .)" | grep -v '^Compiled' ;;
  esac
done < probe/want
