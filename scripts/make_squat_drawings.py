"""Makes the drawings `squat` and `box_squat` in exercise_drawings.json again, from the man of the app (SideMan.kt).

Run it after a change of his sizes, his lengths or the calculation of the squat:
    .\\gradlew compileGithubDebugUnitTestKotlin
    python scripts/make_squat_drawings.py
Only these two drawings are replaced. The shapes come from the compiled app code, nothing is calculated here.
"""
import json
import os
import pathlib
import subprocess
import sys
import tempfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
ASSET = ROOT / "app/src/main/assets/exercise_drawings.json"
CLASSES = ROOT / "app/build/tmp/kotlin-classes"
JARS = pathlib.Path(os.environ.get("GRADLE_USER_HOME", pathlib.Path.home() / ".gradle")) / "caches/modules-2/files-2.1"
NAMES = {"squat", "box_squat"}


def jar(group, name, version):
    found = list((JARS / group / name / version).glob(f"*/{name}-{version}.jar"))
    if not found:
        sys.exit(f"{name} {version} isn't in the Gradle cache. Build the app first.")
    return found[0]


def version(name):
    for line in (ROOT / "gradle/libs.versions.toml").read_text(encoding="utf-8").splitlines():
        if line.split("=")[0].strip() == name:
            return line.split('"')[1]
    sys.exit(f"No version {name} in libs.versions.toml.")


def main():
    # Gradle may have picked a newer one than libs.versions.toml asks for, so: the newest that both parts have.
    both = set.intersection(*(
        {folder.name for folder in (JARS / "org.jetbrains.kotlinx" / name).glob("*") if list(folder.glob("*/*.jar"))}
        for name in ("kotlinx-serialization-core-jvm", "kotlinx-serialization-json-jvm")
    ))
    if not both:
        sys.exit("No kotlinx-serialization in the Gradle cache. Build the app first.")
    serialization = max(both, key=lambda name: [int(part) for part in name.split(".") if part.isdigit()])
    path = [
        CLASSES / "githubDebugUnitTest", CLASSES / "githubDebug", jar("org.jetbrains.kotlin", "kotlin-stdlib", version("kotlin")),
        jar("org.jetbrains.kotlinx", "kotlinx-serialization-core-jvm", serialization),
        jar("org.jetbrains.kotlinx", "kotlinx-serialization-json-jvm", serialization),
    ]
    with tempfile.TemporaryDirectory() as folder:
        result = pathlib.Path(folder) / "drawings.json"
        subprocess.run(["java", "-cp", os.pathsep.join(map(str, path)), "com.zudon.app.tools.SquatDrawingsKt", str(result)], check=True)
        new = json.loads(result.read_text(encoding="utf-8"))
    if set(new) != NAMES:
        sys.exit(f"Expected {sorted(NAMES)}, got {sorted(new)}.")
    book = json.loads(ASSET.read_text(encoding="utf-8"))
    book["drawings"].update(new)
    ASSET.write_text(json.dumps(book, separators=(",", ":"), ensure_ascii=False), encoding="utf-8", newline="")
    print("Made again:", ", ".join(sorted(new)))


if __name__ == "__main__":
    main()
