package com.example.friendsfight.engine3d

import android.content.Context
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Integration bridge for optional external glTF 2.0 binary (.glb) character models
 * placed under `app/src/main/assets/models/<characterId>.glb`.
 *
 * When a studio-rigged .glb file is provided, this registry validates its glTF 2.0 header
 * and reports readiness; otherwise the engine seamlessly renders our sculpted photo-textured
 * 3D skeletal human rig.
 */
object GlbModelRegistry {
    private const val GLB_MAGIC = 0x46546C67 // "glTF"

    data class GlbAssetInfo(
        val characterId: String,
        val assetPath: String,
        val isPresent: Boolean,
        val version: Int = 0,
        val byteLength: Int = 0
    )

    fun inspectModel(context: Context, characterId: String): GlbAssetInfo {
        val path = "models/${characterId.lowercase()}.glb"
        return try {
            context.assets.open(path).use { stream ->
                val header = ByteArray(12)
                val read = stream.read(header)
                if (read == 12) {
                    val bb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
                    val magic = bb.int
                    val version = bb.int
                    val length = bb.int
                    GlbAssetInfo(
                        characterId = characterId,
                        assetPath = path,
                        isPresent = magic == GLB_MAGIC && version == 2,
                        version = version,
                        byteLength = length
                    )
                } else {
                    GlbAssetInfo(characterId, path, isPresent = false)
                }
            }
        } catch (_: Exception) {
            GlbAssetInfo(characterId, path, isPresent = false)
        }
    }
}
