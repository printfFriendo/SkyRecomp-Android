import json
import glob

dumped_codes = []
for p in glob.glob("build/shader_dump/dump/*.code"):
    with open(p, "rb") as f:
        dumped_codes.append((p, f.read()))

with open("build/romfs/index.json", "r") as f:
    idx = json.load(f)

with open("build/romfs/romfs.bin", "rb") as f:
    for entry in idx["files"]:
        if entry["path"].startswith("Shaders/custom/"):
            f.seek(entry["offset"])
            data = f.read(entry["size"])
            matched = False
            for p, code in dumped_codes:
                if code in data or (len(code) >= 64 and code[:64] in data):
                    print("MATCH:", entry["path"], "->", p)
                    matched = True
                    break
            if not matched:
                print("MISSING:", entry["path"])
