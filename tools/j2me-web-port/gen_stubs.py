#!/usr/bin/env python3
"""Generate Java stub classes for missing vendor / MIDP APIs referenced by a game.

Scans compiled game classes (constant pool + bytecode references), compares
against shim classes and JDK packages, and writes minimal Java stubs into an
output directory so TeaVM can link the game. Stubs return zero/null and do
nothing; known APIs (Nokia UI, Sprint media/license, etc.) can be backed by real
implementations in shim/src instead.

Usage: gen_stubs.py <gameclasses_dir> <out_dir> [--shim-src shim/src]
"""
import argparse
import os
import struct
import sys
from pathlib import Path

# JVM opcodes that reference a constant pool entry
CP_REF_OPS = {
    178: ("field", True), 179: ("field", True), 180: ("field", False), 181: ("field", False),
    182: ("method", False), 183: ("method", False), 184: ("method", True),
    185: ("imethod", False), 186: ("indy", None),
}
OPCODE_LEN = [1] * 256
for op, n in {
    16: 2, 17: 3, 18: 2, 19: 3, 20: 3,
    21: 2, 22: 2, 23: 2, 24: 2, 25: 2,
    54: 2, 55: 2, 56: 2, 57: 2, 58: 2,
    132: 3, 169: 2, 188: 2, 189: 3, 192: 3, 193: 3, 197: 4, 198: 3, 199: 3,
    153: 3, 154: 3, 155: 3, 156: 3, 157: 3, 158: 3, 159: 3, 160: 3, 161: 3,
    162: 3, 163: 3, 164: 3, 165: 3, 166: 3, 167: 3, 168: 3,
    170: 1, 171: 1, 196: 1, 200: 5, 201: 5,
    178: 3, 179: 3, 180: 3, 181: 3, 182: 3, 183: 3, 184: 3, 185: 5, 186: 5,
    187: 3, 191: 1, 194: 1, 195: 1, 187: 3, 189: 3, 197: 4,
}.items():
    OPCODE_LEN[op] = n

# packages provided by TeaVM/JDK or handled separately; never stub these
SKIP_PREFIXES = (
    "java/", "jdk/", "sun/", "org/teavm/", "org/objectweb/",
)


