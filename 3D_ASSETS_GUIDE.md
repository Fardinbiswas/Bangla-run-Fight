# 3D Character & Environment Assets Guide

## Genuine 3D Character Architecture (Zero Photographs)
All characters in **BANGLA RUN** are rendered with real-time OpenGL ES 3.0 3D skeletal meshes, sculpted facial geometry (eyeballs, irises, eyelids, brows, nasal bridge, sculpted lips, ears, jawline), 3D hair meshes, and procedural high-resolution PBR textures (`TextureManager.kt`):
- **Fardin**: Sculpted male facial geometry, curly textured 3D hair, 3D wayfarer sunglasses, black athletic track jacket with standing collar, center white zipper, double white sleeve stripes, smartwatch, black cargo pants with pockets and white outer stripe, and black sneakers.
- **Riya**: Sculpted rounded-oval female facial geometry, almond eyes, shoulder-length half-up 3D hair, golden-yellow Brazil jersey with green V-collar & crest, dark brown wide-leg pleated trousers with gold-buckled belt, yellow wristband, black smartwatch, and white heeled sandals.

## Optional External `.glb` (glTF 2.0) Override Slot
If you export rigged Blender/Maya/MetaHuman `.glb` character models in the future, place them at:
- `app/src/main/assets/models/fardin.glb`
- `app/src/main/assets/models/riya.glb`
- `app/src/main/assets/models/<character_id>.glb`

`GlbModelRegistry.inspectModel(context, characterId)` detects valid binary glTF 2.0 headers (`glTF`, version 2).
