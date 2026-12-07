import subprocess
import json
import os
from pathlib import Path

def test():
    base_dir = Path("build/test_xlate")
    base_dir.mkdir(parents=True, exist_ok=True)
    
    with open("build/Shaders.arc", "rb") as f:
        f.seek(0x25e40) # first NVN program
        data = f.read(12772)
    
    # PS: control at 0x2d0, code at 0x2d0 + 0x880, length 1280, c1=1280
    ps_code = data[0x2d0 + 0x880 : 0x2d0 + 0x880 + 1280]
    # In graphics shaders, does totk_xlate expect code with or without the 0x30 header?
    # Let's check runtime/gfx_shader.c line 2123:
    # uint64_t skip = stage == GFX_STAGE_CS ? 0 : CODE_SKIP; (CODE_SKIP is 0x30)
    # write_file(code_path, code + skip, (size_t)(r->length - skip));
    ps_code_for_xlate = ps_code[0x30:]
    
    ps_code_path = base_dir / "test_ps.code"
    ps_code_path.write_bytes(ps_code_for_xlate)
    
    job = {
        "job": {
            "key": "test_ps",
            "stage": "ps",
            "debug": False,
            "code": str(ps_code_path.resolve()).replace("\\", "/"),
            "c1": "",
            "tex": {},
            "img": {},
            "attr": {},
            "fout": {},
            "shared": 0,
            "softfloat64": True,
            "sbuf_align": 64,
            "subgroup": 64,
            "gather_bias": 8
        },
        "out": str(base_dir.resolve()).replace("\\", "/")
    }
    
    batch_json = base_dir / "batch.json"
    batch_json.write_text(json.dumps([job["job"]], indent=2), encoding="utf-8")
    
    xlate_exe = Path(r"C:\Users\Dio\Desktop\Ocarina-Setup-0.2.5\ferramentas\bin\totk_xlate.exe")
    res = subprocess.run([str(xlate_exe), str(batch_json), str(base_dir)], capture_output=True, text=True)
    print("Translator stdout:", res.stdout)
    print("Translator stderr:", res.stderr)
    
    spv = base_dir / "test_ps.spv"
    res_json = base_dir / "test_ps.res.json"
    print("SPV exists:", spv.exists(), f"({spv.stat().st_size if spv.exists() else 0} bytes)")
    print("RES exists:", res_json.exists(), f"({res_json.stat().st_size if res_json.exists() else 0} bytes)")

test()
