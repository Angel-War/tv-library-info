#!/usr/bin/env python3
"""JOOhub v43.0 Strict Dynamic Flutter/Gradle/AGP/Kotlin/Java Compatibility Gate.
1. Recursively reads real minimum versions from the installed Flutter SDK.
2. Scans ALL Gradle/AGP/Kotlin config files in the repository and upgrades any below minimum.
3. Prints ACTUAL Flutter, Java, `./gradlew --version`, AGP, and Kotlin versions.
4. HARD-BLOCKS (`sys.exit(1)`) if actual `./gradlew --version` or plugins remain incompatible.
5. Preserves signing configs, keystores, pubspec.yaml, and resources 100% untouched.
"""
import os, re, shutil, subprocess, sys
from pathlib import Path

def parse_ver(v):
    nums = [int(x) for x in re.findall(r'\d+', str(v or ''))]
    return tuple(nums) if nums else (0,)

def cmp_ver(a, b):
    ta, tb = parse_ver(a), parse_ver(b)
    n = max(len(ta), len(tb))
    ta += (0,) * (n - len(ta))
    tb += (0,) * (n - len(tb))
    return (ta > tb) - (ta < tb)

def find_flutter_root():
    env_root = os.environ.get("FLUTTER_ROOT")
    if env_root and Path(env_root).exists():
        return Path(env_root)
    fl = shutil.which("flutter")
    if fl:
        p = Path(fl).resolve()
        if p.parent.name == "bin":
            return p.parent.parent
    return None

def read_flutter_minimums(flutter_root):
    mins = {"gradle": None, "agp": None, "kotlin": None, "java": None, "source": None}
    if not flutter_root:
        return mins
    search_roots = [
        flutter_root / "packages/flutter_tools/gradle",
        flutter_root / "packages/flutter_tools/lib/src/android",
    ]
    for sroot in search_roots:
        if not sroot.exists():
            continue
        for f in sorted(sroot.rglob("*")):
            if not f.is_file():
                continue
            low = f.name.lower()
            if not low.endswith((".kt", ".groovy", ".dart")):
                continue
            if "version" not in low and "gradle" not in low:
                continue
            txt = f.read_text(encoding="utf-8", errors="ignore")
            if not mins["gradle"]:
                m = re.search(r'errorGradleVersion(?:\s*:\s*Version)?\s*=\s*Version\s*\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*\)', txt)
                if m:
                    mins["gradle"] = f"{m.group(1)}.{m.group(2)}.{m.group(3)}"
                    mins["source"] = f.name
                else:
                    m2 = re.search(r'minGradleVersion(?:\s*:\s*String)?\s*=\s*["\']([0-9]+\.[0-9]+(?:\.[0-9]+)?)["\']', txt)
                    if m2:
                        mins["gradle"] = m2.group(1)
                        mins["source"] = f.name
            if not mins["agp"]:
                m = re.search(r'error(?:Agp|AndroidGradlePlugin)Version(?:\s*:\s*Version)?\s*=\s*Version\s*\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*\)', txt)
                if m:
                    mins["agp"] = f"{m.group(1)}.{m.group(2)}.{m.group(3)}"
                else:
                    m2 = re.search(r'min(?:Agp|AndroidGradlePlugin)Version(?:\s*:\s*String)?\s*=\s*["\']([0-9]+\.[0-9]+(?:\.[0-9]+)?)["\']', txt)
                    if m2:
                        mins["agp"] = m2.group(1)
            if not mins["kotlin"]:
                m = re.search(r'errorKgpVersion(?:\s*:\s*Version)?\s*=\s*Version\s*\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*\)', txt)
                if m:
                    mins["kotlin"] = f"{m.group(1)}.{m.group(2)}.{m.group(3)}"
                else:
                    m2 = re.search(r'min(?:Kgp|Kotlin)Version(?:\s*:\s*String)?\s*=\s*["\']([0-9]+\.[0-9]+(?:\.[0-9]+)?)["\']', txt)
                    if m2:
                        mins["kotlin"] = m2.group(1)
            if not mins["java"]:
                m = re.search(r'errorJavaVersion(?:\s*:\s*JavaVersion)?\s*=\s*JavaVersion\.VERSION_(\d+)', txt)
                if m:
                    mins["java"] = m.group(1)
    return mins

