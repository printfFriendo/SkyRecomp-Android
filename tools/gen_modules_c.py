#!/usr/bin/env python3
"""Generate modules.c for Skyward Sword HD Android Port."""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
BUILD = ROOT / "build"
GEN = BUILD / "generated"

def main():
    layout_data = json.loads((GEN / "layout.json").read_text())
    manifest = json.loads((BUILD / "extraction-manifest.json").read_text())
    
    linked_modules = ["main", "subsdk0", "subsdk1", "sdk"]
    
    lines = [
        '// Generated modules.c for Zelda Skyward Sword HD Android Port',
        '#include "dispatch.h"',
        '#include "host.h"',
        '#include "layout.h"',
        '',
    ]
    
    for mod in layout_data:
        name = mod["name"]
        u = name.upper()
        base = mod["base"]
        size = mod["size"]
        lines.append(f'_Static_assert(MOD_{u}_BASE == {base}ull && MOD_{u}_SIZE == {size}ull, "layout mismatch on {name}");')
        
    lines.extend([
        '',
        'const RtLayoutEntry rt_layout[] = {'
    ])
    for mod in layout_data:
        name = mod["name"]
        u = name.upper()
        lines.append(f'    {{"{name}", MOD_{u}_BASE, MOD_{u}_SIZE}},')
    lines.extend([
        '};',
        f'const int rt_layout_count = {len(layout_data)};',
        ''
    ])
    
    for mod in linked_modules:
        lines.extend([
            f'extern const uint64_t {mod}_fn_addrs[];',
            f'extern const GuestFn {mod}_fn_ptrs[];',
            f'extern const uint64_t {mod}_fn_count;',
        ])
    lines.extend([
        '',
        'int rt_linked_modules(RtModule *out, int max) {',
        '    int n = 0;'
    ])
    for mod in linked_modules:
        u = mod.upper()
        lines.append(f'    if (n < max) out[n++] = (RtModule){{"{mod}", MOD_{u}_BASE, MOD_{u}_SIZE, {mod}_fn_addrs, {mod}_fn_ptrs, {mod}_fn_count}};')
    lines.extend([
        '    return n;',
        '}',
        '',
        'const RtFileHash rt_exefs_sha256[] = {'
    ])
    for f in manifest["files"]:
        lines.append(f'    {{"{f["name"]}", "{f["sha256"]}"}},')
    lines.extend([
        '};',
        f'const int rt_exefs_sha256_count = {len(manifest["files"])};',
        '',
        'const char rt_default_exefs[] = "";',
        'const char rt_default_romfs[] = "";',
        'const char rt_default_profile[] = "";',
        'const int rt_game_version = 0;',
        'const char rt_port_version[] = "1.0.0-android";',
        ''
    ])
    
    out_file = GEN / "modules.c"
    out_file.write_text('\n'.join(lines))
    print(f"Generated: {out_file}")

if __name__ == '__main__':
    main()
