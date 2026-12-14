#!/usr/bin/env python3
"""Checks that the mixin targets in built MangoConfig jars are remapped.

Mixins are written against Yarn names and only match in the development
environment until Loom rewrites them to intermediary names (class_N,
method_N, field_N) when it builds the jar. A target it cannot resolve - an
overloaded method named without its descriptor, a method that does not exist
in that Minecraft version - is left as written and fails at game start, while
the development audit still passes. This reads every @Inject/@Redirect/...
`method` and `@At(target)` straight out of the class files and reports any
that still carry a Yarn name.

Usage: scripts/check-mixin-targets.py bundle/mangoconfig/*.jar
(jars for 26.x are skipped: those versions ship unobfuscated.)
"""
import re
import struct
import sys
import zipfile

KEYS = {"method", "target"}
OK_NAME = re.compile(r"^(method_\d+|field_\d+|comp_\d+|<init>|<clinit>|lambda\$.*|\*)$")
YARN_CLASS = re.compile(r"net/minecraft/(?!class_\d+|client/main/Main)[a-z]")
# Names no mapping ever changes, so a correct target keeps them:
# - close: AutoCloseable's (FontManager, MinecraftClient, TrueTypeFont implement it; Java's own name stays).
JAVA_NAMES = {"close"}
# Targets in a @Pseudo mixin with require = 0 for a class only newer versions have: on older ones it is skipped by design.
PSEUDO = {("FreeTypeUtilMixin.class", "release")}


def annotation_strings(data):
    """String values of `method`/`target` elements in any annotation."""
    pos = 10
    (count,) = struct.unpack_from(">H", data, 8)
    pool = [None] * count
    i = 1
    while i < count:
        tag = data[pos]
        pos += 1
        if tag == 1:
            (n,) = struct.unpack_from(">H", data, pos)
            pool[i] = data[pos + 2:pos + 2 + n].decode("utf-8", "replace")
            pos += 2 + n
        elif tag in (3, 4, 9, 10, 11, 12, 17, 18):
            pos += 4
        elif tag in (5, 6):
            pos += 8
            i += 1
        elif tag in (7, 8, 16, 19, 20):
            pos += 2
        elif tag == 15:
            pos += 3
        else:
            raise ValueError(f"constant tag {tag}")
        i += 1
    out = []

    def element(p, key):
        tag = chr(data[p])
        p += 1
        if tag in "BCDFIJSZsc":
            (idx,) = struct.unpack_from(">H", data, p)
            if tag == "s" and key in KEYS:
                out.append((key, pool[idx]))
            return p + 2
        if tag == "e":
            return p + 4
        if tag == "@":
            return annotation(p)
        if tag == "[":
            (n,) = struct.unpack_from(">H", data, p)
            p += 2
            for _ in range(n):
                p = element(p, key)
            return p
        raise ValueError(f"element tag {tag}")

    def annotation(p):
        p += 2
        (n,) = struct.unpack_from(">H", data, p)
        p += 2
        for _ in range(n):
            (k,) = struct.unpack_from(">H", data, p)
            p = element(p + 2, pool[k])
        return p

    def attributes(p):
        (n,) = struct.unpack_from(">H", data, p)
        p += 2
        for _ in range(n):
            name_idx, length = struct.unpack_from(">HI", data, p)
            body = p + 6
            if pool[name_idx] in ("RuntimeInvisibleAnnotations", "RuntimeVisibleAnnotations"):
                (na,) = struct.unpack_from(">H", data, body)
                q = body + 2
                for _ in range(na):
                    q = annotation(q)
            p = body + length
        return p

    pos += 6
    (ni,) = struct.unpack_from(">H", data, pos)
    pos += 2 + 2 * ni
    for _ in range(2):  # fields, methods
        (n,) = struct.unpack_from(">H", data, pos)
        pos += 2
        for _ in range(n):
            pos = attributes(pos + 6)
    attributes(pos)
    return out


def bad(key, value, mixin=""):
    if YARN_CLASS.search(value):
        return True
    name = value
    if key == "target":
        if ";" not in value:
            return False  # e.g. "HEAD"-style values never reach here; plain names
        owner, name = value.split(";", 1)
        # a call into Java's own classes (java/util/function/IntSupplier.getAsInt, ...) is never remapped
        if owner.startswith("Ljava/") or owner.startswith("Ljavax/"):
            return False
    name = name.split("(", 1)[0]
    if name in JAVA_NAMES or (mixin, name) in PSEUDO:
        return False
    return bool(name) and not OK_NAME.match(name)


def main(paths):
    problems = 0
    for path in paths:
        if re.search(r"\+mc26\.", path):
            continue
        with zipfile.ZipFile(path) as jar:
            for entry in jar.namelist():
                if "/mixin/" not in entry or not entry.endswith(".class"):
                    continue
                for key, value in annotation_strings(jar.read(entry)):
                    if bad(key, value, entry.rsplit("/", 1)[-1]):
                        problems += 1
                        print(f"{path.rsplit('/', 1)[-1]}: {entry.rsplit('/', 1)[-1]}: {key} = {value}")
    if problems:
        print(f"{problems} unremapped mixin target(s)")
        return 1
    print(f"OK: every mixin target is remapped in {len(paths)} jar(s)")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
