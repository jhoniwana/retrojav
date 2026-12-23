#!/bin/bash
# Build a J2ME game into a single self-contained HTML.
#  1. patch game bytecode for web (resource/property hooks, field renames)
#  2. compile MIDP shim with ECJ
#  3. TeaVM generates game.js
#  4. assemble final HTML
#
# Required env vars:
#   GAME_SRC   extracted game directory (classes + resources)
#   OUT_HTML   output HTML path
# Optional:
#   GAME_NAME  display name (default: J2ME Game)
#   GAME_TITLE HTML title (default: GAME_NAME)
#   MANIFEST   path to MANIFEST.MF (used to generate Cfg.java)
#   MIDLET_CLASS  MIDlet class name (auto-detected from manifest MIDlet-1)
#   SCREEN_W / SCREEN_H  canvas size (default 240x320)
#   MVN / JRE / ECJ / ASM tool paths
set -e
HERE="$(cd "$(dirname "$0")" && pwd)"
MVN="${MVN:-mvn}"
JRE="${JRE:-${JAVA_HOME:-$(dirname "$(dirname "$(readlink -f "$(command -v java)")")")}}"
ECJ="${ECJ:-$HERE/libs/ecj.jar}"
ASM="${ASM:-$HERE/libs/asm.jar}"
TEAVM_VERSION="${TEAVM_VERSION:-0.17.1}"
GAME_NAME="${GAME_NAME:-J2ME Game}"
GAME_TITLE="${GAME_TITLE:-$GAME_NAME}"
SCREEN_W="${SCREEN_W:-240}"
SCREEN_H="${SCREEN_H:-320}"

if [ -z "${GAME_SRC:-}" ] || [ -z "${OUT_HTML:-}" ]; then
  echo "Usage: GAME_SRC=/path/to/extracted-jar OUT_HTML=/path/out.html $0" >&2
  exit 2
fi

cd "$HERE"
rm -rf build/gameclasses build/shim-classes build/game-src build/patcher-classes target teavm-out build/generated
mkdir -p build/gameclasses build/shim-classes target/classes libs build/generated/collider/web

# dependencies
if [ ! -f "$ECJ" ]; then
  echo "[build] downloading ECJ..."
  curl -fsSL -o "$ECJ" "https://repo1.maven.org/maven2/org/eclipse/jdt/ecj/3.26.0/ecj-3.26.0.jar"
fi
if [ ! -f "$ASM" ]; then
  echo "[build] downloading ASM..."
  curl -fsSL -o "$ASM" "https://repo1.maven.org/maven2/org/ow2/asm/asm/9.7.1/asm-9.7.1.jar"
fi

JSO="$HERE/libs/teavm-jso.jar"
JSO_APIS="$HERE/libs/teavm-jso-apis.jar"
if [ ! -f "$JSO" ]; then
  curl -fsSL -o "$JSO" "https://repo1.maven.org/maven2/org/teavm/teavm-jso/$TEAVM_VERSION/teavm-jso-$TEAVM_VERSION.jar"
fi
if [ ! -f "$JSO_APIS" ]; then
  curl -fsSL -o "$JSO_APIS" "https://repo1.maven.org/maven2/org/teavm/teavm-jso-apis/$TEAVM_VERSION/teavm-jso-apis-$TEAVM_VERSION.jar" || true
fi

echo "[build] 1/5 preparing patched game source..."
rm -rf build/game-src
cp -r "$GAME_SRC" build/game-src
mkdir -p build/patcher-classes
java -jar "$ECJ" -encoding UTF-8 -source 11 -target 11 -nowarn -cp "$ASM" \
  -d build/patcher-classes \
  patcher/src/collider/patch/PatchGame.java patcher/src/collider/patch/FixHands.java
# FixHands is harmless for non-Collider games (only acts on matching patterns)
# FixHands only applies to Collider 4D; skip it for other games
if [ -f "$HERE/build/game-src/interface/h_title.png" ]; then
  java -cp build/patcher-classes:"$ASM" collider.patch.FixHands "$HERE/build/game-src" || true
fi
java -cp build/patcher-classes:"$ASM" collider.patch.PatchGame "$HERE/build/game-src" "$HERE/build/gameclasses"

