package ru.gulaytochka.app.util

data class SocialPreset(
    val title: String,
    val packages: List<String>,
)

object SocialPresets {
    val all = listOf(
        SocialPreset("Instagram", listOf("com.instagram.android")),
        SocialPreset("Telegram", listOf("org.telegram.messenger", "org.telegram.messenger.web")),
        SocialPreset("WhatsApp", listOf("com.whatsapp", "com.whatsapp.w4b")),
        SocialPreset("MAX", listOf("ru.oneme.app", "ru.mail.messages", "com.vk.max")),
        SocialPreset("VK", listOf("com.vkontakte.android")),
        SocialPreset("Одноклассники", listOf("ru.ok.android")),
        SocialPreset("TikTok", listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill")),
        SocialPreset("Facebook", listOf("com.facebook.katana", "com.facebook.lite")),
        SocialPreset("Messenger", listOf("com.facebook.orca")),
        SocialPreset("Snapchat", listOf("com.snapchat.android")),
        SocialPreset("Discord", listOf("com.discord")),
        SocialPreset("Viber", listOf("com.viber.voip")),
        SocialPreset("Signal", listOf("org.thoughtcrime.securesms")),
    )
}
