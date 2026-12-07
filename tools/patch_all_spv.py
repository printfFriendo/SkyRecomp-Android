import os
import sys
import glob
import re
import shutil
import subprocess

NDK_TOOLS = r'C:\Users\Dio\AppData\Local\Android\Sdk\ndk\28.2.13676358\shader-tools\windows-x86_64'
SPIRV_DIS = os.path.join(NDK_TOOLS, 'spirv-dis.exe')
SPIRV_AS  = os.path.join(NDK_TOOLS, 'spirv-as.exe')
SPIRV_VAL = os.path.join(NDK_TOOLS, 'spirv-val.exe')

OUT_DIR = r'C:\Projetos\SkywardSword-Android\build\shader_dump\out'
BACKUP_DIR = r'C:\Projetos\SkywardSword-Android\build\shader_dump\backup'

def patch_shader(text):
    lines = text.splitlines(keepends=True)
    new_lines = []
    uv_patches = 0
    alpha_patches = 0
    div_patches = 0
    
    # 1. Find float_1, float_0 constant ids and bool type
    m_f1 = re.search(r'(%[0-9a-zA-Z_]+)\s*=\s*OpConstant\s+%float\s+1\b', text)
    float_1_id = m_f1.group(1) if m_f1 else '%float_1'
    
    m_f0 = re.search(r'(%[0-9a-zA-Z_]+)\s*=\s*OpConstant\s+%float\s+0\b', text)
    float_0_id = m_f0.group(1) if m_f0 else None
    
    m_bool = re.search(r'(%[0-9a-zA-Z_]+)\s*=\s*OpTypeBool\b', text)
    bool_id = m_bool.group(1) if m_bool else None
    
    # 2. Find Location 0 variable and comp 3 id
    m_loc0 = re.search(r'OpDecorate\s+(%[0-9a-zA-Z_]+)\s+Location\s+0', text)
    loc0_id = m_loc0.group(1) if m_loc0 else None
    
    m_c3 = re.search(r'(%[0-9a-zA-Z_]+)\s*=\s*OpConstant\s+%(?:int|uint)\s+3\b', text)
    c3_id = m_c3.group(1) if m_c3 else None
    
    alpha_ac_id = None
    if loc0_id and c3_id:
        m_ac = re.search(r'(%[0-9a-zA-Z_]+)\s*=\s*OpAccessChain\s+%_ptr_Output_float\s+' + re.escape(loc0_id) + r'\s+' + re.escape(c3_id), text)
        if m_ac:
            alpha_ac_id = m_ac.group(1)

    i = 0
    while i < len(lines):
        line = lines[i]
        
        # Check safe division (prevent 1.0 / 0.0 -> NaN in projective texturing and scaling):
        if float_0_id and bool_id and ('OpFDiv %float ' + float_1_id) in line:
            m_div = re.search(r'(%[0-9a-zA-Z_]+)\s*=\s*OpFDiv\s+%float\s+' + re.escape(float_1_id) + r'\s+(%[0-9a-zA-Z_]+)', line)
            if m_div:
                res_id, div_id = m_div.groups()
                ord_id = f'%qord_{div_patches}'
                raw_div = f'%qdiv_{div_patches}'
                indent = ' ' * 10
                patch = (f'{indent}{ord_id} = OpFOrdNotEqual {bool_id} {div_id} {float_0_id}\n'
                         f'{indent}{raw_div} = OpFDiv %float {float_1_id} {div_id}\n'
                         f'{indent}{res_id} = OpSelect %float {ord_id} {raw_div} {float_1_id}\n')
                new_lines.append(patch)
                div_patches += 1
                i += 1
                continue
        
        # Check UV fallback bug:
        # res = OpSelect %float or2_id val_id raw_id
        if ' = OpSelect %float %' in line:
            m_sel = re.search(r'(%[0-9a-zA-Z_]+)\s*=\s*OpSelect\s+%float\s+(%[0-9a-zA-Z_]+)\s+(%[0-9a-zA-Z_]+)\s+(%[0-9a-zA-Z_]+)', line)
            if m_sel:
                res_id, cond_id, val_id, raw_id = m_sel.groups()
                found_ord = None
                for j in range(max(0, len(new_lines) - 8), len(new_lines)):
                    prev = new_lines[j]
                    if f'{cond_id} = OpLogicalOr' in prev:
                        for k in range(max(0, j - 6), j):
                            m_ord = re.search(r'(%[0-9a-zA-Z_]+)\s*=\s*OpFOrdNotEqual\s+%bool', new_lines[k])
                            if m_ord:
                                found_ord = m_ord.group(1)
                                break
                        break
                if found_ord:
                    new_line = line.replace(f'OpSelect %float {cond_id}', f'OpSelect %float {found_ord}')
                    new_lines.append(new_line)
                    uv_patches += 1
                    i += 1
                    continue
        
        # Check Alpha c5[21] store bug:
        # OpStore alpha_ac_id <val>
        if alpha_ac_id and f'OpStore {alpha_ac_id} ' in line:
            # check if previous lines loaded from fp_c5
            ctx = '\n'.join([new_lines[k] for k in range(max(0, len(new_lines) - 10), len(new_lines))])
            if 'fp_c5' in ctx:
                # Replace stored value with float_1_id
                m_store = re.search(r'OpStore\s+' + re.escape(alpha_ac_id) + r'\s+(%[0-9a-zA-Z_]+)', line)
                if m_store:
                    old_val = m_store.group(1)
                    if old_val != float_1_id:
                        new_line = line.replace(f'OpStore {alpha_ac_id} {old_val}', f'OpStore {alpha_ac_id} {float_1_id}')
                        new_lines.append(new_line)
                        alpha_patches += 1
                        i += 1
                        continue
        
        new_lines.append(line)
        i += 1

    return ''.join(new_lines), uv_patches, alpha_patches, div_patches

