import struct

def spirv_rebind(w, off):
    o = list(w)
    fixed = set()
    i = 5
    while i < len(o):
        op = o[i] & 0xffff
        l = o[i] >> 16
        if not l or i + l > len(o): break
        if op == 71 and l >= 4 and o[i+2] == 34 and o[i+3] == 2:
            fixed.add(o[i+1])
        i += l
    i = 5
    while i < len(o):
        op = o[i] & 0xffff
        l = o[i] >> 16
        if not l or i + l > len(o): break
        if op == 71 and l >= 4 and o[i+2] == 33 and o[i+3] >= 1 and o[i+1] not in fixed:
            o[i+3] += off
        i += l
    return o

def spirv_strip_fsi(w):
    o = []
    o.extend(w[:5])
    i = 5
    while i < len(w):
        op = w[i] & 0xffff
        l = w[i] >> 16
        if not l or i + l > len(w): break
        a = w[i+1 : i+l]
        drop = False
        if op == 17 and (a[0] in (5363, 5378, 5372)): # CAP_PIXEL_INTERLOCK, etc
            drop = True
        if op == 10 and l >= 2:
            s = struct.pack(f'<{len(a)}I', *a).decode('latin1', 'ignore').rstrip('\x00')
            if 'SPV_EXT_fragment_shader_interlock' in s:
                drop = True
        if not drop:
            o.extend(w[i : i+l])
        i += l
    return o

# Read failing VS and FS
with open('C:/Projetos/SkywardSword-Android/build/merged_shader_cache/15f0625bf5f6dd9b55c76534b8d82cb912f94b5a8ad45116d6640f45cf9af22d.spv', 'rb') as f:
    vs_data = f.read()
vs_words = struct.unpack(f'<{len(vs_data)//4}I', vs_data)

with open('C:/Projetos/SkywardSword-Android/build/merged_shader_cache/275cc4a86a60b6faccda1fda475c75e068c4dbb6bdcc98f1a24207c353ed8c7c.spv', 'rb') as f:
    fs_data = f.read()
fs_words = struct.unpack(f'<{len(fs_data)//4}I', fs_data)

# Rebind FS bindings with off=2
fs_rebound = spirv_rebind(fs_words, 2)
# Strip FSI from FS
fs_patched = spirv_strip_fsi(fs_rebound)

with open('C:/Projetos/SkywardSword-Android/tools/vs_raw.spv', 'wb') as f:
    f.write(vs_data)
with open('C:/Projetos/SkywardSword-Android/tools/fs_raw.spv', 'wb') as f:
    f.write(fs_data)
with open('C:/Projetos/SkywardSword-Android/tools/fs_patched.spv', 'wb') as f:
    f.write(struct.pack(f'<{len(fs_patched)}I', *fs_patched))

print('Wrote vs_raw.spv, fs_raw.spv, fs_patched.spv')
