import os
import sys
import json
import subprocess
from pathlib import Path

def main():
    base_dir = Path(r"C:\Projetos\SkywardSword-Android")
    dump_dir = base_dir / "build" / "shader_dump" / "dump"
    out_dir = base_dir / "build" / "shader_dump" / "out"
    out_dir.mkdir(parents=True, exist_ok=True)

    req_files = list(dump_dir.glob("*.req.json"))
    print(f"Found {len(req_files)} requests in {dump_dir}")

    jobs = []
    for req_path in req_files:
        try:
            with open(req_path, "r", encoding="utf-8") as f:
                data = json.load(f)
            job = data.get("job")
            if not job:
                continue
            key = job.get("key")
            code_file = dump_dir / f"{key}.code"
            if not code_file.exists():
                print(f"Missing code file: {code_file}")
                continue
            # Update code path to absolute local path
            job["code"] = str(code_file.resolve()).replace("\\", "/")
            jobs.append(job)
        except Exception as e:
            print(f"Error parsing {req_path}: {e}")

    batch_path = dump_dir.parent / "batch_all.json"
    with open(batch_path, "w", encoding="utf-8") as f:
        json.dump(jobs, f, indent=2)

    print(f"Prepared {len(jobs)} jobs in {batch_path}")

    xlate_exe = Path(r"C:\Users\Dio\Desktop\Ocarina-Setup-0.2.5\ferramentas\bin\totk_xlate.exe")
    if not xlate_exe.exists():
        print(f"Translator not found: {xlate_exe}")
        return 1

    print("Running translator...")
    res = subprocess.run([str(xlate_exe), str(batch_path), str(out_dir)], capture_output=True, text=True)
    print(res.stdout)
    if res.stderr:
        print("Translator stderr:")
        print(res.stderr[:2000])

    # Now pack all shaders into shader-cache.pack
    pack_tool = Path(r"C:\Users\Dio\Desktop\Ocarina-Setup-0.2.5\projeto\tools\pack_shader_cache.py")
    if pack_tool.exists():
        print("Packing shader cache...")
        pack_res = subprocess.run([sys.executable, str(pack_tool), str(out_dir), "--keep"], capture_output=True, text=True)
        print(pack_res.stdout)
        if pack_res.stderr:
            print(pack_res.stderr)

    pack_file = out_dir / "shader-cache.pack"
    if pack_file.exists():
        print(f"[+] Pack created successfully: {pack_file} ({pack_file.stat().st_size} bytes)")
    else:
        print("[-] Pack file not found!")

if __name__ == "__main__":
    main()
