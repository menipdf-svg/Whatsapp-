package app.morphe.patches.whatsapp.shared

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

internal object Constants {
    val COMPATIBILITY_WHATSAPP = Compatibility(
        name = "WhatsApp",
        packageName = "com.whatsapp",
        appIconColor = 0x25D366,
        targets = listOf(
            // The patch finds the channel screens by name, so it is not tied to one version.
            AppTarget(version = null),
        ),
    )

    val COMPATIBILITY_WHATSAPP_BUSINESS = Compatibility(
        name = "WhatsApp Business",
        packageName = "com.whatsapp.w4b",
        appIconColor = 0x25D366,
        targets = listOf(
            AppTarget(version = null),
        ),
    )
}