class ClassFile:
    def __init__(self, path: Path):
        self.path = path
        self.b = path.read_bytes()
        self.pos = 0
        self._parse()

    def u1(self):
        v = self.b[self.pos]; self.pos += 1; return v

    def u2(self):
        v = struct.unpack_from(">H", self.b, self.pos)[0]; self.pos += 2; return v

    def u4(self):
        v = struct.unpack_from(">I", self.b, self.pos)[0]; self.pos += 4; return v

    def _parse(self):
        b = self.b
        if len(b) < 10 or struct.unpack_from(">I", b, 0)[0] != 0xCAFEBABE:
            raise ValueError("not a class file")
        self.pos = 8
        cp_count = self.u2()
        self.cp = [None] * cp_count
        i = 1
        while i < cp_count:
            tag = self.u1()
            if tag == 1:
                ln = self.u2()
                self.cp[i] = (1, b[self.pos:self.pos + ln].decode("utf-8", "replace"))
                self.pos += ln
            elif tag in (3, 4):
                self.cp[i] = (tag, b[self.pos:self.pos + 4]); self.pos += 4
            elif tag in (5, 6):
                self.cp[i] = (tag, b[self.pos:self.pos + 8]); self.pos += 8; i += 1
            elif tag in (7, 8, 16, 19, 20):
                self.cp[i] = (tag, self.u2())
            elif tag in (9, 10, 11, 12, 17, 18):
                self.cp[i] = (tag, self.u2(), self.u2())
            elif tag == 15:
                self.cp[i] = (tag, self.u1(), self.u2())
            else:
                raise ValueError(f"bad cp tag {tag}")
            i += 1
        self.access = self.u2()
        self.this_idx = self.u2()
        self.super_idx = self.u2()
        self.this_name = self.class_name(self.this_idx)
        self.super_name = self.class_name(self.super_idx) if self.super_idx else None
        ni = self.u2()
        self.interfaces = [self.class_name(self.u2()) for _ in range(ni)]
        # fields
        for _ in range(self.u2()):
            self.u2(); self.u2(); self.u2()
            self._skip_attrs()
        # methods
        self.refs = []  # (kind, owner, name, desc, is_static, is_interface)
        n_methods = self.u2()
        for _ in range(n_methods):
            self.u2(); self.u2(); self.u2()
            self._parse_method_attrs()
        self._skip_attrs()

    def utf8(self, idx):
        e = self.cp[idx]
        return e[1] if e and e[0] == 1 else ""

    def class_name(self, idx):
        if not idx:
            return None
        e = self.cp[idx]
        return self.utf8(e[1]) if e and e[0] == 7 else None

    def _skip_attrs(self):
        n = self.u2()
        for _ in range(n):
            self.u2(); ln = self.u4(); self.pos += ln

    def _parse_method_attrs(self):
        n = self.u2()
        code = None
        for _ in range(n):
            name = self.utf8(self.u2())
            ln = self.u4()
            end = self.pos + ln
            if name == "Code":
                self.u2(); self.u2()
                clen = self.u4()
                code = self.b[self.pos:self.pos + clen]
            self.pos = end
        if code:
            self._scan_code(code)

    def _scan_code(self, code):
        pc = 0
        n = len(code)
        while pc < n:
            op = code[pc]
            if op in CP_REF_OPS and pc + 2 < n:
                idx = (code[pc + 1] << 8) | code[pc + 2]
                kind, stat = CP_REF_OPS[op]
                if kind in ("field", "method", "imethod") and idx < len(self.cp):
                    e = self.cp[idx]
                    if e and e[0] in (9, 10, 11):
                        owner = self.class_name(e[1])
                        nat = self.cp[e[2]]
                        if nat and nat[0] == 12:
                            mname = self.utf8(nat[1])
                            mdesc = self.utf8(nat[2])
                            self.refs.append((kind, owner, mname, mdesc,
                                              bool(stat), kind == "imethod"))
            if op == 170:  # tableswitch
                pad = (4 - ((pc + 1) % 4)) % 4
                p = pc + 1 + pad
                if p + 12 > n:
                    break
                lo = struct.unpack_from(">i", code, p + 4)[0]
                hi = struct.unpack_from(">i", code, p + 8)[0]
                pc = p + 12 + (hi - lo + 1) * 4
                continue
            if op == 171:  # lookupswitch
                pad = (4 - ((pc + 1) % 4)) % 4
                p = pc + 1 + pad
                if p + 8 > n:
                    break
                npairs = struct.unpack_from(">i", code, p + 4)[0]
                pc = p + 8 + npairs * 8
                continue
            if op == 196:  # wide
                nxt = code[pc + 1] if pc + 1 < n else 0
                pc += 6 if nxt == 132 else 4
                continue
            step = OPCODE_LEN[op] if op < len(OPCODE_LEN) else 1
            pc += max(1, step)


class RefInfo:
    def __init__(self):
        self.owners = {}  # owner -> {methods:set((name,desc,static,iface)), fields:set((name,desc,static)), is_interface, supers:set(), implemented_by_game:set()}
        self.class_refs = set()  # all class names referenced anywhere
        self.game_classes = set()


def scan_class(cf: ClassFile, info: RefInfo):
    info.game_classes.add(cf.this_name)
    # header: super / interfaces relationships from game classes
    if cf.super_name and not cf.super_name.startswith(("java/",)):
        o = info.owners.setdefault(cf.super_name, {})
        o.setdefault("subclasses", set()).add(cf.this_name)
    for itf in cf.interfaces:
        if not itf.startswith(("java/",)):
            o = info.owners.setdefault(itf, {})
            o.setdefault("implemented_by_game", set()).add(cf.this_name)
    # constant pool class refs + member refs
    for e in cf.cp:
        if not e:
            continue
        if e[0] == 7:
            name = cf.utf8(e[1])
            if name:
                info.class_refs.add(name)
    for (kind, owner, mname, mdesc, is_static, is_iface) in cf.refs:
        if not owner:
            continue
        info.class_refs.add(owner)
        o = info.owners.setdefault(owner, {})
        if kind == "field":
            o.setdefault("fields", set()).add((mname, mdesc, is_static))
        else:
            o.setdefault("methods", set()).add((mname, mdesc, is_static, is_iface))
            if is_iface:
                o["force_iface"] = True


