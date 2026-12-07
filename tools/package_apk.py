#!/usr/bin/env python3
"""Package and sign the native Skyward Sword HD Android APK using Android SDK tools."""
import os
import subprocess
import shutil
import zipfile
from pathlib import Path

PROJ_ROOT = Path(__file__).resolve().parent.parent
SDK_ROOT = Path(os.environ.get("ANDROID_SDK_ROOT") or os.environ.get("ANDROID_HOME") or r"C:\Users\Dio\AppData\Local\Android\Sdk")
BUILD_TOOLS = SDK_ROOT / "build-tools" / "36.0.0"
PLATFORM_JAR = SDK_ROOT / "platforms" / "android-34" / "android.jar"

AAPT2 = BUILD_TOOLS / "aapt2.exe"
D8 = BUILD_TOOLS / "d8.bat"
ZIPALIGN = BUILD_TOOLS / "zipalign.exe"
APKSIGNER = BUILD_TOOLS / "apksigner.bat"

MANIFEST = PROJ_ROOT / "android" / "app" / "src" / "main" / "AndroidManifest.xml"
JAVA_SRC_DIR = PROJ_ROOT / "android" / "app" / "src" / "main" / "java" / "com" / "nintendo" / "skyward"
JNILIBS_SO = PROJ_ROOT / "android" / "app" / "src" / "main" / "jniLibs" / "arm64-v8a" / "libgame.so"
BUILD_SO = PROJ_ROOT / "build" / "cmake-android" / "libgame.so"
STRIP = SDK_ROOT / "ndk" / "28.2.13676358" / "toolchains" / "llvm" / "prebuilt" / "windows-x86_64" / "bin" / "llvm-strip.exe"
ASSETS_DIR = PROJ_ROOT / "android" / "app" / "src" / "main" / "assets"
RES_DIR = PROJ_ROOT / "android" / "app" / "src" / "main" / "res"

APK_BUILD_DIR = PROJ_ROOT / "build" / "apk"
GEN_DIR = APK_BUILD_DIR / "gen"
CLASSES_DIR = APK_BUILD_DIR / "classes"
DEX_DIR = APK_BUILD_DIR / "dex"

def run_cmd(cmd, desc):
    print(f"[*] {desc}...")
    res = subprocess.run(cmd, capture_output=True, text=True)
    if res.returncode != 0:
        print(f"[!] Error in {desc}:")
        print(res.stdout)
        print(res.stderr)
        raise RuntimeError(f"{desc} failed with code {res.returncode}")
    return res.stdout