echo "[build] 2/5 generating config..."
MANIFEST_ARG="${MANIFEST:-$GAME_SRC/META-INF/MANIFEST.MF}"
python3 - "$MANIFEST_ARG" "$HERE/build/generated/collider/web/Cfg.java" "$GAME_NAME" <<'PY'
import os,sys
manifest_path,out_path,game_name=sys.argv[1],sys.argv[2],sys.argv[3]
props={}
if os.path.exists(manifest_path):
    curk=None; curv=''
    for raw in open(manifest_path,'rb').read().decode('latin1','ignore').replace('\r\n','\n').replace('\r','\n').split('\n'):
        if not raw:
            if curk: props[curk]=curv
            curk=None; curv=''; continue
        if raw.startswith(' '):
            curv += raw[1:]; continue
        if curk: props[curk]=curv
        if ':' in raw:
            k,v = raw.split(':',1)
            curk=k.strip(); curv=v.lstrip()
    if curk: props[curk]=curv
props.setdefault('MIDlet-Name', game_name)
props.setdefault('MIDlet-1', f"{game_name}, /icon.png, GameMIDlet")
os.makedirs(os.path.dirname(out_path), exist_ok=True)
def esc(s): return s.replace('\\','\\\\').replace('"','\\"').replace('\n','\\n').replace('\r','\\r')
with open(out_path,'w') as f:
    f.write('package collider.web;\nimport java.util.HashMap;import java.util.Map;\npublic final class Cfg{private static final Map<String,String> MANIFEST=new HashMap<>();static{\n')
    for k,v in props.items():
        if k: f.write(f'MANIFEST.put("{esc(k)}","{esc(v)}");\n')
    f.write('}\nprivate Cfg(){}\n')
    f.write('public static String getAppProperty(String key){ if(key==null) return null; String v=MANIFEST.get(key); if(v!=null) return v; for(Map.Entry<String,String> e:MANIFEST.entrySet()){ if(e.getKey().equalsIgnoreCase(key)) return e.getValue(); } return null; }\n')
    f.write('public static String getScreenWidth(){ return "' + os.environ.get("SCREEN_W","240") + '"; }\n')
    f.write('public static String getScreenHeight(){ return "' + os.environ.get("SCREEN_H","320") + '"; }\n')
    f.write('}\n')
print('[cfg] properties:', len(props))
PY

# detect MIDlet class
MIDLET_CLASS="${MIDLET_CLASS:-}"
if [ -z "$MIDLET_CLASS" ] && [ -f "$MANIFEST_ARG" ]; then
  MIDLET_CLASS=$(python3 - "$MANIFEST_ARG" <<'PY'
import sys,os
p=sys.argv[1]
if not os.path.exists(p): sys.exit(0)
curk=None;curv=''
props={}
for raw in open(p,'rb').read().decode('latin1','ignore').replace('\r\n','\n').replace('\r','\n').split('\n'):
    if not raw:
        if curk: props[curk]=curv
        curk=None;curv=''; continue
    if raw.startswith(' '): curv+=raw[1:]; continue
    if curk: props[curk]=curv
    if ':' in raw:
        k,v=raw.split(':',1); curk=k.strip(); curv=v.lstrip()
if curk: props[curk]=curv
m1=props.get('MIDlet-1','')
parts=[x.strip() for x in m1.split(',')]
if len(parts)>=3: print(parts[2])
PY
)
fi
MIDLET_CLASS="${MIDLET_CLASS:-GameMIDlet}"
echo "[build] MIDlet class: $MIDLET_CLASS"

# generate Main.java wrapper
cat > "$HERE/build/generated/RetroJavLauncher.java" <<JAVA
import collider.web.Canvas2D;
import collider.web.EventPump;
import collider.web.Lifecycle;
import javax.microedition.lcdui.Display;
import javax.microedition.midlet.MIDlet;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