def shim_classes(shim_src: Path):
    names = set()
    import re
    if not shim_src.is_dir():
        return names
    for p in shim_src.rglob("*.java"):
        txt = p.read_text(encoding="utf-8", errors="ignore")
        pm = re.search(r"^\s*package\s+([\w.]+)\s*;", txt, re.M)
        if not pm:
            continue
        pkg = pm.group(1).replace(".", "/")
        for m in re.finditer(r"\b(?:class|interface|enum)\s+([A-Za-z_$][\w$]*)", txt):
            names.add(pkg + "/" + m.group(1))
    return names


def parse_descriptor_params(desc):
    # desc like (I[BLjava/lang/String;)V -> list of Java type strings + return type
    i = 1
    vals = []
    while i < len(desc) and desc[i] != ")":
        t, i = desc_to_type(desc, i)
        vals.append(t)
    ret, _ = desc_to_type(desc, i + 1) if i + 1 < len(desc) else ("void", i + 1)
    return vals, ret


def desc_to_type(desc, i):
    c = desc[i]
    if c == "[":
        sub, j = desc_to_type(desc, i + 1)
        return sub + "[]", j
    if c == "L":
        j = desc.index(";", i)
        return desc[i + 1:j].replace("/", "."), j + 1
    prim = {"V": "void", "Z": "boolean", "B": "byte", "C": "char",
            "S": "short", "I": "int", "J": "long", "F": "float", "D": "double"}
    return prim.get(c, "int"), i + 1


def resolve_type(tstr, generated):
    # substitute references to generated classes (already dotted), fine as-is
    return tstr


def java_class_name(internal):
    return internal.replace("/", ".")


def safe_ident(name):
    # Java identifiers may contain $, digits after first; keep valid
    return name


# known superclass mappings for vendor APIs that extend MIDP classes
SUPER_MAP = {
    "com/nokia/mid/ui/FullCanvas": "javax.microedition.lcdui.Canvas",
    "com/nokia/mid/ui/DirectGraphics": None,  # interface
    "com/nokia/mid/ui/DirectUtils": None,     # normal class
    "com/nokia/mid/ui/SoftkeyListener": "java.lang.Object",  # interface usually
    "com/nokia/mid/sound/Sound": None,
    "javax/microedition/lcdui/game/Layer": "java.lang.Object",
}


def gen_stub(owner_internal, kind_data, missing, game_classes, shim_names):
    """Generate Java source for one missing class. Returns (rel_path, source)."""
    pkg, _, cname = owner_internal.rpartition("/")
    cname = safe_ident(cname)
    is_iface = bool(kind_data.get("force_iface"))
    implemented = bool(kind_data.get("implemented_by_game"))
    # if implemented as interface by game, must be interface
    if implemented and (kind_data.get("force_iface") or True):
        is_iface = True
    super_name = kind_data.get("super")
    if super_name is None:
        super_name = SUPER_MAP.get(owner_internal, "java.lang.Object")
    if super_name is None:
        is_iface = True
    if super_name in ("java.lang.Object", None):
        super_java = "Object"
    else:
        super_java = super_name.replace("/", ".")

    methods = kind_data.get("methods", set())
    fields = kind_data.get("fields", set())

    lines = []
    if pkg:
        lines.append(f"package {pkg.replace('/', '.')};")
    lines.append("")
    # class declaration
    if is_iface:
        lines.append(f"public interface {cname} {{")
        # fields must be public static final; init zero
        seenf = set()
        for (fn, fd, st) in sorted(fields):
            if (fn, fd) in seenf:
                continue
            seenf.add((fn, fd))
            ft, _ = desc_to_type(fd, 0)
            ft = ft.replace("/", ".")
            lines.append(f"    {ft} {safe_ident(fn)} = {default_val(ft)};")
        seenm = set()
        for (mn, md, st, ifc) in sorted(methods):
            if mn.startswith("<") or (mn, md) in seenm:
                continue
            seenm.add((mn, md))
            params, ret = parse_descriptor_params(md)
            plist = ", ".join(f"{t.replace('/', '.')} p{i}" for i, t in enumerate(params))
            lines.append(f"    {ret.replace('/', '.')} {safe_ident(mn)}({plist});")
        lines.append("}")
    else:
        lines.append(f"public class {cname} extends {super_java} {{")
        # fields (dedupe by name+desc; if same name w/ diff desc, both can exist
        # as overloads? fields cannot be overloaded in Java; keep first per name)
        seenf = {}
        for (fn, fd, st) in sorted(fields):
            if fn in seenf:
                continue
            seenf[fn] = fd
            ft, _ = desc_to_type(fd, 0)
            ft = ft.replace("/", ".")
            modifier = "public static" if st else "public"
            lines.append(f"    {modifier} {ft} {safe_ident(fn)};")
        # constructors: generate any referenced <init> descriptors + default
        ctors = set()
        for (mn, md, st, ifc) in sorted(methods):
            if mn == "<init>":
                ctors.add(md)
        if not ctors:
            ctors.add("()V")
        for md in sorted(ctors):
            params, _ = parse_descriptor_params(md)
            plist = ", ".join(f"{t.replace('/', '.')} p{i}" for i, t in enumerate(params))
            lines.append(f"    public {cname}({plist}) {{ super(); }}")
        # methods
        seenm = set()
        for (mn, md, st, ifc) in sorted(methods):
            if mn.startswith("<") or (mn, md) in seenm:
                continue
            seenm.add((mn, md))
            params, ret = parse_descriptor_params(md)
            plist = ", ".join(f"{t.replace('/', '.')} p{i}" for i, t in enumerate(params))
            rj = ret.replace("/", ".")
            body = "" if rj == "void" else f"return {default_val(rj)};"
            modifier = "public static" if st else "public"
            lines.append(f"    {modifier} {rj} {safe_ident(mn)}({plist}) {{ {body} }}")
        lines.append("}")
    return (Path(*owner_internal.split("/"))).with_suffix(".java"), "\n".join(lines) + "\n"


