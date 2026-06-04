# Windows PC App

This folder is kept as a historical PC snapshot inside the total repository.
The latest runnable Windows reference implementation for the Track C submission
is maintained in the independent PC repository:

<https://github.com/Timmy-zhu12/gdc-shanghai-project>

Latest synchronized PC V4 commit:

```text
15d2846 Prepare PC V4 Track C submission build
```

Use the independent PC repository for judging, local installation, and live
offline demos. The main repository is the unified submission portal for the
online demo, technical report, dataset disclosure, validation reports, and links
to every platform build.

## Current PC V4 Entry Points

After cloning the PC repository:

```powershell
git clone https://github.com/Timmy-zhu12/gdc-shanghai-project.git
Set-Location gdc-shanghai-project
.\run_cardio_pc_v4.bat
```

Fast local Gemma4 server mode:

```powershell
.\run_cardio_pc_v4_fast_server.bat
```

Rule-only smoke test, no GGUF required:

```powershell
.\install_deps.bat
.\.venv\Scripts\python.exe app.py --self-test-rule-only
```

## Model Placement

Gemma4 GGUF weights are not committed. Place authorized local model files in the
PC repository:

```text
models/gemma-4-4b-it-Q4_K_M.gguf
models/gemma-4-4b-mmproj-Q4_0.gguf
```

The PC V4 repository includes a portable `config.example.json`, Windows
llama.cpp runtime, persistent `llama-server` launcher, and GitHub Actions
rule-smoke workflow.
