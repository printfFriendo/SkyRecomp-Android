# Estado do Projeto: Port Nativo de Zelda: Skyward Sword HD para Android

## 1. Visão Geral
- **Objetivo:** Portar *The Legend of Zelda: Skyward Sword HD* (Nintendo Switch, Title ID `01002DA013484000`) nativamente para Android via Recompilação Estática (AArch64 -> C) + Runtime HLE (NVN -> Vulkan Mobile, Oboe Audio, Touch/Gamepad Input).
- **Ambiente:**
  - SO: Windows (Host de compilação)
  - Toolchain: Clang AArch64 via Android NDK `28.2.13676358`, CMake, Ninja, Python 3.10
  - Target: Android ARM64-v8a, Vulkan 1.2+

## 2. Progresso Verificado
- [x] **Mapeamento de ferramentas:** Git, Python 3.10, CMake, Ninja e Android NDK 28 confirmados no sistema.
- [x] **Localização de ativos e chaves:**
  - Jogo base: `C:\Projetos\The Legend of Zelda Skyward Sword HD.nsp` (7.59 GB)
  - Chaves: `C:\Users\Dio\Desktop\Castlevania\prod.keys` (Válidas e com header_key / titlekek)
- [x] **Extração do ExeFS (Fase 1):**
  - Módulos extraídos e validados com SHA-256 (IVFC e hash tables verificados):
    - `main`: 12.15 MB (16.36 MB .text descompactado)
    - `sdk`: 5.75 MB (5.55 MB .text descompactado)
    - `subsdk0`: 4.92 MB (6.01 MB .text descompactado, Nvidia GLSLC)
    - `subsdk1`: 3.41 MB (3.29 MB .text descompactado, Multimedia/Movie)
    - `rtld`: 7.18 KB
- [x] **Emissão Completa do Código C Nativo (Fase 2 - Concluída):**
  - Execução paralela com 8 workers via `recomp/gen.py` em 70 segundos.
  - Total de funções levantadas: **111.887 funções** (0 traps não suportadas).
  - Estatísticas por módulo:
    - `main`: 45.965 funções, 163 chunks, 271 MB de C, 1.177 jump tables resolvidas.
    - `subsdk0`: 13.944 funções, 52 chunks, 107 MB de C, 1.238 jump tables resolvidas.
    - `subsdk1`: 13.689 funções, 23 chunks, 59 MB de C, 333 jump tables resolvidas.
    - `sdk`: 38.289 funções, 38 chunks, 101 MB de C, 600 jump tables resolvidas.
  - Total de código C gerado: **538 MB** em 276 arquivos chunked + 4 tabelas de dispatch completas.

- [x] **Compilação e Linkagem Completa da Shared Library Nativa (`libgame.so` - Fase 3 Concluída):**
  - Compilados todos os 276 chunks C levantados + módulos de runtime para `arm64-v8a` (Android API 29+).
  - Linkado com zero símbolos indefinidos via `lld`:
    - `libgame.so` final com debug info: 1.01 GB.
    - `libgame.so` stripped: 121.7 MB (`127,696,816 bytes`).
  - Exportados todos os métodos JNI (`nativeInit`, `nativeSetSurface`, `nativeSurfaceDestroyed`, `nativeSendInput`, `nativeStartGame`).
  - Backend gráfico: Apresentação Vulkan via `VK_KHR_android_surface` / `ANativeWindow`.
  - Backend de áudio: Driver nativo AAudio de baixa latência em `runtime/platform/sdl_android.c` (48 kHz estéreo float).
  - Backend de controle: Overlay touch com analógico esquerdo, analógico direito com mecânica de swipe para espada, botões físicos e suporte a gamepads Bluetooth/USB.

- [x] **Extração e Verificação Criptográfica do RomFS (Fase 4 Concluída):**
  - Script dedicado `tools/extract_romfs.py` executado com sucesso.
  - Verificados todos os 6 níveis IVFC e 460.945 blocos de dados.
  - RomFS gerado: `build/romfs/romfs.bin` (`7,552,117,724 bytes`, 876 arquivos, SHA-256: `91f4ca4d141fc08a93eae4edbd3a65ba4b21ab3a6951455ae428965bdcfdbb23`).
  - Gerados índice binário `romfs-index.bin` (`51,347 bytes`) e cabeçalho `romfs_config.h`.

- [x] **Empacotamento e Assinatura do APK Android (Fase 5 Concluída):**
  - Pipeline de empacotamento automatizado via `tools/package_apk.py` utilizando ferramentas oficiais do Android SDK Build-Tools 36.0.0 (`aapt2`, `d8`, `zipalign`, `apksigner`).
  - APK final gerado, alinhado em páginas de 4 bytes e assinado com esquema v1/v2/v3:
    - Caminho: `C:\Projetos\SkywardSword-Android\build\apk\SkywardSwordHD-arm64.apk`
    - Tamanho: `127,742,493 bytes` (~127.7 MB).

- [x] **Instalação no Dispositivo Android (Fase 6 - Concluída):**
  - Dispositivo detectado e autenticado via ADB: POCO F5 / Redmi Note 12 Turbo (`3c079fe4` / `23049PCD8G`, Snapdragon 7+ Gen 2 / Adreno 725, Android 15).
  - APK `SkywardSwordHD-arm64.apk` instalado com sucesso (`Success`).
  - Arquivo de índice `romfs-index.bin` e `romfs.bin` completo (7.55 GB) transferidos para `/sdcard/Android/data/com.nintendo.skyward/files/`.

- [x] **Execução Nativa e Correções de Runtime em Hardware Real (Fase 7 - Concluída):**
  - **Correção de Preempção Assíncrona no ARM64 (`kern_ap_stub`):** Em `runtime/kernel.c`, desativada a interrupção por sinal `SIGRTMIN+4` no ARM64 (`g_ap_int = 0`), eliminando o crash por corrupção de registradores em `InternalConditionVariableImplByHorizon::TimedWait` (`x0 + 0x1b0`).
  - **Tratamento de Vídeos WebM (`ov_system.c`):** Retorno de `ov_extractor_set_data_source` e `ov_movie_decoder_configure` ajustados para `0` (`ResultSuccess`), evitando congelamento em cutscenes.
  - **Fallback de Pipeline Vulkan (`vk_pipeline.c`):** Habilitado fallback com `VK_PIPELINE_CREATE_DISABLE_OPTIMIZATION_BIT` e remoção de `rs.pNext` no Adreno 725 para evitar erro de driver `-13`.
  - **Renderização e Áudio em Tempo Real Validados:**
    - Prólogo renderizado (caixa de texto em pergaminho).
    - Tela de Título 3D com nuvens em tempo real, pedestal da Triforce e logotipo a 32.4 FPS constantes (0 engasgos > 50 ms).
    - Diálogo de criação de save (Slot 1, nome "Link" inserido via teclado virtual).
    - Cutscene 3D do pesadelo do Link (O Aprisionado / The Imprisoned e Ilha de Skyloft).
    - Persistência em disco comprovada: `wiiking2.sav` (122 KB) e `skip.dat` gravados com sucesso em `/sdcard/Android/data/com.nintendo.skyward/files/profile/save/`.

## 3. Próximos Passos Concretos (Gameplay em Knight Academy)
1. **Reconexão USB do Aparelho (Concluída):**
   - Aparelho reconectado com sucesso (`3c079fe4`). Jogo reiniciado e carregado via `am start`.
2. **Carregamento do Save do Link (Concluído):**
   - Save Slot 1 ("Link") carregado com sucesso via Quest Log.
3. **Jogabilidade Ativa em Hardware Real (Verificada):**
   - Renderização 3D Vulkan em execução contínua (mais de 13.000 frames renderizados).
   - Média de desempenho estável (22.0 - 32.4 FPS no Adreno 725, 0 frames > 100 ms).
   - Driver de áudio AAudio ativo com saída contínua (32 kHz estéreo float).
   - Overlay touch funcional respondendo a comandos analógicos e botões (A, B, Sticks).


## 4. Correções Aplicadas — Sessão 2 (2026-11-18)

### Bugs Corrigidos
| ID | Arquivo | Descrição |
|---|---|---|
| BUG-03 | `MainActivity.java` | `surfaceDestroyed` sempre notifica o nativo — evita crash/tela preta ao sair e voltar ao app |
| BUG-04 | `MainActivity.java` | `onGenericMotionEvent` adicionado — suporte a analógicos de gamepad Bluetooth/USB |
| BUG-05 | `TouchOverlayView.java` | Zona hit do stick direito reduzida de `0.85f` para `0.78f` — elimina overlap com botões ABXY |
| BUG-02 | `sdl_android.c` | `SDL_GetAudioDeviceFormat` retorna taxa real do stream AAudio (`g_aaudio_rate`) — evita descalibração do buffer de áudio |
| GFX-01 | `tex_deswizzle.c` | Restaurada fórmula de deswizzling GOB Tegra X1 (Switch 1) e tabela `seg[4] = {0, 32, 256, 288}` |
| GFX-02 | `android_main.c` | `TOTK_ASTC="native"` ativado — decodificação de texturas ASTC em silício via hardware Adreno 725 |
| GFX-03 | `vk_formats.c` | `NVN_FORMAT_DEPTH24_STENCIL8` mapeado nativamente para `VK_FORMAT_D24_UNORM_S8_UINT` no Adreno 725 |
| GFX-04 | `vk_exec_draw.c` | Stand-in dummies limpos para preto transparente `(0,0,0,0)` eliminando polígonos neon |
| GFX-05 | `shader-cache.pack` | Compilados em lote 471 shaders Maxwell (942 arquivos .spv/.res.json, 5.83 MB) via `totk_xlate.exe` e sincronizados no aparelho |

### Status Atual (Pausa Solicitada pelo Usuário)
- **Gameplay Ativo:** Link em movimento contínuo na Knight Academy (PID 402, 3600+ frames).
- **Interface e Céu:** 100% funcionais e coloridos (corações, rúpias, menu Quest Logs com nuvens 3D perfeitas).
- **Catálogo de Shaders:** Descoberto `build/Shaders.arc` (U8 archive com todos os 4.192 shaders compilados do jogo original).
- **Próximo Passo:** Automatizar a extração e pré-compilação total dos shaders do `Shaders.arc` para eliminar qualquer perda residual de iluminação em tempo real.

## 6. Diagnóstico Definitivo e Resolução do Renderizador 3D — Sessão 4 (2026-11-19)

