sudo apt-get update -qq
sudo apt-get install -y -qq libgl1-mesa-dri libglx-mesa0 libegl1 libegl-mesa0 >/dev/null
mkdir -p shots/full
# only the dungeon test while iterating
python3 -c "import json;p='blackhole/src/gametest/resources/fabric.mod.json';d=json.load(open(p));d['entrypoints']['fabric-client-gametest']=['dev.linkersee.blackhole.test.GearTest'];json.dump(d,open(p,'w'))"
mkdir -p extra
fetch() {
  url=$(curl -sfG "https://api.modrinth.com/v2/project/$1/version" | python3 -c 'import json,sys
for v in json.load(sys.stdin):
    if v["version_number"]==sys.argv[1] and "fabric" in v["loaders"] and "26.3" in v["game_versions"]:
        print(v["files"][0]["url"]); break' "$2")
  (cd extra && curl -sfLO "$url")
}
fetch sodium "mc26.3-0.9.4-fabric"; fetch modernfix-mvus "5.27.21-build.2"; fetch modmenu "21.0.3"
latest() {
  url=$(curl -sfG "https://api.modrinth.com/v2/project/$1/version" | python3 -c 'import json,sys
for v in json.load(sys.stdin):
    if "fabric" in v["loaders"] and "26.3" in v["game_versions"]:
        print(v["files"][0]["url"]); break')
  [ -n "$url" ] && (cd extra && curl -sfLO "$url")
}
for m in iris lithium ferrite-core entityculling immediatelyfast zoomify fabric-language-kotlin yacl not-enough-animations appleskin first-person-model 3dskinlayers; do latest $m; done
./gradlew --no-daemon :undertow:build -x test >/dev/null 2>&1; cp undertow/build/libs/undertow-*.jar extra/
ls extra > shots/full/mods.txt
export JAVA_TOOL_OPTIONS="-Dfabric.addMods=$PWD/extra"
export SDL_VIDEO_FORCE_EGL=1 ALSOFT_DRIVERS=null
timeout 1200 xvfb-run -a -s "-screen 0 1280x720x24 +extension GLX" ./gradlew --no-daemon :blackhole:runClientGameTest > full.log 2>&1
echo "exit $?" >> full.log
grep -E '\.java:[0-9]+: (error|warning)|symbol:|location:|error:|AssertionError|LabTest|What went wrong|Caused by|Exception|missing|Missing|Unable to|Couldn|Failed|exit |SIG' full.log | head -150 > shots/full/log.txt
tail -30 full.log >> shots/full/log.txt
cp blackhole/build/run/clientGameTest/screenshots/*.png shots/full/ 2>/dev/null
exit 0
