# Supersonic D3D12 (shim mod)

One jar for Minecraft 1.21 - 1.21.11 and 26.1 - 26.4 (it contains no Minecraft code).
Provides `supersonic.d3d12.gl.*`, the target of mods translated by `d3d12_translate.py`.

Build (JDK 21+ and Python): `python build.py`  ->  `supersonic-d3d12-1.0.0.jar`
Or push the folder to GitHub and run the "Build Supersonic D3D12 mod" workflow.

Use: put the jar in the instance's `d3d12/mods` folder next to the translated mods.
Game log shows `[Supersonic D3D12] shim ... mode=pass-through` when a translated mod calls OpenGL.

Status: pass-through. Native D3D12 rendering (supersonic_d3d12.dll) is not written yet.
