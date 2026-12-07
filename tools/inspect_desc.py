import struct

with open("build/Shaders.arc", "rb") as f:
    f.seek(0x1477240) # node 2099: desccache/-0hl5bEBsKG_TyaUVEGvFQ==
    data = f.read(632)

print("desccache size:", len(data))
print("desccache dwords:")
for i in range(0, min(128, len(data)), 16):
    vals = [struct.unpack_from("<I", data, i + j*4)[0] for j in range(4)]
    print(f"{hex(i):>6}: " + " ".join(f"{v:08x}" for v in vals))
