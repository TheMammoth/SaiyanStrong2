"""Before a release: are the Supabase url, the anon key and the Google client id in the APK?

Usage: python scripts/check_apk_config.py <apk>
Exit code 1 = one is empty, don't release. Reads only how long each value is, so it can't print one.
"""
import struct
import sys
import zipfile

CLASS = "Lcom/saiyanstrong/BuildConfig;"
FIELDS = ["SUPABASE_URL", "SUPABASE_ANON_KEY", "SUPABASE_GOOGLE_WEB_CLIENT_ID"]
STRING, ARRAY, ANNOTATION, NULL, BOOLEAN = 0x17, 0x1C, 0x1D, 0x1E, 0x1F


def uleb(dex, at):
    value = shift = 0
    while True:
        byte = dex[at]
        at += 1
        value |= (byte & 0x7F) << shift
        shift += 7
        if byte < 0x80:
            return value, at


def value_lengths(dex):
    """Field name -> length of its text, for the strings of BuildConfig; None = the class isn't in this file."""
    def u32(at):
        return struct.unpack_from("<I", dex, at)[0]

    strings, types, fields = u32(0x3C), u32(0x44), u32(0x54)

    def text_length(index):
        return uleb(dex, u32(strings + 4 * index))[0]

    def name(index):
        _, start = uleb(dex, u32(strings + 4 * index))
        return dex[start:dex.index(0, start)].decode("utf-8", "replace")

    for i in range(u32(0x60)):
        definition = u32(0x64) + 32 * i
        if name(u32(types + 4 * u32(definition))) != CLASS:
            continue
        data, values = u32(definition + 24), u32(definition + 28)
        if not data or not values:
            return {}
        count, at = uleb(dex, data)
        for _ in range(3):
            _, at = uleb(dex, at)
        names, field = [], 0
        for _ in range(count):
            step, at = uleb(dex, at)
            _, at = uleb(dex, at)
            field += step
            names.append(name(u32(fields + 8 * field + 4)))
        lengths = {}
        size, at = uleb(dex, values)
        for field_name in names[:size]:
            kind, extra = dex[at] & 0x1F, dex[at] >> 5
            at += 1
            if kind in (ARRAY, ANNOTATION):
                raise ValueError("unexpected value in BuildConfig")
            if kind in (NULL, BOOLEAN):
                continue
            if kind == STRING:
                lengths[field_name] = text_length(int.from_bytes(dex[at:at + extra + 1], "little"))
            at += extra + 1
        return lengths
    return None


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    with zipfile.ZipFile(sys.argv[1]) as apk:
        dexes = (apk.read(n) for n in apk.namelist() if n.startswith("classes") and n.endswith(".dex"))
        lengths = next((found for found in map(value_lengths, dexes) if found is not None), None)
    if lengths is None:
        sys.exit("STOP: no BuildConfig in this APK.")
    empty = [field for field in FIELDS if not lengths.get(field)]
    for field in FIELDS:
        print(f"{field}: {'EMPTY' if field in empty else 'ok'}")
    if empty:
        sys.exit("STOP: don't release this APK. Is local.properties there?")


if __name__ == "__main__":
    main()