def main():
    os.makedirs(BACKUP_DIR, exist_ok=True)
    spv_files = sorted(glob.glob(os.path.join(OUT_DIR, '*.spv')))
    print(f'Found {len(spv_files)} SPV files in {OUT_DIR}')

    total_uv = 0
    total_alpha = 0
    total_div = 0
    patched_files = 0
    failed_files = 0

    for idx, spv in enumerate(spv_files):
        name = os.path.basename(spv)
        # Disassemble
        res_dis = subprocess.run([SPIRV_DIS, spv], capture_output=True, text=True)
        if res_dis.returncode != 0:
            print(f'[{idx+1}/{len(spv_files)}] Disassemble failed: {name}')
            failed_files += 1
            continue

        text = res_dis.stdout
        if 'OpEntryPoint Fragment' not in text:
            continue

        patched_text, n_uv, n_alpha, n_div = patch_shader(text)
        if n_uv == 0 and n_alpha == 0 and n_div == 0:
            continue

        # Backup original if not already backed up
        bk_path = os.path.join(BACKUP_DIR, name)
        if not os.path.exists(bk_path):
            shutil.copy2(spv, bk_path)

        # Assemble to temporary SPV
        tmp_spv = os.path.join(OUT_DIR, f'_tmp_{name}')
        res_as = subprocess.run([SPIRV_AS, '--target-env', 'vulkan1.1', '--preserve-numeric-ids', '-', '-o', tmp_spv],
                                input=patched_text, capture_output=True, text=True)
        if res_as.returncode != 0:
            print(f'[{idx+1}/{len(spv_files)}] Assemble FAILED for {name}: {res_as.stderr}')
            failed_files += 1
            if os.path.exists(tmp_spv): os.remove(tmp_spv)
            continue

        # Validate temporary SPV
        res_val = subprocess.run([SPIRV_VAL, '--target-env', 'vulkan1.1', tmp_spv],
                                 capture_output=True, text=True)
        if res_val.returncode != 0:
            print(f'[{idx+1}/{len(spv_files)}] Validation FAILED for {name}: {res_val.stderr}')
            failed_files += 1
            if os.path.exists(tmp_spv): os.remove(tmp_spv)
            continue

        # Replace original
        os.replace(tmp_spv, spv)
        patched_files += 1
        total_uv += n_uv
        total_alpha += n_alpha
        total_div += n_div

        if patched_files % 50 == 0 or patched_files <= 5:
            print(f'[{idx+1}/{len(spv_files)}] Patched {name}: {n_div} Div, {n_uv} UV, {n_alpha} Alpha')

    print('=== Patch Summary ===')
    print(f'Total SPVs scanned: {len(spv_files)}')
    print(f'Total Fragment shaders patched: {patched_files}')
    print(f'Total Div fixes applied: {total_div}')
    print(f'Total UV fixes applied: {total_uv}')
    print(f'Total Alpha fixes applied: {total_alpha}')
    print(f'Failures: {failed_files}')

if __name__ == '__main__':
    main()