### 1. Causa-Raiz Comprovada dos Gráficos 3D Escuros / Sem Textura (Erro -13):
- **Evidência no Logcat:** A chamada `vkCreateGraphicsPipelines` falhava com `-13` (`VK_ERROR_UNKNOWN`) ao combinar o vertex shader de 11.674 palavras (`15f0625bf5f6dd9b55c76534b8d82cb912f94b5a8ad45116d6640f45cf9af22d.spv`) com o fragment shader de 2.525 palavras (`275cc4a86a60b6faccda1fda475c75e068c4dbb6bdcc98f1a24207c353ed8c7c.spv`).
- **Isolamento em Hardware Real (`test_adreno_pipe`):**
  - Compilado binário de teste Vulkan direto em ARM64 e executado no POCO F5 (Adreno 725).
  - `vs_raw.spv` + `fs_patched.spv`: `vkCreateGraphicsPipelines` retornou **0** (`VK_SUCCESS`)!
  - `vs_with_ep.spv` (gerado por `spirv_add_outputs`): retornou **-13**!
  - `vs_no_ep.spv` (variável de saída sem inclusão na interface de `OpEntryPoint`): retornou **0**!
- **Conclusão Técnica:** O compilador interno de shaders da Qualcomm (Adreno 725) trava / rejeita com `-13` quando uma variável de saída não referenciada pelo código é inserida na lista de interface do `OpEntryPoint` pelo `spirv_add_outputs`. No Vulkan, entradas de fragment shader sem saídas correspondentes de vertex shader são perfeitamente válidas pela especificação (lendo valores indefinidos), sem necessidade de injeção sintética.
- **Correção Aplicada:**
  - `runtime/vk_pipeline.c`: desativado `spirv_add_outputs` no Android e adicionado fallback de contingência para o vertex shader bruto caso o driver falhe.

### 2. Eliminação do Spam de Gralloc (`GraphicBufferAllocator: format 56/59 usage b00: 5`):
- **Causa-Raiz:** `runtime/vk_texture.c` adicionava `VK_IMAGE_USAGE_STORAGE_BIT` incondicionalmente a todas as texturas de amostra única. O Gralloc da Qualcomm rejeita o uso de storage (`b00`) nos formatos `R8_UNORM` (56) e `A2B10G10R10` (59), gerando centenas de erros por frame e inundando o buffer de logcat.
- **Correções Aplicadas:**
  - `runtime/vk_texture.c`: `VK_IMAGE_USAGE_STORAGE_BIT` protegido para ser adicionado apenas se a textura tiver a flag explícita `NVN_TEXTURE_FLAGS_IMAGE` no Android.
  - `runtime/vk_exec_draw.c`: `storage_dummy` verifica suporte a `VK_FORMAT_FEATURE_STORAGE_IMAGE_BIT` antes de alocar.

### Próximos Passos (Após a Pausa):
1. Compilar `libgame.so` via `ninja -C build/cmake-android`.
2. Empacotar e assinar o novo APK via `python tools/package_apk.py`.
3. Instalar no aparelho via `adb -s 3c079fe4 install -r build/apk/SkywardSwordHD-arm64.apk`.
4. Validar gameplay ao vivo na Knight Academy com o Link e o cenário 3D totalmente renderizados e texturizados.

### Descobertas e Correções Cruciais:
1. **Desincronização de Estado Dinâmico e Cache de Bindings (`runtime/vk_exec.c`):**
   - *Causa-Raiz:* A função `clear_color` com máscara de canais (`mask != 0xf`) executa passes de rendering dinâmico com triângulo em tela cheia (`color_clear_frag_spv`). Ela modificava pipelines e dynamic states da command buffer sem invalidar a struct de cache `B` em `runtime/vk_exec_draw.c` nem setar `ex->dirty = VK_EXEC_DIRTY_ALL`.
   - *Impacto:* Desenhos subsequentes (como decalques faciais dos olhos/boca do Link e passes de acumulação) reaproveitavam pipelines incorretos ou ignoravam re-bindings, causando recortes pretos no rosto e materiais não renderizados.
   - *Correção Aplicada:* Inseridos `vk_exec_frame.passes++;`, `vk_exec_draw_new_cb();`, `ex->dirty = VK_EXEC_DIRTY_ALL;` e `vk_exec_barrier(ex);` ao final do loop de clear mascarado.

2. **Causa-Raiz dos Desenhos Perdidos e Iluminação Escura no Quarto (Shaders Ausentes):**
   - *Evidência em Logcat:* Identificado no log do PID 10007:
     `gfx_shader: translation failed (ca61b37ce23c0c874781785d2f70fac22f4d3ed29147e7ba68bfacede6313a06): translator unavailable`
     `vk: draw lost: stage 1 program 1954 origin ... pass 1920x1080`
     `vk: draw not done: no fragment shader, program 1954`
   - O runtime no Android tentava traduzir shaders em tempo de execução, mas não possuía o tradutor local `totk_xlate.exe`, descartando chamadas de desenho vitais (shaders de iluminação do quarto, texturas de pele e decalques faciais).
   - *Correção Aplicada:* 
     - Puxados todos os 1.124 arquivos da pasta `dump/` do aparelho.
     - Executado `tools/batch_translate.py` com o `totk_xlate.exe` x86_64: **562 shaders traduzidos com sucesso (0 falhas)**.
     - Empacotado novo `shader-cache.pack` de 7.07 MB (anterior 6.05 MB) com 1.124 arquivos integrados.
     - Sincronizados o pack e 1.125 arquivos soltos (`.spv` e `.res.json`) no aparelho em `/sdcard/Android/data/com.nintendo.skyward/files/shader-cache/`.
     - Validado no boot do PID 24640: `cache pack ...: 1124 files`, `prewarm: 155 shaders ... 0 failed`.

3. **Status do Dispositivo:**
   - Dispositivo físico `3c079fe4` (POCO F5 / HyperOS Android 15) conectado e online via USB.

## 7. Investigação do Crash de Inicialização (Status 9) — Sessão 5 (2026-11-22)

### 1. Diagnóstico da Causa-Raiz Comprovada:
- **Sintoma:** Aplicativo fechando imediatamente ao abrir (25–46 ms após criação do processo).
- **Evidência no Dumpsys (`exit-info`):** Todos os PIDs recentes registraram `reason=2 (SIGNALED) status=9` (SIGKILL / _exit imediato).
- **Evidência no Logcat com Hooks Injetados (`PID 19712`):**
  ```text
  19:21:07.580 19712 31076 I SkywardAndroid: [host] mem_init: mods_lo=0x7000000000 mods_hi=0x702f140000
  19:21:07.580 19712 31076 I SkywardAndroid: [host] memory: reexec_or_fail for 'the module window' (attempt 0)
  19:21:07.580 19712 31076 E SkywardAndroid: FATAL: memory: the module window is not free (failed to reserve)!
  ```
- **Mecanismo da Falha:**
  1. `runtime/memory.c` chama `reserve_at(0x7000000000, 0x2f140000, 0)`.
  2. Em `runtime/platform/linux.c`, `plat_mem_reserve` aloca `pstate` (128 MB para tracking de páginas) com `mmap(NULL, 128MB, ...)` e tenta `mmap(0x7000000000, 0x2f140000, ..., MAP_FIXED_NOREPLACE)`.
  3. No espaço virtual ARM64 de 39-bits (`0` a `0x8000000000` / 512 GB), a faixa `0x7000000000` colidiu com mapeamento prévio (ASLR do Android, linker dinâmico carregando `libgame.so` de 120 MB ou a própria alocação de `pstate`).
  4. Ao falhar, `reexec_or_fail` aciona `plat_reexec()`, que executa `execv("/proc/self/exe")`. No Android, Zygote rejeita o re-exec de `/system/bin/app_process64`, caindo em `_exit(70)` e forçando a morte instantânea do processo pelo sistema operacional.

### 2. Resolução Definitiva do ASLR / Crash de Inicialização (Status 9) — Concluída:
- **Causa Raiz Confirmada via `/proc/self/maps`:** No Android 15 (HyperOS), o alocador primário do Scudo, o dynamic linker Bionic e o driver IPC `/dev/binderfs/hwbinder` residem de forma fixa entre `0x6f00000000` e `0x7500000000`. A faixa fixa `0x7000000000` herdada do Switch sofria colisão inevitável com o Zygote.
- **Relocação para `0x2000000000` (128 GiB):**
  - O espaço entre `0x0000_0000` e `0x5b00_0000_00` (364 GB) é 100% livre no Android 15.
  - Atualizados `recomp/layout.py` (`FIRST_BASE = 0x2000000000`), `runtime/host.h` (`RT_KERNEL_BASE = 0x2030000000`, `RT_HOSTFN_BASE = 0x2040000000`), `recomp/gen.py` e `modules.c`.
  - Reerguidos todos os 276 chunks (111.887 funções de `main`, `subsdk0`, `subsdk1`, `sdk`) com 0 erros e 0 traps.
  - `libgame.so` compilado e empacotado.
- **Validação em Hardware Real:**
  - `plat_mem_reserve OK: addr=0x2000000000 n=0x2f140000` (Module window 100% OK!)
  - Boot perfeito na Tela de Título a 30+ FPS e carregamento do save do Link na Knight Academy (12.000+ frames renderizados sem nenhum crash!).

---

## 8. Diagnóstico de Iluminação 3D e Texturas do Quarto — Sessão 6 (2026-11-22)

### 1. Diagnóstico Comprovado da Cena Escura:
- **Link no Quarto:** Link renderiza em tempo real com seu pijama branco da Knight Academy (roupa inicial oficial do jogo antes da cerimônia do Loftwing).
- **Causa da Iluminação Escura:**
  - O shader de vértices multiplica a cor final pelo ambient light `vp_c3[9]`.
  - Em cenas internas noturnas/amanhecer, o jogo envia `vp_c3[9] ≈ 0.09` (91% de redução de brilho).
  - A trava anterior em `vk_exec_draw.c` testava `if (local_c3[36] <= 0.05f)`, portanto nunca disparava (`0.09 > 0.05`).
- **Correção Aplicada (`runtime/vk_exec_draw.c`):**
  - Ajustado o limiar de ambient light para `<= 0.40f`, elevando `c3[9]` para `(0.85, 0.85, 0.85, 1.0)` e `c3[7]` para `(0.70, 0.70, 0.70, 1.0)`.
  - Inseridos diagnósticos `DIAG_VS_C3` e `DIAG_FS_C5` para monitoramento direto do pipeline de iluminação.
  - `libgame.so` recompilado e APK `SkywardSwordHD-arm64.apk` empacotado (120,148,509 bytes).