def main():
    APK_BUILD_DIR.mkdir(parents=True, exist_ok=True)
    GEN_DIR.mkdir(parents=True, exist_ok=True)
    CLASSES_DIR.mkdir(parents=True, exist_ok=True)
    DEX_DIR.mkdir(parents=True, exist_ok=True)

    base_apk = APK_BUILD_DIR / "base.apk"
    res_zip = APK_BUILD_DIR / "compiled_res.zip"
    unaligned_apk = APK_BUILD_DIR / "unaligned.apk"
    aligned_apk = APK_BUILD_DIR / "aligned.apk"
    final_apk = APK_BUILD_DIR / "skyrecomp.apk"
    keystore = APK_BUILD_DIR / "debug.keystore"

    # 1. AAPT2 Compile & Link
    aapt_link_cmd = [
        str(AAPT2), "link",
        "-o", str(base_apk),
        "-I", str(PLATFORM_JAR),
        "--manifest", str(MANIFEST),
        "--java", str(GEN_DIR),
        "--min-sdk-version", "29",
        "--target-sdk-version", "34",
        "--auto-add-overlay"
    ]
    if RES_DIR.exists() and any(RES_DIR.rglob("*")):
        if res_zip.exists():
            res_zip.unlink()
        run_cmd([
            str(AAPT2), "compile",
            "--dir", str(RES_DIR),
            "-o", str(res_zip)
        ], "Compiling Android resources with aapt2")
        aapt_link_cmd.append(str(res_zip))

    run_cmd(aapt_link_cmd, "Linking Android resources with aapt2")

    # 2. Compile Java classes
    java_files = list(GEN_DIR.rglob("*.java")) + list(JAVA_SRC_DIR.glob("*.java"))
    java_args = ["javac", "-d", str(CLASSES_DIR), "-cp", str(PLATFORM_JAR)] + [str(f) for f in java_files]
    run_cmd(java_args, "Compiling Java sources with javac")

    # 3. D8 DEX compilation
    class_files = list(CLASSES_DIR.rglob("*.class"))
    d8_args = ["cmd.exe", "/c", str(D8), "--min-api", "29", "--output", str(DEX_DIR)] + [str(f) for f in class_files]
    run_cmd(d8_args, "Generating classes.dex with d8")

    # 4. Assemble unaligned APK
    print("[*] Assembling unaligned APK container...")
    if unaligned_apk.exists():
        unaligned_apk.unlink()

    if BUILD_SO.exists():
        JNILIBS_SO.parent.mkdir(parents=True, exist_ok=True)
        run_cmd([str(STRIP), "--strip-unneeded", "-o", str(JNILIBS_SO), str(BUILD_SO)], "Stripping libgame.so to jniLibs")

    with zipfile.ZipFile(base_apk, 'r') as zin, zipfile.ZipFile(unaligned_apk, 'w', compression=zipfile.ZIP_DEFLATED) as zout:
        # Copy compiled manifest and resources from base.apk
        for item in zin.infolist():
            zout.writestr(item, zin.read(item.filename))

        # Add classes.dex
        dex_file = DEX_DIR / "classes.dex"
        zout.write(dex_file, arcname="classes.dex")

        # Add native library (uncompressed for direct mmap)
        print(f"[*] Adding native arm64-v8a library ({JNILIBS_SO.stat().st_size} bytes)...")
        zout.write(JNILIBS_SO, arcname="lib/arm64-v8a/libgame.so", compress_type=zipfile.ZIP_STORED)

        # Add assets (recursively to support subfolders like ptbr-mod/)
        for asset in sorted(ASSETS_DIR.rglob("*")):
            if asset.is_file():
                rel = asset.relative_to(ASSETS_DIR).as_posix()
                print(f"[*] Adding asset: {rel} ({asset.stat().st_size} bytes)...")
                zout.write(asset, arcname=f"assets/{rel}", compress_type=zipfile.ZIP_DEFLATED)

    # 5. ZipAlign (4-byte alignment, 16-byte/page alignment for shared libraries)
    if aligned_apk.exists():
        aligned_apk.unlink()
    run_cmd([
        str(ZIPALIGN), "-f", "-p", "4",
        str(unaligned_apk),
        str(aligned_apk)
    ], "Aligning APK with zipalign (4-byte page-aligned)")

    # 6. Generate debug keystore if missing
    if not keystore.exists():
        run_cmd([
            "keytool", "-genkeypair", "-v",
            "-keystore", str(keystore),
            "-alias", "androiddebugkey",
            "-keyalg", "RSA", "-keysize", "2048",
            "-validity", "10000",
            "-storepass", "android", "-keypass", "android",
            "-dname", "CN=Android Debug,O=Android,C=US"
        ], "Generating debug keystore")

    # 7. Apksigner (v1, v2, v3 schemes)
    if final_apk.exists():
        final_apk.unlink()
    run_cmd([
        "cmd.exe", "/c", str(APKSIGNER), "sign",
        "--ks", str(keystore),
        "--ks-pass", "pass:android",
        "--ks-key-alias", "androiddebugkey",
        "--key-pass", "pass:android",
        "--out", str(final_apk),
        str(aligned_apk)
    ], "Signing APK with apksigner")

    # 8. Verify APK signature
    verify_out = run_cmd([
        "cmd.exe", "/c", str(APKSIGNER), "verify",
        "-v", str(final_apk)
    ], "Verifying APK signature")

    print("\n========================================================")
    print(f"[+] APK BUILT SUCCESSFULLY!")
    print(f"[+] Output: {final_apk}")
    print(f"[+] Size:   {final_apk.stat().st_size:,} bytes")
    print("========================================================\n")

if __name__ == "__main__":
    main()