def default_val(t):
    if t == "boolean":
        return "false"
    if t == "char":
        return "'\\u0000'"
    if t in ("byte", "short", "int", "long", "float", "double"):
        return "0"
    return "null"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("gameclasses")
    ap.add_argument("outdir")
    ap.add_argument("--shim-src", default=str(Path(__file__).resolve().parent / "shim" / "src"))
    ap.add_argument("--exclude", default="")
    args = ap.parse_args()

    game_dir = Path(args.gameclasses)
    out_dir = Path(args.outdir)
    shim_names = shim_classes(Path(args.shim_src))
    info = RefInfo()
    for p in sorted(game_dir.rglob("*.class")):
        try:
            cf = ClassFile(p)
            scan_class(cf, info)
        except Exception as e:
            print(f"[stubs] warn: cannot parse {p.name}: {e}", file=sys.stderr)

    excluded = set(x for x in args.exclude.split(",") if x)
    # known generated/provided classes from game itself
    missing = []
    for owner, data in sorted(info.owners.items()):
        if owner in info.game_classes or owner in shim_names:
            continue
        if owner.startswith(SKIP_PREFIXES):
            continue
        if not owner or owner.startswith("["):
            continue
        # skip descriptor-like garbage
        if ";" in owner or "(" in owner:
            continue
        if any(owner.startswith(ex) for ex in excluded):
            continue
        missing.append(owner)
    # include plain class refs that may only be used as types (e.g. instanceof)
    for owner in sorted(info.class_refs):
        if owner in ('', '['):
            continue
        if owner.startswith('['):
            # array class name like [I or [Lfoo; skip or normalize
            continue
        if owner in info.game_classes or owner in shim_names:
            continue
        if owner.startswith(SKIP_PREFIXES):
            continue
        if any(owner.startswith(ex) for ex in excluded):
            continue
        if owner not in info.owners:
            info.owners[owner] = {}
            missing.append(owner)

    written = 0
    for owner in sorted(set(missing)):
        data = info.owners.get(owner, {})
        # superclass if this missing class is extended by a game class: we don't
        # know its real super; SUPER_MAP handles known cases; else Object
        rel, src = gen_stub(owner, data, set(missing), info.game_classes, shim_names)
        dest = out_dir / rel
        dest.parent.mkdir(parents=True, exist_ok=True)
        dest.write_text(src, encoding="utf-8")
        written += 1
    print(f"[stubs] generated {written} stub class(es): " +
          ", ".join(f"{n}" for n in sorted(set(missing))[:25]) +
          (" ..." if len(set(missing)) > 25 else ""))


if __name__ == "__main__":
    main()
