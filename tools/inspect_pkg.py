import struct

with open("build/Shaders.arc", "rb") as f:
    f.seek(0x25e40)
    data = f.read(12772)

print("Total size:", len(data))
print("Header dwords:")
for i in range(0, 0x100, 16):
    vals = [struct.unpack_from("<I", data, i + j*4)[0] for j in range(4)]
    print(f"{hex(i):>6}: " + " ".join(f"{v:08x}" for v in vals))