public final class RetroJavLauncher {
    @JSFunctor public interface TickFn extends JSObject { void call(); }
    @JSFunctor public interface KeyFn extends JSObject { void call(int code, boolean pressed); }
    @JSFunctor public interface KeyRepFn extends JSObject { void call(int code); }
    @JSFunctor public interface CharFn extends JSObject { void call(int ch); }
    @JSFunctor public interface PointerFn extends JSObject { void call(int x, int y, int kind); }
    @JSFunctor public interface VisibleFn extends JSObject { void call(int visible); }
    private RetroJavLauncher() {}
    public static void main(String[] args) {
        Canvas2D.log("starting midlet ${MIDLET_CLASS}");
        setTick(RetroJavLauncher::onTick); setKey(RetroJavLauncher::onKey); setKeyRep(RetroJavLauncher::onKeyRep);
        setChar(RetroJavLauncher::onChar); setPointer(RetroJavLauncher::onPointer); setVisible(RetroJavLauncher::onVisible);
        try {
            MIDlet midlet = new ${MIDLET_CLASS}();
            EventPump.INSTANCE.post(() -> {
                try { Canvas2D.log("startApp"); midlet.portStartApp(); }
                catch (Throwable t) { Canvas2D.error("startApp failed: " + t); bootFail("startApp: " + t); }
            });
        } catch (Throwable t) { throw t instanceof RuntimeException ? (RuntimeException) t : new RuntimeException(t); }
        while (!Lifecycle.isDestroyed()) { Lifecycle.waitForDestroy(60000); }
        Canvas2D.log("midlet finished");
    }
    private static void onTick() { try { Display.renderIfDirty(); } catch (Throwable t) { Canvas2D.error("render: " + t); } }
    private static void onKey(int code, boolean pressed) { try { Display.deliverKey(code, pressed); } catch (Throwable t) { Canvas2D.error("key: " + t); } }
    private static void onKeyRep(int code) { try { Display.deliverKeyRepeated(code); } catch (Throwable t) { Canvas2D.error("keyRep: " + t); } }
    private static void onChar(int ch) { try { Display.deliverTypedChar((char) ch); } catch (Throwable t) { Canvas2D.error("char: " + t); } }
    private static void onPointer(int x, int y, int kind) { try { Display.deliverPointer(x, y, kind); } catch (Throwable t) { Canvas2D.error("pointer: " + t); } }
    private static void onVisible(int visible) { try { Display.notifyVisibility(visible != 0); } catch (Throwable t) { Canvas2D.error("visible: " + t); } }
    @JSBody(params = "fn", script = "C4DJ.setTick(fn);") static native void setTick(TickFn fn);
    @JSBody(params = "fn", script = "C4DJ.setKey(fn);") static native void setKey(KeyFn fn);
    @JSBody(params = "fn", script = "C4DJ.setKeyRep(fn);") static native void setKeyRep(KeyRepFn fn);
    @JSBody(params = "fn", script = "C4DJ.setChar(fn);") static native void setChar(CharFn fn);
    @JSBody(params = "fn", script = "C4DJ.setPointer(fn);") static native void setPointer(PointerFn fn);
    @JSBody(params = "fn", script = "C4DJ.setVisible(fn);") static native void setVisible(VisibleFn fn);
    @JSBody(params = "msg", script = "C4DJ.bootFail(msg);") static native void bootFail(String msg);
}
JAVA

echo "[build] 2b/5 generating API stubs for missing vendor/MIDP classes..."
rm -rf build/generated-stubs
mkdir -p build/generated-stubs
python3 gen_stubs.py build/gameclasses build/generated-stubs --shim-src shim/src || true

echo "[build] 3/5 compiling MIDP shim (ECJ)..."
find shim/src build/generated-stubs -name '*.java' ! -path '*/collider/web/Cfg.java' ! -path '*/Main.java' ! -path '*/RetroJavLauncher.java' > build/shim-sources.txt
echo "$HERE/build/generated/collider/web/Cfg.java" >> build/shim-sources.txt
echo "$HERE/build/generated/RetroJavLauncher.java" >> build/shim-sources.txt
CP="$HERE/build/gameclasses:$JSO"
[ -f "$JSO_APIS" ] && CP="$CP:$JSO_APIS"
java -jar "$ECJ" -encoding UTF-8 -source 11 -target 11 -nowarn \
  -cp "$CP" -d build/shim-classes @build/shim-sources.txt

echo "[build] 4/5 TeaVM -> game.js..."
cp -r build/shim-classes/* target/classes/
cp -r build/gameclasses/* target/classes/
export GAME_NAME GAME_TITLE SCREEN_W SCREEN_H OUT_HTML GAME_SRC
JAVA_HOME="$JRE" "$MVN" -q -f pom.xml org.teavm:teavm-maven-plugin:${TEAVM_VERSION}:compile || \
JAVA_HOME="$JRE" "$MVN" -q -f pom.xml teavm:compile
ls -la teavm-out/

echo "[build] 5/5 assembling HTML..."
python3 assemble.py
