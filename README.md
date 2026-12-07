<p align="center">
  <img src="docs/banner.png" alt="SkyRecomp Android" width="480" />
</p>

# SkyRecomp Android - Versão nativa de Zelda Skyward Sword HD para Android!

Port nativo ARM64 + Vulkan para Android baseado em recompilação estática e runtime em C/Vulkan.

> **Aviso Legal:** Este repositório contém **apenas código-fonte próprio** (runtime, ferramentas de recompilação, patches e interface Android). **Nenhum arquivo, binário (`ExeFS`), asset (`RomFS`) ou shader protegido por direitos autorais da Nintendo está incluído.** Para compilar e executar, você deve fornecer os arquivos `romfs/` e `exefs/` extraídos da sua própria cópia legítima do jogo.

## Recursos Implementados

- **Launcher Pré-Jogo + Importador SAF (`MainActivity.java` / `QuickSettingsOverlay.java`):**
  - Tela inicial limpa antes do início do jogo (sem ícones flutuantes sobre o gameplay).
  - Importação direta das pastas `romfs/` e `exefs/` pelo seletor de pastas do Android (`ACTION_OPEN_DOCUMENT_TREE`), compatível com Android 10–15 sem precisar de acesso manual a `Android/data/`.
  - Seletor de idioma antes de iniciar (**Original** ou **PT-BR** quando o overlay estiver disponível em `mods/ptbr/`).
- **Resolução Dinâmica & AMD FSR 1 (`EASU + RCAS`):**
  - Presets configuráveis antes de iniciar: `Auto`, `720p FSR`, `900p FSR`, `1080p Nativo`.
- **Correção de Proporção 2D (`20:9`):**
  - Mantém HUD, logos, menus e legendas em proporção `1:1` centralizada em telas ultrawide.
- **Controles Touch Temáticos & Controle Físico:**
  - Layout estilo Switch com opacidade (`25%–100%`), escala (`85%–115%`) e botões `L3`/`R3` configuráveis; oculta automaticamente quando um controle USB-C/Bluetooth é conectado.
- **Giroscópio (`SensorManager`):**
  - Mira e espada integradas aos sensores do aparelho, com ajuste de sensibilidade (`50%–200%`) e calibração de zero.

## Como Compilar

1. Coloque seus arquivos legítimos em `romfs/` e `exefs/` na raiz do projeto (ignorados pelo `.gitignore`).
2. Gere os módulos recompilados e compile `libgame.so` (Android NDK r28+ / CMake / Ninja):
   ```powershell
   cmake --build build/cmake-android --target game -j 8
   ```
3. Empacote e assine o APK (`build/apk/skyrecomp.apk`):
   ```powershell
   python tools/package_apk.py
   ```
4. Instale no aparelho via ADB ou gerenciador de arquivos e, na primeira abertura, selecione sua pasta contendo `romfs/` e `exefs/` caso ainda não esteja no armazenamento do app.
