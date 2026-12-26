"""Read committed Hermes Android inputs only. Run with Python 3 from the repo root."""

import argparse
import subprocess
from collections import Counter


def git(*args):
    return subprocess.check_output(["git", *args], text=True)


parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("revision", nargs="?", default="HEAD")
parser.add_argument("--details", action="store_true")
args = parser.parse_args()
sha = git("rev-parse", "--verify", "--end-of-options", args.revision + "^{commit}").strip()
paths = git("ls-tree", "-r", "--name-only", sha).splitlines()


def scan(pattern, *files):
    result = subprocess.run(
        ["git", "grep", "-nE", pattern, sha, "--", *files],
        stdout=subprocess.PIPE, text=True,
    )
    if result.returncode != 1:
        result.check_returncode()
    return [line[len(sha) + 1:] for line in result.stdout.splitlines()]


def report(label, rows):
    print(f"{label}: {len(rows)}")
    if args.details:
        print(*rows, sep="\n")


print("Tracked inputs only (no executed tests):", sha)
sources = [p for p in paths if p.startswith("app/src/") and p.endswith((".kt", ".java"))]
print("Source sets:", dict(Counter(p.split("/")[2] for p in sources)))
report("Sources", sources)
for lane in ("test", "androidTest"):
    root = f"app/src/{lane}/"
    report(lane + " Test.kt files", [p for p in sources if p.startswith(root) and p.endswith("Test.kt")])
    report(lane + " suite declarations", scan(r"^[[:space:]]*class [[:alnum:]_]+Test([^[:alnum:]_]|$)", root))
    report(lane + " @Test lines", scan(r"^[[:space:]]*@Test([^[:alnum:]_]|$)", root))
    report(lane + " disable/condition markers", scan(
        r"@(Ignore|Disabled|SdkSuppress|RequiresDevice|FlakyTest)|[Aa]ssume", root))

workflow = ".github/workflows/build-and-lint.yml"
for row in scan(r"gradlew |RunnerArguments|api-level:|target:|arch:|java-version:", workflow):
    print(row.split(":", 2)[2].strip())
print("Schemas:", *[p.split("/")[-1] for p in paths if p.startswith("app/schemas/")])
print("Resources:", *sorted({p.split("/")[4] for p in paths if p.startswith("app/src/main/res/")}))
report("Gradle tasks, checks and toolchains", scan(
    r"tasks\.|src/|[Ss]dk|release\(|Compatibility|jvmTarget|distributionUrl|jvmargs|"
    r"^(agp|kotlin|ksp|detekt|ktlint[[:alpha:]]*) =|exclude|ignoreFailures",
    "*.gradle.kts", "gradle.properties", "gradle/wrapper/*.properties", "gradle/libs.versions.toml"))
report("Source suppression markers", scan(
    r"Suppress|noinspection|ktlint-disable|tools:ignore", "*.kt", "*.kts", "*.java", "*.xml"))
report("Analysis configuration", scan(r"[^[:space:]]", ".editorconfig", "config/detekt/*.yml"))
if not args.details:
    print("Expand all counted rows with: python3 scripts/harness-inventory.py --details", sha)
