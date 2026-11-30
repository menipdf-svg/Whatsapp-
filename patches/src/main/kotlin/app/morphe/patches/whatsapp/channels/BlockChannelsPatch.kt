package app.morphe.patches.whatsapp.channels

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patches.whatsapp.shared.Constants.COMPATIBILITY_WHATSAPP
import app.morphe.patches.whatsapp.shared.Constants.COMPATIBILITY_WHATSAPP_BUSINESS
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import java.util.logging.Logger

/**
 * WhatsApp calls Channels "newsletters" inside the app. Activities must keep their names
 * (they are listed in the manifest), so every screen of Channels can be found by name,
 * with no dependence on the obfuscated code.
 */
private const val CHANNEL_WORD = "newsletter"

private const val ON_CREATE_DESCRIPTOR = "Landroid/os/Bundle;"

private fun Method.isOnCreate() =
    name == "onCreate" && parameterTypes.size == 1 && parameterTypes[0] == ON_CREATE_DESCRIPTOR

/**
 * The index of the instruction right after the call of super.onCreate(), or null
 * if the method has no such call.
 */
private fun Method.indexAfterSuperOnCreate(): Int? {
    val instructions = implementation?.instructions ?: return null
    instructions.forEachIndexed { index, instruction ->
        if (instruction.opcode != Opcode.INVOKE_SUPER && instruction.opcode != Opcode.INVOKE_SUPER_RANGE) {
            return@forEachIndexed
        }
        val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference
            ?: return@forEachIndexed
        if (reference.name == "onCreate" && reference.parameterTypes.toList() == listOf(ON_CREATE_DESCRIPTOR)) {
            return index + 1
        }
    }
    return null
}

@Suppress("unused")
val blockChannelsPatch = bytecodePatch(
    name = "Block channels",
    description = "Blocks WhatsApp Channels: every Channels screen closes the moment it opens, " +
        "including channels opened from a link or from a forwarded message.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_WHATSAPP, COMPATIBILITY_WHATSAPP_BUSINESS)

    execute {
        val logger = Logger.getLogger("BlockChannelsPatch")

        // Find the classes first, and change them after the iteration is done.
        val activities = mutableListOf<String>()
        classDefForEach { classDef ->
            val simpleName = classDef.type.substringAfterLast('/')
            if (!classDef.type.contains(CHANNEL_WORD, ignoreCase = true)) return@classDefForEach
            if (!simpleName.endsWith("Activity;")) return@classDefForEach

            val onCreate = classDef.methods.firstOrNull { it.isOnCreate() } ?: return@classDefForEach
            if (onCreate.indexAfterSuperOnCreate() != null) activities += classDef.type
        }

        var patched = 0
        activities.forEach { type ->
            val onCreate = mutableClassDefBy(type).methods.first { it.isOnCreate() }
            val index = onCreate.indexAfterSuperOnCreate() ?: return@forEach

            // Same effect as the user pressing back before the screen is even drawn.
            onCreate.addInstructions(
                index,
                """
                    invoke-virtual { p0 }, Landroid/app/Activity;->finish()V
                    return-void
                """,
            )
            patched++
        }

        if (patched == 0) {
            throw PatchException("Block channels: no Channels screen was found in this WhatsApp version")
        }

        logger.info("Block channels: closed $patched Channels screens")
    }
}