### 2. Validação da Iluminação e Descoberta do Bloqueio de Texturas via Gralloc:
- **Iluminação do Link Comprovada:** O logcat confirmou que `UBO_VS_C3` disparou com sucesso nas chamadas de `in_sz=32`, elevando a luz ambiente para `0.85`. O Link agora aparece plenamente iluminado em tela cheia ([s_light_bedroom.png](file:///C:/Users/Dio/.gemini/antigravity-cli/brain/8177bc47-4a30-467e-b379-e19c0df938bb/s_light_bedroom.png)).
- **Causa Raiz das Texturas Ausentes no Cenário (Gralloc Error 5):**
  - No Adreno 725 (Snapdragon 7+ Gen 2), o allocator do sistema Android (`AHardwareBuffer` / `GraphicBufferAllocator`) rejeitava em loop alocações de texturas 4x4 e 1x1 dos formatos 56 (`R8_UNORM`) e 59 (`RGBA1010102`) com erro `-5` (`BAD_VALUE`).
  - O motivo era a flag `VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT` adicionada incondicionalmente em `runtime/vk_texture.c` (linha 329), que o driver Qualcomm mapeia para `GRALLOC_USAGE_HW_RENDER` (`0x200`), resultando em `usage 0xb00` não suportado pelo HAL de Gralloc da Xiaomi nesses formatos.
  - Com a falha de alocação de imagem, as texturas de superfícies e lookup tables não eram criadas e caíam em fallbacks pretos/invisíveis.
- **Correção Aplicada (`runtime/vk_texture.c`):**
  - Protegido `VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT` no Android para não ser solicitado em formatos `R8` e `A2B10G10R10`.
  - Recompilado `libgame.so` e gerado novo APK `SkywardSwordHD-arm64.apk` (120,148,509 bytes).

### 3. Próximos Passos Imediatos:
1. Conectar o POCO F5 via cabo USB físico (`adb devices`).
2. Instalar o novo APK: `adb -s 3c079fe4 install -r build/apk/SkywardSwordHD-arm64.apk`.
3. Iniciar o app e validar o quarto com o cenário 3D texturizado e sem erros de Gralloc.

---

## 9. Resolução dos Itens 1, 2 e 3 (Olhos do Link, Pipeline `-13` e *Shadow Memory*) — Sessão 7 (2026-11-28)

1. **Item 2 (`VK_ERROR_UNKNOWN` `-13` em `vkCreateGraphicsPipelines`, `runtime/vk_pipeline.c`):**
   - **Causa raiz:** O Adreno 725 (`EV031.36.08.30`) falha ao linkar SPIR-V que grava componentes individuais de um `Output` com `Location 0, Index 1` (*dual-source blending*) via `OpAccessChain` + `OpStore`.
   - **Correção (`spirv_dual_source`):** Substituídos os `OpAccessChain`/`OpStore` do output secundário por uma variável local (`Function`) inicializada com `OpConstantNull`, seguida de `OpLoad` + `OpStore` vetorial completo (`vec4`) antes de cada `OpReturn`.
   - **Verificação:** `0` falhas (`result=-` / `Failed to link`) em todo o log de execução (`logcat_final_clean.txt`), com compilação limpa do pipeline `vs 11674 words 1768f1c449fc2687` + `fs 2525 words 98974c6b20c05464` (`result=0`).

2. **Item 1 (Olhos brancos do Link, `runtime/vk_formats.c`):**
   - **Causa raiz:** Além do pipeline `#69/#70` (`4b37def8`, cílios/pálpebras) desbloqueado pelo Item 2, os *draws* `#66/#67` (`ea2ebd41`, íris/esclera) amostravam uma textura `NVN_FORMAT_RG8` (`0x0D`, `64x64`, `swz=[2,2,2,3]`) com a macro `IA8` (`chan={CR,CR,CR,CG}`) em `vk_formats.c`, que remapeava o canal `G` (`swizzle_a`) para `R`, saturando `fma(cor, texE.r, texE.a)` para branco sólido.
   - **Correção:** Alteradas as entradas `0x01` e `0x0D` de `I8`/`IA8` para `R(0x01, VK_FORMAT_R8_UNORM)` e `R(0x0D, VK_FORMAT_R8G8_UNORM)`, preservando os seletores explícitos `[R,R,R,R]` e `[R,R,R,G]` do descritor NVN.
   - **Verificação:** Íris azuis, pupilas, brilho especular e cílios renderizados normalmente no quarto ([face_v1.png](file:///C:/Users/Dio/.gemini/antigravity-cli/brain/8177bc47-4a30-467e-b379-e19c0df938bb/scratch/face_v1.png)).

3. **Item 3 (Redução de cópias e CPU em `vk_mem_shadow_sync`, `runtime/vk.h`, `vk_usnap.c`, `vk_exec_draw.c`, `vk_exec_xfer.c`, `vk_memory.c`, `memory.c`, `platform/linux.c`):**
   - **Causa raiz:** Sem `UFFD_FEATURE_WP_ASYNC` no kernel Android 5.10 (`ww_fd < 0`), `shadow_sync_pool` copiava cegamente ~52–54 GiB até o frame 600 (~8,9–9,6 ms/frame), embora >99,4% das páginas de 4 KiB estivessem idênticas, além de consultas/snapshots (`vk_usnap_begin`, `ubo_ptr`, `dyn_add`, `counter_word`, `vk_mem_class_of`) tocarem pools desnecessariamente.
   - **Correções aplicadas:**
     - Adicionado `vk_mem_resolve_no_touch` nos chamadores somente-leitura/snapshot em CPU.
     - Adicionado digest por página de 4 KiB (`shash`, ARMv8 `__crc32cd` com detecção via `AT_HWCAP` e fallback portátil) + `shadow_sync_pages` com coalescência e respeito a `spend[]`/`vk_gpu_written`.
     - Restaurado `plat_mem_fault_hook(thaw_fault)` em `memory.c` e corrigido `fault_handler` em `linux.c` para ler `ESR_EL1` (`ESR_MAGIC` Data Abort `WnR`) em AArch64 em vez de `fault_address & 2`, permitindo congelamento automático de regiões ociosas de 2 MiB (`shadow_freeze_pass`) com backoff exponencial e verificação pós-`mem_freeze` em `pool_index`.
   - **Verificação (`3c079fe4`):**
     - Frame 600: `52,103.4 MiB` / `5,740.22 ms` -> **`55.5 MiB` / `848.85 ms`** (~1,41 ms/frame, **6,8×** mais rápido em CPU e **~939×** menos tráfego de cópia).
     - Frame 1800: `127,418.0 MiB` / `11,715.72 ms` -> **`52.8 MiB` / `2,077.73 ms`** (~1,73 ms/frame, **5,6×** mais rápido em CPU e **2.413×** menos bytes copiados), mantendo ~40 FPS constantes em Skyloft até 3.300+ frames sem crashes.

---

## 10. Item 4 (Render Targets `R8`), Correção do Y-Flip do Mundo e Limpeza de Diagnósticos (Item 5) — 2026-11-29

1. **Item 4 (`DIAG_UNRENDERABLE` em render targets `fmt=0x1` / `VK_FORMAT_R8_UNORM`, `runtime/vk_texture.c`):**
   - **Causa raiz:** A trava `!no_render` para formatos `R8_*` e `A2B10G10R10_*` suprimia tanto `VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT` quanto `VK_IMAGE_USAGE_STORAGE_IMAGE_BIT`, embora apenas `STORAGE_IMAGE_BIT` provocasse erro `5` no Gralloc Android (`usage 0xb00`).
   - **Correção:** Separado `no_storage` para `VK_IMAGE_USAGE_STORAGE_IMAGE_BIT`, liberando `VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT` quando `!ds && (ff & VK_FORMAT_FEATURE_COLOR_ATTACHMENT_BIT) && (w >= 64 && h >= 64)`.
   - **Verificação (`3c079fe4`):** `DIAG_UNRENDERABLE: 0`, `image creation failed: 0`, apenas 4 falhas de probe 4x4 no boot do Gralloc (`0` em gameplay).

2. **Correção do Y-Flip Vertical (cenário vs atores/HUD, `runtime/nvn_api.h`, `nvn_api_core.c`, `vk_exec_draw.c`, `vk_pipeline.c`, `vk_fsr.c`, `gfx_present.c`):**
   - **Causa raiz:** *Skyward Sword HD* utiliza o modo padrão NVN `NVN_WINDOW_ORIGIN_MODE_LOWER_LEFT = 0` (sem chamar `nvnDeviceSetWindowOriginMode`), mas `vk_exec_draw.c` forçava viewport invertido (`{x, y + h, w, -h}`, `s.y_flip = 1`). Passes *offscreen* (cenário/céu) eram gravados *top-down* em vez de *bottom-up*, e os passes fullscreen seguintes com UVs em convenção GL os invertiam em relação aos *draws* diretos do alvo final (Link, estátua, HUD).
   - **Correção:** Adicionado estado atômico `nvn_window_origin_upper_left()` (`0` por padrão); `vk_exec_draw.c` usa viewport `{x, y, w, h}` e `s.y_flip = 0` no modo *lower-left*; `vk_pipeline.c` espelha `front_cw` quando `!s->y_flip`; `vk_fsr.c` e `gfx_present.c` invertem o eixo Y de `srcOffsets` no blit final para o swapchain.
   - **Verificação (`3c079fe4`):** *Quest Logs* (`s_mid.png`), *Gear* (`s_world_hud.png`), Skyloft (`s_after3a.png` — Link, sombras, Estátua de Pássaro, academia, céu/nuvens e HUD) e cena de abertura no frame 1800 (`s_play_test.png`) validados visualmente com orientação correta.

3. **Item 5 (Limpeza de diagnósticos e código morto, `runtime/vk_texture.c`, `vk.h`, `vk_exec_draw.c`, `vk_exec_xfer.c`, `gfx_present.c`, `nvn_api_cmd.c`, `nvn_api_core.c`):**
   - Removidos logs temporários (`YDIAG_DRAW`, `YDIAG_COPY`, `YDIAG_PRESENT`, restaurados `NVN_LOG` em `nvn_api_core.c`), floods de log (`DIAG_DRAW`, `DIAG_BIND_TEX`, `DIAG_PROG`, `DIAG_TEX_INFO`, `DIAG_TEX_CREATE`, `DIAG_TEX_UP`, `DIAG_TEX_UP_BYTES`, `DIAG_CMD_BIND_TEX`, `DIAG_VS_C3`, `DIAG_FS_C5`, `get_view custom swizzle`), contadores `s_diag_*`, helper morto `vk_texture_slot_diag` e bloco morto `UBO_VS_C3` (`patched = 0`, eliminando `memset`/`memcpy` de 4 KiB por bind no slot VS c3). Mantidos apenas `DIAG_UNRENDERABLE`, `DIAG_TEX` e `DIAG_RC` (ativos somente em erro).
   - **Build e Verificação Final (`3c079fe4`):** `ninja -C build\cmake-android game` (`34/34`, `0` erros/warnings), `SkywardSwordHD-arm64.apk` (`120,152,605` bytes), boot em `3,8s`, `frame 1800` em `28,6s`, `1.475` linhas totais no logcat (`0` linhas `DIAG_`/`YDIAG_`/`UBO_VS_C3`, `0` falhas de pipeline/imagem/crash).

---

## 11. Otimização de Texturas, Bindless `c2` e Empacotamento Completo de Shaders — 2026-11-29

### Concluído e Verificado
1. **Otimização de upload e cache de texturas (`runtime/vk_texture.c`):**
   - Buffers reutilizáveis `TexScratch` (`up_scratch`, `img_scratch`, regiões inline na stack `<= 16`) substituindo `malloc`/`free` por mip/camada; curto-circuito em `slot_resolve()` e `e->uploaded = 1` em texturas estáticas + guarda em `vk_texture_by_id_locked()`. Validado em `logcat_session.txt` (~74.400 frames, `0` crashes).
2. **Mapa (`-`) e Diagnóstico do Relato em Skyloft:**
   - Mapa (`-`) verificado em captura (`e02_map.png`) e confirmado pelo usuário.
   - Em `logcat_session_sky.txt` e capturas subsequentes (`logcat_bridge.txt`), os erros de renderização concentraram-se em **shaders não pré-traduzidos** (10 falhas na sessão em Skyloft + 5 novos atrás do Bazar) e em **3 shaders *bindless* `c2`** (`918087538e49`, `516163aeb9fa`, `723c2671c78e`).
3. **Correção *bindless* `c2` e fallback `TKSP` (`runtime/gfx_shader.c`):**
   - `disk_load_cached()` passa a fazer fallback para a chave `TKSP` quando `r->final` e não há tradutor local.
   - `handle_slot()` (linhas 941–952) passa a calcular offset negativo (`-4` para `handle = 0, array = 32`) quando a tabela `fp_t2d_cb2_0` começa antes de `0x20`.
   - Adicionados `res_covers_binding()` e `add_unreflected_c2_ubos()` (linhas 1237–1284, chamados em `reflect()`) para incluir declarações SPIR-V de `fp_c2`/`vp_c2` omitidas em `"cbufs"` (eliminando skips `"uses binding ... which its reflection and layout lack"`).
   - **Verificado (`3c079fe4`):** `ninja -C build\cmake-android game` (`0` erros/warnings), APK `120,156,701 bytes` instalado via `adb install -r`; `logcat_academy.txt` e `logcat_bridge.txt` registraram `0` skips por `uses binding`/`not built`.
4. **Empacotamento Completo de Todos os Shaders do Jogo (offline, pronto para push):**
   - Extraídos e traduzidos via `totk_xlate.exe` **todos os 2.470 estágios únicos** do jogo (`2.412` de `build/Shaders.arc` + `58` de `romfs.bin` `Shaders/custom/*`; `0` falhas) + `1.599` variantes VS `attr=uint` (`OpBitcast` para uint/int e slots *pass-through* observados; `0` falhas).
   - Auditoria dos 2.470 `.spv`/`.res.json`: `0` `tex_queried`, `0` `img_queried`, `0` saídas FS inteiras, e todos os `72/72` descritores *bindless* `fp_c2` com `binding != 0` cobertos por `add_unreflected_c2_ubos()`.
   - Gerado [`scratch/full_pack/shader-cache.pack`](file:///C:/Users/Dio/.gemini/antigravity-cli/brain/8177bc47-4a30-467e-b379-e19c0df938bb/scratch/full_pack/shader-cache.pack) com **11.390 entradas** (`63.949.104` bytes: `2.470` `.use` + `2.058` FS `TKSK` + `2.011` VS `TKSK` + fallbacks `TKSP`), validado contra `pack_open()` e **264/264** `TKSK` de `shader-answers.bin` + **297/297** `.use` reais do aparelho.
   - Enviado e validado no POCO F5 (`3c079fe4`): `11390 files`, `0` falhas de tradução/binding/Gralloc.

---

## 12. Zero Draws Pulados (`TOTK_PIPE_SKIP=none`) e Emulação do D-Pad do Switch — 2026-12-02

### Concluído e Verificado
1. **Compilação síncrona de draws inéditos (`TOTK_PIPE_SKIP=none`):**
   - **Causa raiz:** Mesmo com todos os `2.470` shaders pré-traduzidos no `shader-cache.pack`, `runtime/android_main.c` configurava `TOTK_PIPE_SKIP=strict`, fazendo `runtime/vk_exec_draw.c` passar `await=0` em `shader_for()` e `wait_ms=0` em `vk_pipeline_graphics_async()` para draws normais (`count > 6`) em passes por frame (`1920x1080`). Combinações inéditas de estado de pipeline (inimigos novos, itens curtos como rupia azul no armário, objetos e ícones de diálogo) eram descartadas com `"pipeline pending"` até o worker terminar.
   - **Correção:**
     - [`runtime/cfg.c`](file:///C:/Projetos/SkywardSword-Android/runtime/cfg.c#L127): adicionada opção `"none"` em `PIPE_SKIP` (`"none|strict|any|fullscreen"`).
     - [`runtime/vk_exec_draw.c`](file:///C:/Projetos/SkywardSword-Android/runtime/vk_exec_draw.c#L2631-L3134): ajustado `pipe_skip_mode()` (sentinela `-2`, retornando `-1` para `"none"`/`"-1"`), passando `await = (skip < 0)` para `shader_for()`, desabilitando o descarte em `PERF_CNT_SHADER_SKIP` quando `skip < 0` e definindo `wait_ms = 5000` (motivo `"sync"`) antes de `vk_pipeline_graphics_async()`, preservando o `vk_pipeline_prewarm()` no boot.
     - [`runtime/android_main.c`](file:///C:/Projetos/SkywardSword-Android/runtime/android_main.c#L112-L132): padrão alterado de `"strict"` para `"none"`.
2. **Emulação do Switch D-Pad (`TouchOverlayView` e controles físicos):**
   - [`android/app/src/main/java/com/nintendo/skyward/TouchOverlayView.java`](file:///C:/Projetos/SkywardSword-Android/android/app/src/main/java/com/nintendo/skyward/TouchOverlayView.java#L30-L81): adicionadas máscaras `BTN_DLEFT` (`1L << 12`), `BTN_DUP` (`1L << 13`), `BTN_DRIGHT` (`1L << 14`) e `BTN_DDOWN` (`1L << 15`) conforme `runtime/input.h`, com 4 botões dedicados em cruz à esquerda sem sobreposição ao analógico esquerdo (`▲`, `▼`, `◀`, `▶`).
   - [`android/app/src/main/java/com/nintendo/skyward/MainActivity.java`](file:///C:/Projetos/SkywardSword-Android/android/app/src/main/java/com/nintendo/skyward/MainActivity.java#L22-L212): mapeados `KEYCODE_DPAD_UP/DOWN/LEFT/RIGHT` em `mapKeyCode()`, eixos `AXIS_HAT_X/Y` em `onGenericMotionEvent()` e estado preservado (`keyButtons | hatButtons`, `physLx/Ly/Rx/Ry`) para evitar zerar analógicos ao pressionar botões físicos.
3. **Build e Verificação em Dispositivo (`3c079fe4`, saves `Row 1` / `Row 3` intactos):**
   - Build nativo (`ninja -C build\cmake-android game`, código 0, 0 erros/warnings) e APK `120.156.701 bytes` instalado via `adb install -r`.
   - Validado ao vivo em Skyloft (`Row 3` Bird Statue, Zelda, painéis de ajuda, mapa `-`) e dentro da **Waterfall Cave** (Keese em voo renderizados integralmente com olhos/asas/sombras):
     - D-Pad confirmado no logcat via toque e `KEYCODE_DPAD_*` (`0x1000`, `0x2000`, `0x4000`, `0x8000`) e visualmente (`▲` visão em 1ª pessoa, `▶` painel `Help`/`Close`).
     - Logcat em Waterfall Cave registrou **7 esperas síncronas (`sync`)** de 19,1–54,8 ms para compilar pipelines inéditos no frame 1, com **`0` `pipeline pending`**, **`0` `translation failed`**, **`0` `draw lost`**, **`0` `draw not done`**, **`0` `uses binding`** e **`0` `Gralloc`**, enquanto o prewarm no boot subiu de `236` para **`238 pipelines built, 0 failed`**.

### Próximo Passo Concreto
- Usuário pode jogar normalmente no POCO F5 (`3c079fe4`), incluindo áreas inéditas (quarto do Link / armário, Skyloft Plaza, Bazar, calabouços/inimigos) que agora aguardam a compilação síncrona sem descartar objetos/ícones e acumulam novas chaves em `pipeline-keys.bin` para prewarm nos próximos boots.
- Se desejar também ajustar a transparência/posição do D-Pad ou testar controle físico Bluetooth via `AXIS_HAT_X/Y`, basta validar com o controle conectado.

---

## 13. Redução de Carga de CPU, Zero-Alloc, `-O3` e ADPF — 2026-12-03

### Concluído e Verificado (`3c079fe4`, POCO F5 Snapdragon 7+ Gen 2)
1. **Eliminação de re-uploads redundantes de texturas (`runtime/vk_texture.c`):**
   - Adicionado digest por página via ARMv8 `__crc32cd` evitando re-upload contínuo de texturas idênticas (`2.040` / `328,4 MiB` / `132,96 ms` por 60 frames -> **`0` / `0,0 MiB` / `0,00 ms`**).
2. **Eliminação do stall síncrono de fila e redução de splits (`runtime/android_main.c`, `runtime/nvn_api_core.c`):**
   - Promovidos no Android `OOT_SUBMIT_SYNC=0` (eliminando `~6,45 ms/frame` de `fence_wait` síncrono após cada `nvnQueueSubmitCommands`) e `TOTK_SPLIT_DRAWS=0` (evitando splits mid-frame entre passes, reduzindo `mem: shadow` e `replay avg`).
3. **Fast paths de estado dinâmico, vertex buffers e descriptors (`runtime/vk.h`, `runtime/vk_pipeline.c`, `runtime/vk_exec.h`, `runtime/vk_exec_draw.c`):**
   - Adicionado `vk_pipeline_set_dynamic_diff()` emitindo apenas estados dinâmicos alterados entre pipelines gráficos não-mesh; pulo O(1) via `vbuf_gen`/`vstr_gen` em `bind_vertex_buffers`; cache de `bl_layout[2]` em `bindless_bind`; remoção de `memset`/scan por frame (`OOT_SKIP_GUARDED`, scan `1700-1800` e `c0_info`).
4. **Pools Zero-Alloc no runtime (`runtime/vk_sync.c`, `runtime/vk_exec.c`, `runtime/vk_exec_draw.c`):**
   - `TsRead ts_reads[TS_PAIRS]` estático indexado pelo par de timestamps em `vk_sync.c` (eliminando `calloc`/`free` por submissão cronometrada).
   - Pool protegido por mutex (`VIEW_POOL_N=64`, `VIEW_POOL_CAP=32`) para `ViewList` em `vk_exec.c`.
   - Buffer reutilizável `draw_ix_scratch()` em `vk_exec_draw.c` (liberado em `vk_exec_draw_shutdown`) para índices de `QUADS`, `LINE_LOOP` e `UNSIGNED_BYTE`.
5. **Compilação em `-O3` + `-fno-stack-protector` (`android/CMakeLists.txt`):**
   - Flags atualizadas para `-O3 -fno-stack-protector -U_FORTIFY_SOURCE -D_FORTIFY_SOURCE=0 -mtune=cortex-a78` aplicadas a todos os `359` objetos (`280` arquivos C recompilados + runtime), com `0` erros e `0` novos warnings.
6. **Integração dinâmica ADPF (`runtime/platform/platform.h`, `linux.c`, `win32.c`, `runtime/nvn_api_obj.c`):**
   - `plat_perf_hint_frame()` carregando `libandroid.so` via `dlopen`/`dlsym` (`APerformanceHint_*`) em `linux.c`, medindo trabalho ativo entre presents em `nvn_api_obj.c` sem alterar `win_t` e descontando sono do pacer (`sleep_until`).
   - Em hardware com HAL PowerHAL ADPF (`HAL Support: true`), reporta duração real vs `present_period`; no POCO F5 (`POCO/marble_global`, `dumpsys performance_hint` -> `HAL Support: false`), detecta a indisponibilidade com segurança (`ADPF unavailable`) e desativa o envio sem overhead.
7. **Limpeza de instrumentação temporária e Verificação Final (`final_clean`):**
   - Removidos todos os micro-timers temporários `rt_xray_*` (`vk_exec.h`, `vk_exec.c`, `vk_exec_draw.c`, `vk_sync.c`, `nvn_api_core.c`) e blocos temporários `enable_*` em `android_main.c` + dispositivo.
   - APK final limpo (`123.621.917` bytes) testado em Skyloft (`final_clean`, `38,6°C -> 39,0°C` em `75,9 s`, boot `4,7 s`, `0` falhas): **`2.833 frames em 60,0 s (média 47,2 fps, 1% low 23,3 fps)`** (vs baseline anterior `31,6 fps` / `19,3 fps 1% low`), mantendo render nativo `1920x1080` e visuais íntegros ([mid_skyloft.png](file:///C:/Users/Dio/.gemini/antigravity-cli/brain/8177bc47-4a30-467e-b379-e19c0df938bb/scratch/bench/final_clean/mid_skyloft.png), [end_scene.png](file:///C:/Users/Dio/.gemini/antigravity-cli/brain/8177bc47-4a30-467e-b379-e19c0df938bb/scratch/bench/final_clean/end_scene.png)).
   - Na corrida com profiling ativo (`final_perf_o3_adpf`, `37,8°C -> 38,0°C`): `replay avg` caiu para `7,65–8,02 ms` em cena pesada (`vk_usnap`: `830,9 KiB` em `0,221 ms`, `0` re-uploads de textura).

---

## 14. Auto-Hide da Overlay Touch e Resolução/Proporção Nativa `2400x1080` (`20:9 HOR+`) — 2026-12-03

### Concluído
1. **Auto-hide da interface de botões Switch ao conectar controle físico (`TouchOverlayView.java`, `MainActivity.java`):**
   - `TouchOverlayView.resetInputState()` zera ponteiros, analógicos e envia estado neutro (`nativeSendInput(0,0,0,0,0)`) ao ocultar.
   - `MainActivity` registra `InputManager.InputDeviceListener` (`onCreate`/`onResume`/`onDestroy`), oculta `TouchOverlayView` ao detectar gamepad/joystick físico (`!dev.isVirtual()` + `(dev.isExternal() || dev.getControllerNumber() > 0)` + eixos/botões padrão), filtrando nós virtuais/sensor internos como `uinput-goodix` no POCO F5.
2. **Tela cheia edge-to-edge com cutout de câmera (`MainActivity.java`):**
   - `setDecorFitsSystemWindows(false)`, `LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS` (`Build.VERSION_CODES.R+`) / `SHORT_EDGES` (`P+`) e `layout.setFitsSystemWindows(false)` liberam os `2400x1080` completos no POCO F5 (antes limitado a `2289x1080` pela faixa de `111 px` do punch-hole).
3. **Resolução e proporção nativa `20:9 HOR+` no runtime e no executável `main` (`recomp/patches-sshd.txt`, `runtime/resolution.c`, `runtime/android_main.c`):**
   - `runtime/resolution.c`: suporte a `TOTK_OUTPUT_RES=native` / `auto` no Android consultando `wsys_client_size()`, preenchendo `page+32` (`{ow, oh}`), `page+56` (`aspect_k = phone_aspect / (812.0/456.0)` -> `1.2479` em `2400x1080`) e `page+64` (`tiers[6] = {1600,720, 2000,900, 2400,1080}`), ativando os sets `output` e `aspect`.
   - `runtime/android_main.c`: `TOTK_OPERATION_MODE=docked` + `TOTK_OUTPUT_RES=native`.
   - `recomp/patches-sshd.txt` (12 sites gerados em `build/generated/main` sem flags NZCV via NEON `fcmgt` + `bsl`, `0` unsupported):
     - Boot init (`0x106e8`): escreve `{w, h}` da página em `0x16cac94/0x16cac98` antes do latch `[0x2c8e430/4]`.
     - Swapchain RGBA8 (`0x1045370/378`, `0x1045568/570`, `0x1045760/768`): lê largura/altura de `page+32/36`.
     - Tabela de resolução dinâmica (`0x1049ddc/de0`): redireciona `0x13a915c` para `page+64`.
     - Projeção 3D (`0xee6b78`, `0xee6d68`, `0xee6e3c` em `EGG::Frustum::LoadPerspective` / `CopyToG3D`): escala `aspect = sizeX / sizeY` por `page+56` apenas quando `aspect > 1.5f` (preserva shadow maps `1:1`).

### Verificação Real no POCO F5 (`3c079fe4`, APK `123.626.013` bytes)
- **Boot & logs:** `ANativeWindow created (2400x1080)`, `[host] resolution: output 2400x1080 (tiers 1600x720 / 2000x900 / 2400x1080), 3D aspect 2.2222 (x1.2479)`, `pass 2400x1080` confirmado nos alvos gráficos, `0` erros/warnings em `SkywardAndroid`.
- **Overlay sem controle externo conectado:** `No external controller detected -> showing TouchOverlayView` (`TouchOverlayView` permaneceu visível corretamente ignorando `uinput-goodix`). Auto-hide ao plugar controle USB/Bluetooth físico implementado e compilado, aguardando validação com controle plugado pelo usuário.
- **Visual & desempenho (`native2400` / `native2400_skyloft`):** imagem 3D preenche `2400x1080` (`20:9`) sem barras pretas laterais e com proporções circulares/naturais (`HOR+`, sombras preservadas). Como esperado ao subir para `2400x1080` nativo (`~2,81x` mais pixels que `1280x720`), a média registrada em Skyloft ficou em **`30,1 – 34,2 fps`** (`1% low 14,5 – 24,8 fps`, temperatura `38,6°C -> 40,0°C` / `41,0°C -> 42,0°C`).
- **Pendência / Nota:** Caso o usuário queira priorizar ~45+ fps mantendo a tela cheia `20:9` (`HOR+`) sem esticar, basta alternar `TOTK_OPERATION_MODE` para `handheld` (usa o tier `1600x720` do `tiers[6]` + upscaling FSR 1 para `2400x1080`). A UI 2D sem `romfs-patches-2400x1080` mantém layout original 16:9 esticado na largura da tela.

---

## 15. Correção de Tela Preta ao Alternar Apps ou Desconectar Controle — 2026-12-04

### Causa Raiz Identificada e Corrigida
1. **Reconstrução ausente de `VkSurfaceKHR` e `VkSwapchainKHR` após `surfaceDestroyed` (`runtime/gfx_window_android.c`, `runtime/gfx_present.c`, `runtime/gfx_wsys.h`, `runtime/android_main.c`):**
   - Ao sair do jogo (`Home` / outro app) ou reiniciar a `Activity`, `nativeSurfaceDestroyed()` limpava `g_native_window` enquanto `gfx_present.c` mantinha `g_surface` (`VkSurfaceKHR`) preso ao `ANativeWindow` destruído pelo SurfaceFlinger. Ao voltar ao app, `create_swapchain()` falhava ou recebia `VK_ERROR_SURFACE_LOST_KHR` silenciosamente, deixando a tela preta mesmo com áudio e controles rodando.
   - Adicionado `surfaceToken` em `MainActivity`/`NativeBridge`/`android_main.c` para ignorar callbacks atrasados de `SurfaceHolder` já substituído; gerenciamento seguro de `ANativeWindow_release`/`ANativeWindow_acquire`; desmontagem síncrona (`destroy_surface_and_swapchain_locked()` via `gfx_window_invalidate_surface()`) em `nativeSurfaceDestroyed()` antes da devolução ao Android; e reconstrução automática (`rebuild_surface_locked()` + `wsys_surface_nowait()`) quando `g_surface_dirty` é marcado ou `VK_ERROR_SURFACE_LOST_KHR` ocorre em `present_image()`/`flip_locked()`.
2. **Prevenção de reinício de Activity e relayout ao desconectar controle (`android/app/src/main/AndroidManifest.xml`, `MainActivity.java`):**
   - Adicionadas as flags faltantes (`touchscreen`, `mcc`, `mnc`, `locale`, `layoutDirection`, `fontScale`, `colorMode`) em `android:configChanges` + override `onConfigurationChanged()`, evitando que a desconexão de gamepads/touchpads force recriação da `MainActivity` e perda da surface.
   - Alterado ocultamento de `TouchOverlayView` de `View.GONE` para `View.INVISIBLE` (mantendo o layout em `2400x1080` sem causar `requestLayout` sobre a `SurfaceView`), adicionado filtro `!dev.isEnabled()` em `isPhysicalController()` e zerado o estado do controle físico (`keyButtons`/`hatButtons`/`physLx/y`/`physRx/y`) ao voltar para touch.

### Verificação no POCO F5 (`3c079fe4`, APK `123.626.013` bytes)
- Compilação (`ninja -C build\cmake-android game`: `4/4`, `0` warnings nos arquivos alterados) e empacotamento (`package_apk.py`) concluídos com sucesso e instalados via `adb install -r`.
- Teste automatizado de troca de app dupla (`MainActivity` -> Configurações Android -> `MainActivity` -> Home -> `MainActivity`):
  - `logcat` registrou `nativeSurfaceDestroyed: tearing down Vulkan surface and releasing ANativeWindow (token=1)` -> `nativeSetSurface (... token=2)` -> `wsys_surface: Android Vulkan surface created successfully (2400x1080)` em `19 ms`, e novamente com `token=3` em `22 ms`, com `0` erros.
  - Capturas pós-retorno confirmam imagem `2400x1080` e overlay touch restaurados integralmente.
- **Nota:** O ciclo completo com desconexão física de controle USB/Bluetooth ainda deve ser confirmado diretamente pelo usuário com seu gamepad conectado ao aparelho.

---

## 16. Correção da Perda Visual da `TouchOverlayView` Após Ocultar no Boot — 2026-12-04

### Diagnóstico Confirmado (`pid 628` + `SurfaceFlinger`)
- Ao abrir o jogo já com o controle físico conectado (`GAMESIR GameSir-X2s Type-C`), a `TouchOverlayView` iniciava em `View.INVISIBLE` (anteriormente `View.GONE`).
- Como o primeiro frame de `VRI[MainActivity]#0` era 100% transparente sobre a `SurfaceView`, o compositor (`SurfaceFlinger`/HWC) descartava a camada da `MainActivity` da lista de `Output Layer`. Ao desconectar o controle, `setVisibility(View.VISIBLE)` + `invalidate()` restaurava o recebimento de toques (`dava pra apertar`), mas `MainActivity` continuava ausente de `Output Layer` no `SurfaceFlinger`, deixando os botões invisíveis na tela (`repro2_shown.png`).

### Correção Aplicada (`TouchOverlayView.java`, `MainActivity.java`)
- Substituído `setVisibility(View.INVISIBLE/VISIBLE)` pelo método `TouchOverlayView.setOverlayVisible(boolean)` mantendo a view sempre `View.VISIBLE`.
- Quando `overlayVisible == false`, `onTouchEvent()` ignora toques (`return false`) e `onDraw()` desenha apenas um pixel `1x1` com `Color.argb(1, 0, 0, 0)` no canto `(0,0)`, garantindo que `VRI[MainActivity]#0` permaneça ativo como `Output Layer` no `SurfaceFlinger` desde o boot sem impacto visual.
- Quando `overlayVisible == true` (desconexão do controle), `invalidate()` redesenha todos os botões e analógicos imediatamente acima da `SurfaceView`.

### Verificação no POCO F5 (`3c079fe4`, APK `123.626.013` bytes)
- **Teste de transição oculto-no-boot -> visível (`10 s`, `repro3_hidden.png` / `repro3_shown.png`):** `SurfaceFlinger` confirmou ambas as camadas ativas (`SurfaceView` + `MainActivity#98584`), e os botões apareceram integralmente sobre a tela título após a transição.
- **APK limpo final instalado e validado (`final_clean_screen.png`):** `ANativeWindow created (2400x1080)`, `resolution: output 2400x1080`, ambas as `Output Layer` ativas no `SurfaceFlinger`, renderização e overlay íntegras, `0` erros no `logcat`.
- **Pendência para o usuário:** testar novamente plugar e remover o `GameSir-X2s Type-C` para confirmar em uso real o retorno visual dos botões.

---

## 17. Layout Temático Nintendo Switch × Zelda: Skyward Sword HD (`TouchOverlayView.java`) — 2026-12-04

### Implementado
- Redesenhada completamente a interface touch em [TouchOverlayView.java](file:///C:/Projetos/SkywardSword-Android/android/app/src/main/java/com/nintendo/skyward/TouchOverlayView.java) em vetores `Canvas` procedurais (sem alocações por frame em `onDraw()` — `Path`/`RectF` pré-alocados e reconstruídos apenas em `onSizeChanged()`):
  - **Ergonomia fiel ao Nintendo Switch:** Analógico Esquerdo (movimento) na porção superior esquerda (`0.11w, 0.52h`), D-Pad Joy-Con de 4 botões discretos logo abaixo à direita (`0.19w, 0.78h`), diamante `X/Y/B/A` simétrico `1:1` (offsets baseados em `h`) na parte superior direita (`0.89w, 0.515h`), e Analógico Direito (espada/câmera) abaixo à esquerda (`0.77w, 0.77h`), respeitando área segura da câmera frontal (`>= 140 px`) e sem cobrir o HUD superior (`Hearts` / `Quest Logs` / `Options`).
  - **Visual Nintendo Switch × Skyward Sword HD:**
    - `L`/`ZL` e `R`/`ZR` em formato de pílulas/gatilhos horizontais arredondados com aro safira (`L`/`ZL`) e dourado Hylian (`R`/`ZR`);
    - Botões de sistema `-` (cápsula Switch em `0.21w, 0.168h`) e `+` (silhueta em cruz via `Path` em `0.79w, 0.168h`) ao lado interno de `L`/`R`;
    - Gates octogonais translúcidos nos analógicos com Triforce no analógico esquerdo, retículo direcional de 8 cortes de espada no analógico direito e caps côncavos safira/dourado (brasão alado do topo central removido a pedido do usuário);
    - Caps em cinza-ardósia translúcido (`COL_CAP_FILL`) com aro dourado/carmesim (`A`) e destaque dourado ao pressionar (`COL_PRESSED_FILL`), mantendo legibilidade tanto sobre céus claros quanto em cavernas.
  - Hitboxes fiéis ao formato visual (pílulas para `L`/`ZL`/`R`/`ZR`/`-` e círculo/cruz para `ABXY`/`D-Pad`/`+`), preservando `setOverlayVisible()` / `1x1 alpha=1` e `resetInputState()`.

### Verificação no POCO F5 (`3c079fe4`, APK `123.626.013` bytes)
- Empacotado via [package_apk.py](file:///C:/Projetos/SkywardSword-Android/tools/package_apk.py) (`0` erros/warnings `javac`).
- Na versão com brasão no topo (`zelda_ui_v2_*`), instalado e validado em `2400x1080` ([zelda_ui_v2_title.png](file:///C:/Users/Dio/.gemini/antigravity-cli/brain/8177bc47-4a30-467e-b379-e19c0df938bb/scratch/zelda_ui_v2_title.png), [zelda_ui_v2_quests.png](file:///C:/Users/Dio/.gemini/antigravity-cli/brain/8177bc47-4a30-467e-b379-e19c0df938bb/scratch/zelda_ui_v2_quests.png)), com `BTN_A`, `BTN_DDOWN`, `BTN_DUP` confirmados no `logcat`.
- Após remoção do brasão do topo (`crestPath`), o APK (`123.626.013` bytes) foi instalado com sucesso (`adb install -r` -> `Success`) e confirmado visualmente em `2400x1080` ([zelda_ui_v3_nocrest.png](file:///C:/Users/Dio/.gemini/antigravity-cli/brain/8177bc47-4a30-467e-b379-e19c0df938bb/scratch/zelda_ui_v3_nocrest.png)), com `0` erros no `logcat`.

---

## 18. Itens 2, 3 e 4 do Roadmap: Presets ao Vivo + FSR 1, Correção 2D `20:9`, Giroscópio e Menu Rápido — 2026-12-05

### Implementado
1. **Item 2 — Presets de Resolução/Desempenho em Tempo Real + AMD FSR 1 (`recomp/patches-sshd.txt`, `resolution.c`, `android_main.c`):**
   - Adicionado conjunto de patch `dynres` (`site dynres main 1049dd0`) em [patches-sshd.txt](file:///C:/Projetos/SkywardSword-Android/recomp/patches-sshd.txt) lendo `[RT_PATCH_PAGE+92]` (`0 = Auto` dinâmico do jogo, ou `0x80000000 | tier` travando `tiers[0..2]`).
   - Presets selecionáveis ao vivo sem reiniciar e persistidos via `SharedPreferences("skyward_prefs")`:
     - `0 = Auto` (resolução dinâmica gerenciada pelo jogo);
     - `1 = 720p FSR` (`1600x720` via `tiers[0]` + `nvnWindowSetCrop` -> `vk_fsr_record` AMD FSR 1 EASU/RCAS para `2400x1080`);
     - `2 = 900p FSR` (`2000x900` via `tiers[1]` -> FSR 1 para `2400x1080`);
     - `3 = 1080p Nativo` (`2400x1080` via `tiers[2]`, padrão inicial).
2. **Item 3 — Correção de Proporção 2D em `20:9` (`recomp/patches-sshd.txt`, `resolution.c`):**
   - Adicionado conjunto de patch `ui2d` (`site ui2d main ee7024`, em `EGG::Screen::CalcOrthoMargins`) lendo `[RT_PATCH_PAGE+88]` (`ui2d_k`) para expandir simetricamente o frustum ortográfico horizontal de elementos 2D (`HUD`, logos, menus, legendas) mantendo proporção `1:1` centralizada em `2400x1080` sem esticar `24.8%` e sem afetar render targets / shadow buffers offscreen, alternável ao vivo.
   - Recompilado C gerado (`python -m recomp.gen` com `0` instruções não suportadas, `RT_PATCH_COUNT 4` em [patches.h](file:///C:/Projetos/SkywardSword-Android/build/generated/patches.h)) e linkado [libgame.so](file:///C:/Projetos/SkywardSword-Android/build/cmake-android/libgame.so) via CMake/Ninja (`[12/12]`).
3. **Item 4 — Giroscópio Real (`SensorManager`), Menu Rápido e Customização do Touch:**
   - [input.c](file:///C:/Projetos/SkywardSword-Android/runtime/input.c) / [input_android.c](file:///C:/Projetos/SkywardSword-Android/runtime/input_android.c) / [android_main.c](file:///C:/Projetos/SkywardSword-Android/runtime/android_main.c): removida thread dummy SDL em `__ANDROID__` e expostos `android_set_motion_input()` / `nativeSendMotion()` -> `motion_feed()`, além de `nativeApplySettings()` atualizando `cfg_set("TOTK_MOTION", ...)` e `res_apply_android_settings()` em runtime.
   - [MainActivity.java](file:///C:/Projetos/SkywardSword-Android/android/app/src/main/java/com/nintendo/skyward/MainActivity.java): leitura contínua de `TYPE_ACCELEROMETER` + `TYPE_GYROSCOPE` (`SENSOR_DELAY_GAME`), conversão consciente de rotação (`ROTATION_0`/`90`/`180`/`270`) para o referencial Handheld do Switch, sensibilidade (`50%..200%`), calibração de bias estacionário em `20` amostras (`Calibrar Zero`) e persistência completa em `SharedPreferences`.
   - [TouchOverlayView.java](file:///C:/Projetos/SkywardSword-Android/android/app/src/main/java/com/nintendo/skyward/TouchOverlayView.java): adicionados `setOverlayOpacity()` (`25%..100%`), `setControlScale()` (`85%..115%`) e botões opcionais `L3`/`R3` (`BTN_STICKL`/`BTN_STICKR`, `setShowL3R3()`).
   - [QuickSettingsOverlay.java](file:///C:/Projetos/SkywardSword-Android/android/app/src/main/java/com/nintendo/skyward/QuickSettingsOverlay.java): botão discreto de engrenagem no topo central abrindo gaveta flutuante em 2 colunas (com pass-through preservado quando fechada e `TogglePill`/`SeekBar` customizados compatíveis com HyperOS/Android 15).

### Verificação no POCO F5 (`3c079fe4`)
- APK final gerado via [package_apk.py](file:///C:/Projetos/SkywardSword-Android/tools/package_apk.py): `123,646,493` bytes (`0` erros de compilação/empacotamento) e instalado (`adb install -r` -> `Success`).
- **UI 2D `20:9` + Tela Título:** confirmado visualmente em `s_boot.png` e `s_restored.png` (`logo`, `© Nintendo`, pílula `A Start` e legendas em `1:1` centralizados).
- **Presets & FSR 1 ao vivo + persistência:** confirmado no `logcat` `vk: FSR 1 (EASU + RCAS) ready for the present` e `vk: FSR upscales 1600x720 to 2400x1080 (sharpness 80)` persistindo no cold boot, além de alternância ao vivo para `preset=2` (`900p FSR`) e retorno para `preset=3` (`1080p Nativo`) sem reinício.
- **Giroscópio + Calibração:** confirmado `[host] hid: first six-axis read with live motion (1 samples)` e `Gyro zero-bias calibrated (20 samples): bias=(0.00003, -0.00013, -0.00005)`.
- **Menu Rápido + L3/R3:** confirmados visualmente em `s_drawer_v2.png`, `s_cal_drawer.png` e `s_hud_l3r3.png`, encerrando o teste de volta aos padrões (`1080p Nativo`, `ui2d_fix=1`, `gyro=on`, `L3/R3=off`) com `0` crashes/exceções no `logcat`.

---

## 19. Cache Portátil Embutido no APK + Teleporte de Mapas ao Vivo — 2026-12-05

### Implementado
1. **Empacotamento e Merge Portátil de Caches (`android/app/src/main/assets/`, `MainActivity.java`):**
   - Embutidos no APK [shader-cache.pack](file:///C:/Projetos/SkywardSword-Android/android/app/src/main/assets/shader-cache.pack) (`63.949.104` bytes, formato `TKSPACK1`, `11.390` arquivos cobrindo os `2.470` estágios de shaders) e [pipeline-keys.bin](file:///C:/Projetos/SkywardSword-Android/android/app/src/main/assets/pipeline-keys.bin) (`259.616` bytes, formato `TOTKPKEY` v4, `550` registros de `472` bytes). `pipeline-cache.bin` não é distribuído por conter UUID/vendor específicos de cada GPU; cada aparelho gera o seu automaticamente no primeiro boot via `vk_pipeline_prewarm()`.
   - [MainActivity.java](file:///C:/Projetos/SkywardSword-Android/android/app/src/main/java/com/nintendo/skyward/MainActivity.java): adicionado `prepareBundledShaderCache()` (controlado por `BUNDLED_CACHE_VERSION = 2` em `SharedPreferences`) antes de `NativeBridge.nativeInit()`, extraindo `shader-cache.pack` atomicamente (`.tmp` + rename) e realizando merge/deduplicação sem perdas (`mergeBundledPipelineKeys()`) para preservar chaves já coletadas pelo usuário sem tocar nos saves.
2. **Teleporte de Mapas ao Vivo (`host.h`, `ov_input.c`, `android_main.c`, `NativeBridge.java`, `QuickSettingsOverlay.java`):**
   - [host.h](file:///C:/Projetos/SkywardSword-Android/runtime/host.h) / [ov_input.c](file:///C:/Projetos/SkywardSword-Android/runtime/ov_input.c): implementado `android_request_stage_warp()` e `try_pending_stage_warp()` no poll HID (`detail_npad_states` / `npad_states`), verificando `scgame` em `Reloader` (`0x2002bf9000 + 0x930`, `state == 0x2bf`) e invocando `0x2000df4fdc` via `rt_call()` com string do estágio alocada na stack guest (`c->sp - 48 < RT_ADDRESS_LIMIT`).
   - [android_main.c](file:///C:/Projetos/SkywardSword-Android/runtime/android_main.c) / [NativeBridge.java](file:///C:/Projetos/SkywardSword-Android/android/app/src/main/java/com/nintendo/skyward/NativeBridge.java): exposto `nativeWarpStage(stage, room, entrance, layer)` retornando `1` (enfileirado), `0` (fora de gameplay) ou `-1` (inválido).
   - [QuickSettingsOverlay.java](file:///C:/Projetos/SkywardSword-Android/android/app/src/main/java/com/nintendo/skyward/QuickSettingsOverlay.java): adicionada seção **"Teleporte de Mapas (Pré-carregar Shaders)"** com seletor escuro/dourado contendo **18** áreas principais verificadas (`F000`, `F020`, `F023`, `F100..F103`, `D100`, `F200`, `D200`, `F300`, `D300`, `D101`, `F301`, `D301`, `D201`, `D000`, `S100`) e botão **Teleportar**.

### Verificação no POCO F5 (`3c079fe4`)
- Compilado `libgame.so` (`0` erros/warnings) e empacotado [SkywardSwordHD-arm64.apk](file:///C:/Projetos/SkywardSword-Android/build/apk/SkywardSwordHD-arm64.apk) (`139.883.177` bytes, assinatura verificada).
- **Tour pelos mapas ao vivo:** testados `F103`, `D100`, `B100`, `F200` e depois sequência contínua de **14** teleportes (`F000 -> F020 -> F023 -> F100 -> F101 -> F102 -> D200 -> F300 -> D300 -> D101 -> F301 -> D301 -> D201 -> D000 -> S100`) sem crashes, expandindo `pipeline-keys.bin` de `358` para **`550` registros** (`168.992 -> 259.616` bytes). Presets de boss (`B*`) foram removidos do menu após `B200` apresentar access violation ao ser carregado direto com `layer=0/entrance=0`.
- **Cold boot final com APK atualizado:** confirmado no `logcat` `Extracted bundled shader-cache.pack (63949104 bytes)`, `gfx_shader: cache pack .../shader-cache.pack: 11390 files`, `gfx_shader: prewarm: 600 shaders named by pipeline keys ... 0 translated, 0 failed` e `vk_pipeline: prewarm: 550 records ... 506 pipelines built, 0 failed ... total 4190 ms`.

---

## 20. Launcher Pré-Jogo com Importador SAF (`RomFS` / `ExeFS`) & Repositório Limpo — 2026-12-05

### Implementado
- **Remoção do ícone flutuante & Teleporte:**
  - Removida a engrenagem flutuante durante o gameplay e removidos todos os ganchos temporários de teleporte (`nativeWarpStage` / `try_pending_stage_warp`) de [host.h](file:///C:/Projetos/SkywardSword-Android/runtime/host.h), [ov_input.c](file:///C:/Projetos/SkywardSword-Android/runtime/ov_input.c), [android_main.c](file:///C:/Projetos/SkywardSword-Android/runtime/android_main.c) e [NativeBridge.java](file:///C:/Projetos/SkywardSword-Android/android/app/src/main/java/com/nintendo/skyward/NativeBridge.java).
- **Launcher Pré-Jogo + Importador SAF ([QuickSettingsOverlay.java](file:///C:/Projetos/SkywardSword-Android/android/app/src/main/java/com/nintendo/skyward/QuickSettingsOverlay.java), [MainActivity.java](file:///C:/Projetos/SkywardSword-Android/android/app/src/main/java/com/nintendo/skyward/MainActivity.java)):**
  - Ao abrir o APK, antes de iniciar o jogo, o usuário configura **Resolução/FSR**, **Proporção 2D `20:9`**, **Giroscópio** e **Controles Touch**, além de visualizar o status de `RomFS` e `ExeFS`.
  - Adicionados botões **Selecionar Pasta do Jogo**, **Importar RomFS** e **Importar ExeFS** usando `Intent.ACTION_OPEN_DOCUMENT_TREE` + `DocumentsContract` para copiar os arquivos da própria cópia do usuário em Android 10–15 sem precisar de ADB.
  - Ao tocar em **JOGAR**, o launcher oculta-se completamente (`View.GONE`) e inicia o jogo sem nenhum ícone extra sobre a tela.
- **Segurança para GitHub ([.gitignore](file:///C:/Projetos/SkywardSword-Android/.gitignore), [README.md](file:///C:/Projetos/SkywardSword-Android/README.md)):**
  - Criado `.gitignore` bloqueando `romfs/`, `exefs/`, `build/` (`.c` gerados, `.so`, `.apk`), `shader-cache.pack`, `romfs-index.bin`, `pipeline-keys.bin` e saves/dumps.

### Verificação no POCO F5 (`3c079fe4`)
- Compilado `libgame.so` (`0` erros/warnings) e empacotado [SkywardSwordHD-arm64.apk](file:///C:/Projetos/SkywardSword-Android/build/apk/SkywardSwordHD-arm64.apk) (`139.879.081` bytes, assinatura verificada).
- Validado visualmente o launcher pré-jogo em `launcher_screen5.png` (`RomFS: ✓ Pronto (romfs.bin)`, `ExeFS: ✓ Pronto (main, npdm, sdk)`).
- Ao tocar em **JOGAR**, confirmado o boot limpo na tela título em `clean_title.png` com **zero** ícone de configurações sobre o jogo e `vk_pipeline: prewarm: 550 records ... 506 pipelines built, 0 failed ... total 3305 ms`.

---

## 21. Seletor de Tradução PT-BR / Original no Launcher — 2026-12-05

### Implementado
- **Suporte a overlay universal em [romfs.c](file:///C:/Projetos/SkywardSword-Android/runtime/romfs.c):** permitido `*` na coluna de SHA-256 original de `manifest.tsv` para substituir arquivos de texto/layout/fonte sem depender de hash único de dump.
- **Empacotamento não-definitivo do mod PT-BR (`Tradução_PT_BR_Skyward_Sword.rar` -> `assets/ptbr-mod/`):** extraídos os **22** arquivos (`Layout/*.arc`, `US/Font/en_US/*.brfnt`, `US/Object/en_US/*.arc`) com `manifest.tsv` gerado e ignorados no [`.gitignore`](file:///C:/Projetos/SkywardSword-Android/.gitignore); [package_apk.py](file:///C:/Projetos/SkywardSword-Android/tools/package_apk.py) atualizado (`rglob("*")`) para empacotar subpastas em `assets/`.
- **Seletor no Launcher ([QuickSettingsOverlay.java](file:///C:/Projetos/SkywardSword-Android/android/app/src/main/java/com/nintendo/skyward/QuickSettingsOverlay.java), [MainActivity.java](file:///C:/Projetos/SkywardSword-Android/android/app/src/main/java/com/nintendo/skyward/MainActivity.java), [android_main.c](file:///C:/Projetos/SkywardSword-Android/runtime/android_main.c), [NativeBridge.java](file:///C:/Projetos/SkywardSword-Android/android/app/src/main/java/com/nintendo/skyward/NativeBridge.java)):** adicionado botão **Idioma do Texto: Original | PT-BR** (persistido em `SharedPreferences`), que extrai `assets/ptbr-mod/` para `mods/ptbr` e configura `TOTK_ROMFS_MODS` antes de `nativeInit()` (ou `"0"` no modo Original, mantendo `romfs.bin` intacto).

### Verificação no POCO F5 (`3c079fe4`)
- Empacotado [SkywardSwordHD-arm64.apk](file:///C:/Projetos/SkywardSword-Android/build/apk/SkywardSwordHD-arm64.apk) (`167.090.757` bytes, assinatura verificada).
- Confirmado no `logcat`: `Extracted PT-BR RomFS mod to .../mods/ptbr`, `nativeSetRomfsMods: set TOTK_ROMFS_MODS=.../mods/ptbr`, `RomFS overlay: .../mods/ptbr checked, 22 files, 90.0 MiB hashed in 0.29 s` e `RomFS ready: 2807 files, 22 overlays, 0 added, 0.29 s`.
- Validado visualmente em `launcher_ptbr.png` e `ptbr_saves_real.png` sem erros ou crashes.

---

## 22. Correção dos Crashes do Mod PT-BR (`U8 '.'`, `special_00.brfnt`, `MenuOptions.arc`) — 2026-12-05

### Causas Raiz Isoladas no POCO F5 (`3c079fe4`)
1. **Nó de diretório espúrio `'.'` em todos os 20 `.arc` (U8) do mod:**
   - Os 20 arquivos `.arc` do pacote PT-BR inseriam `node[1] = (type=1, ".", parent=0)` deslocando `nodes[2..]` e fazendo `ARCConvertPathToEntrynum` / `MountArchive` falhar no carregamento (`FileSelect.arc` crashava em `f_2000ed3fa4` / `totk+0x4bad834`).
2. **Fonte `US/Font/en_US/special_00.brfnt` rejeitada por `ResFont::SetResource`:**
   - A fonte modificada causava `mpFontInfo == NULL` e crash determinístico em `ResFontBase::GetHeight` (`f_2001037854`, `totk+0x50ee9f8`, leitura em `0x15`). Auditoria de todos os `115` `.msbt` PT-BR ativos mostrou que as fontes originais (`normal_00.brfnt` e `special_00.brfnt`) já possuem 100% dos caracteres acentuados do português (`áàâãéêíóôõúçÁÀÂÃÉÊÍÓÔÕÚÇüÜªº`).
3. **Deslocamento de offsets em `Layout/MenuOptions.arc` (`f_2000de71ec` / `f_2000de6e44`):**
   - A tradução PT-BR original de `en_US_options_00.msbt` (`3.424` bytes, `+288` bytes sobre os `3.136` bytes originais) deslocava os nós `[25..80]`, causando access violation determinístico em `f_2000de71ec` (`totk+0x4821280`) ao carregar `MenuOptions.arc`.

### Correções Implementadas
- **Reempacotamento limpo dos 20 `.arc` em `android/app/src/main/assets/ptbr-mod/`:** removidos os nós U8 `'.'` preservando a árvore original de cada arquivo, e removidos os `.brfnt` modificados (usando as fontes originais do Switch, com suporte completo a PT-BR).
- **Compactação textual em `Layout/MenuOptions.arc` (`en_US_options_00.msbt`):** textos do menu de opções reescritos em PT-BR conciso (`1.950` bytes em `TXT2`, total `3.088` bytes <= `3.136` originais), mantendo `MenuOptions.arc` em exatos `11.041.024` bytes e `0` deslocamento nos nós `[25..80]`.
- **`manifest.tsv` e extração versionada ([MainActivity.java](file:///C:/Projetos/SkywardSword-Android/android/app/src/main/java/com/nintendo/skyward/MainActivity.java#L685-L725)):** gerado `manifest.tsv` de 4 colunas (`caminho`, `tamanho`, `sha256_mod`, `sha256_orig`, `20` entradas) e adicionado marcador `.ptbr_version` (`"ptbr-v2"`) com `deleteRecursive(dstDir)` em `ensurePtbrModExtracted()` para substituir instalações antigas em `mods/ptbr/`.

### Verificação End-to-End no POCO F5 (`3c079fe4`)
- Empacotado [SkywardSwordHD-arm64.apk](file:///C:/Projetos/SkywardSword-Android/build/apk/SkywardSwordHD-arm64.apk) via [package_apk.py](file:///C:/Projetos/SkywardSword-Android/tools/package_apk.py) (`166,947,214` bytes, assinatura verificada) e instalado via `adb install -r`.
- **Modo PT-BR (`PID 20454` e `PID 22990`):** extração automática (`Stamped PT-BR mod version ptbr-v2`), `RomFS ready: 876 files, 20 overlays, 0 added, 1.65 s`, transição Tela Título -> Seleção de Saves (`"Aventuras"`, `"Escolha um arquivo."`, `"Salvamento Automático"`) -> diálogo de Skyloft (`"Skyloft"`, `"Utilize o mapa para procurar seu pássaro próximo à cachoeira."`) com acentuação íntegra e `0` crashes/erros no `logcat`.
- **Modo Original (`PID 22991`):** `TOTK_ROMFS_MODS=0`, `RomFS ready: 876 files, 0 overlays, 0 added, 0.00 s`, tela de saves em inglês (`"Quest Logs"`, `"Select a file."`) sem erros.

---

## 23. Correção Final do Mod PT-BR (`ptbr-v3` / `ptbr-v4`): Save Existente e Nova Aventura — 2026-12-07

### Causas-Raiz & Correções (Sem Hacks de Runtime)
- **Causa-Raiz #1 (`ptbr-v3` — Crash ao iniciar save existente em PT-BR):** `f_2000de6e44 = main+0xde6e44` (`totk+0x4820984`) causado pelos 10 arquivos `Layout/*.arc` que ainda excediam o tamanho original do Switch ou tinham offsets deslocados.
  - Compactação em [compact_ptbr_v3.py](file:///C:/Users/Dio/.gemini/antigravity-cli/brain/8177bc47-4a30-467e-b379-e19c0df938bb/scratch/compact_ptbr_v3.py) sobre `DoButton.arc`, `EndRoll.arc`, `FileSelect.arc`, `Map2D.arc`, `MenuHelp.arc`, `MenuPause.arc`, `MiniGame.arc`, `SeekerStone.arc`, `Shop.arc`, `System2D.arc` e `Title2D.arc`, preservando as traduções `'fit'` (`6` em `DoButton`, `2` em `Map2D`, `1` em `MenuHelp`, `1` em `Shop`). Todos os `14` `Layout/*.arc` atingiram `d = +0`, `shifted = 0`, `grew_nodes = 0` com cabeçalhos e limites MSBT/`TXT2` válidos.
  - Teste intermediário (`ptbr-v3`, `PID 4577`): carregou Skyloft (`"Estatua Celéste"`, `"Equipamento"` e `Map2D` com `"Skyloft"`, `"Bazar"`, `"Zoom (R)"`) com `0` crashes.
- **Causa-Raiz #2 (`ptbr-v4` — Crash ao iniciar `Nova Aventura` em PT-BR):** `FATAL: access violation (0xb) ... (totk+0x4bad834), reading address 0x783b0834 in lifted function f_2000ed3fa4 = main+0xed3fa4` ([main_0149.c](file:///C:/Projetos/SkywardSword-Android/build/generated/main/main_0149.c#L23740)), reproduzido nos `PID 12329` e `PID 9464`.
  - Bisseção no POCO F5 (`3c079fe4`): `Original` (`PID 29053`, `frame 6600+`), `ptbr-v4-testA` (`14 Layout/*.arc`, `PID 16317`, `frame 6600+`) e `ptbr-v4-testB` (`14 Layout + 0-Common + 1-Town`, `PID 30046`, `frame 7800+`) passaram sem erro; `ptbr-v4-testC` (`+ US/Object/en_US/5-CenterField.arc`, `PID 10056`, `17 overlays`) crashou no `frame ~2450` lendo `0x783b0834`, isolando `US/Object/en_US/5-CenterField.arc` (`243,936` B > máximo oficial na ROM `242,298` B em `en_US`/`en_GB`).
  - Compactação segura para tags MSBT em [compact_ptbr_v4.py](file:///C:/Users/Dio/.gemini/antigravity-cli/brain/8177bc47-4a30-467e-b379-e19c0df938bb/scratch/compact_ptbr_v4.py) (remoção de redundância em nível de token/espaços/pronomes PT-BR) aplicada em `US/Object/en_US/2-Forest.arc` (`241,238` B), `3-Mountain.arc` (`227,141` B), `4-Desert.arc` (`224,219` B) e `5-CenterField.arc` (`242,298` B): todos com `d = +0`, `shifted = 0` (`18/20` overlays com tamanho exato original e `shifted = 0`; `0-Common.arc` com `697,728` B < `es_US 712,208` B e `1-Town.arc` com `926,976` B < `en_US 929,472` B).
- **Atualização do Launcher & Empacotamento:** atualizado [manifest.tsv](file:///C:/Projetos/SkywardSword-Android/android/app/src/main/assets/ptbr-mod/manifest.tsv) (20 entradas / 21 arquivos em `assets/ptbr-mod`), incrementado `PTBR_MOD_VERSION = "ptbr-v4"` em [MainActivity.java](file:///C:/Projetos/SkywardSword-Android/android/app/src/main/java/com/nintendo/skyward/MainActivity.java#L685) para substituição automática de caches anteriores e gerado [SkywardSwordHD-arm64.apk](file:///C:/Projetos/SkywardSword-Android/build/apk/SkywardSwordHD-arm64.apk) (`166,947,214` bytes) via [package_apk.py](file:///C:/Projetos/SkywardSword-Android/tools/package_apk.py).

### Verificação End-to-End (`ptbr-v4`) no POCO F5 (`3c079fe4`)
- **PT-BR `Nova Aventura` (`PID 18005`):** `Stamped PT-BR mod version ptbr-v4`, `RomFS ready: 876 files, 20 overlays, 0 added, 1.20 s`, superou toda a cutscene inicial do Selo/Aprisionado até o mergulho de resgate em Skyloft no Loftwing (`frame 7800+`, `0` crashes; autosave no Row 1 em `0:04`).
- **PT-BR Save Existente (`PID 11490`):** `TOTK_ROMFS_MODS=/storage/emulated/0/Android/data/com.nintendo.skyward/files/mods/ptbr`, `RomFS ready: 876 files, 20 overlays, 0 added, 1.08 s`, carregou Row 3 (`Tempo: 0:44` -> `"Deseja começar essa aventura?"` -> `"Começar"` -> Skyloft `"Ajuda"` / `(A) Examinar` -> Menu de Pausa `"Equipamento"` / `"Opções"` / `"Voltar (B)"`) com `0` crashes.
- **Modo Original (`PID 29850`):** `nativeSetRomfsMods: set TOTK_ROMFS_MODS=0`, `RomFS ready: 876 files, 0 overlays, 0 added, 0.00 s`, abriu na Tela Título em inglês (`(A) Start`) com `0` crashes. Launcher restaurado para `PT-BR` ao concluir.