def run_cmd(cmd, cwd=None):
    try:
        r = subprocess.run(cmd, cwd=cwd, capture_output=True, text=True, timeout=60)
        return (r.stdout or "") + "\n" + (r.stderr or "")
    except Exception as e:
        return str(e)

def main():
    root = Path.cwd()
    fl_root = find_flutter_root()
    fl_ver = "unknown"
    if fl_root and (fl_root / "version").exists():
        fl_ver = (fl_root / "version").read_text(encoding="utf-8", errors="ignore").strip()
    elif shutil.which("flutter"):
        out = run_cmd(["flutter", "--version"])
        fl_ver = out.splitlines()[0] if out.strip() else "unknown"

    java_out = run_cmd(["java", "-version"]).strip()
    java_line = java_out.splitlines()[0] if java_out else "unknown"
    mins = read_flutter_minimums(fl_root)

    print("==================================================================")
    print("JOOhub v43.0 Strict Flutter / Gradle / AGP / Kotlin Compatibility Gate")
    print("==================================================================")
    print(f"Flutter SDK   : {fl_ver}")
    print(f"Java Runtime  : {java_line}")
    print(f"Flutter Mins  : Gradle>={mins['gradle']} | AGP>={mins['agp']} | Kotlin>={mins['kotlin']} | Java>={mins['java']} (source: {mins['source']})")

    changes = []
    final_gradle = ""
    final_agp = ""
    final_kotlin = ""

    # 1. Scan ALL gradle-wrapper.properties files in repo
    for wrapper in sorted(root.rglob("gradle-wrapper.properties")):
        if ".gradle" in wrapper.parts or "build" in wrapper.parts:
            continue
        wtxt = wrapper.read_text(encoding="utf-8", errors="ignore")
        gm = re.search(r'gradle-([0-9]+\.[0-9]+(?:\.[0-9]+)?)-(bin|all)\.zip', wtxt)
        if not gm:
            continue
        cur_g, kind = gm.group(1), gm.group(2)
        if mins["gradle"] and cmp_ver(cur_g, mins["gradle"]) < 0:
            new_g = mins["gradle"]
            new_wtxt = re.sub(
                r'gradle-[0-9]+\.[0-9]+(?:\.[0-9]+)?-(bin|all)\.zip',
                f'gradle-{new_g}-{kind}.zip',
                wtxt,
                count=1,
            )
            wrapper.write_text(new_wtxt, encoding="utf-8")
            changes.append(f"{wrapper.relative_to(root)}: Gradle {cur_g} -> {new_g}")
            cur_g = new_g
        if not final_gradle:
            final_gradle = cur_g

    target_agp = mins["agp"]
    target_kt = mins["kotlin"]
    if final_gradle.startswith("9."):
        if not target_agp or cmp_ver(target_agp, "9.1.1") < 0:
            target_agp = "9.1.1"
        if not target_kt or cmp_ver(target_kt, "2.3.20") < 0:
            target_kt = "2.3.20"

    # 2. Scan ALL settings.gradle(.kts) & build.gradle(.kts) files
    for fname in ["settings.gradle.kts", "settings.gradle", "build.gradle.kts", "build.gradle"]:
        for p in sorted(root.rglob(fname)):
            if ".gradle" in p.parts or "build" in p.parts:
                continue
            txt = p.read_text(encoding="utf-8", errors="ignore")
            updated = txt

            agp_m = re.search(r'(?:id\(["\']com\.android\.application["\']\)\s+version\s+["\']|com\.android\.tools\.build:gradle:)([0-9]+\.[0-9]+(?:\.[0-9]+)?)', updated)
            if agp_m:
                cur_a = agp_m.group(1)
                if target_agp and cmp_ver(cur_a, target_agp) < 0:
                    updated = re.sub(
                        r'(id\(["\']com\.android\.application["\']\)\s+version\s+["\'])[0-9]+\.[0-9]+(?:\.[0-9]+)?(["\'])',
                        rf'\g<1>{target_agp}\g<2>',
                        updated,
                        count=1,
                    )
                    updated = re.sub(
                        r'(com\.android\.tools\.build:gradle:)[0-9]+\.[0-9]+(?:\.[0-9]+)?',
                        rf'\g<1>{target_agp}',
                        updated,
                        count=1,
                    )
                    changes.append(f"{p.relative_to(root)}: AGP {cur_a} -> {target_agp}")
                    cur_a = target_agp
                if not final_agp:
                    final_agp = cur_a

            kt_m = re.search(r'(?:id\(["\']org\.jetbrains\.kotlin\.android["\']\)\s+version\s+["\']|kotlin_version\s*=\s*["\'])([0-9]+\.[0-9]+(?:\.[0-9]+)?)', updated)
            if kt_m:
                cur_k = kt_m.group(1)
                if target_kt and cmp_ver(cur_k, target_kt) < 0:
                    updated = re.sub(
                        r'(id\(["\']org\.jetbrains\.kotlin\.android["\']\)\s+version\s+["\'])[0-9]+\.[0-9]+(?:\.[0-9]+)?(["\'])',
                        rf'\g<1>{target_kt}\g<2>',
                        updated,
                        count=1,
                    )
                    updated = re.sub(
                        r'(kotlin_version\s*=\s*["\'])[0-9]+\.[0-9]+(?:\.[0-9]+)?(["\'])',
                        rf'\g<1>{target_kt}\g<2>',
                        updated,
                        count=1,
                    )
                    changes.append(f"{p.relative_to(root)}: Kotlin {cur_k} -> {target_kt}")
                    cur_k = target_kt
                if not final_kotlin:
                    final_kotlin = cur_k

            if updated != txt:
                p.write_text(updated, encoding="utf-8")

    # 3. Verify ACTUAL `./gradlew --version` if gradlew exists
    actual_gradlew_ver = ""
    gradlew = root / "android/gradlew"
    if gradlew.exists():
        gw_out = run_cmd(["sh", str(gradlew.resolve()), "--version"], cwd=str(root / "android"))
        m_gw = re.search(r'Gradle\s+([0-9]+\.[0-9]+(?:\.[0-9]+)?)', gw_out)
        if m_gw:
            actual_gradlew_ver = m_gw.group(1)

    print(f"Active Gradle (wrapper) : {final_gradle}")
    if actual_gradlew_ver:
        print(f"Actual ./gradlew --ver  : {actual_gradlew_ver}")
    print(f"Active AGP              : {final_agp or 'not-found'}")
    print(f"Active Kotlin Plugin    : {final_kotlin or 'not-found'}")

    if changes:
        print("Applied Auto-Fixes (signing/keys/pubspec preserved):")
        for c in changes:
            print(f"  [AUTO-FIX] {c}")

    # 4. HARD BLOCKING GATE — Refuse to start build if incompatible!
    effective_gradle = actual_gradlew_ver or final_gradle
    blockers = []
    if mins["gradle"] and effective_gradle and cmp_ver(effective_gradle, mins["gradle"]) < 0:
        blockers.append(f"Actual Gradle ({effective_gradle}) < Flutter minimum ({mins['gradle']})")
    if target_agp and final_agp and cmp_ver(final_agp, target_agp) < 0:
        blockers.append(f"Actual AGP ({final_agp}) < required ({target_agp})")
    if target_kt and final_kotlin and cmp_ver(final_kotlin, target_kt) < 0:
        blockers.append(f"Actual Kotlin ({final_kotlin}) < required ({target_kt})")

    if blockers:
        print("COMPATIBILITY GATE FAILED — BLOCKING BUILD:")
        for b in blockers:
            print(f"  [BLOCK] {b}")
        sys.exit(1)

    print("COMPATIBILITY GATE PASSED — Verified ready for real APK build.")

if __name__ == "__main__":
    main()
