package ru.gulaytochka.app.util

enum class HideCategory(
    val title: String,
    val subtitle: String,
) {
    MESSENGERS(
        title = "Мессенджеры",
        subtitle = "Telegram, WhatsApp, MAX, Signal…",
    ),
    MAPS(
        title = "Карты и навигация",
        subtitle = "Яндекс, Google, 2ГИС…",
    ),
    WORK(
        title = "Работа",
        subtitle = "Почта, Teams, Slack, Zoom…",
    ),
    SOCIAL(
        title = "Соцсети",
        subtitle = "Instagram, VK, TikTok…",
    ),
}

data class AppPreset(
    val title: String,
    val packages: List<String>,
    val category: HideCategory,
)

/**
 * Пресеты пакетов для Hide Mock / LSPosed scope.
 * Это памятка: отметьте нужные приложения в модуле Hide Mock.
 */
object HideMockCatalog {
    val all: List<AppPreset> = listOf(
        // Messengers
        AppPreset("Telegram", listOf("org.telegram.messenger", "org.telegram.messenger.web"), HideCategory.MESSENGERS),
        AppPreset("WhatsApp", listOf("com.whatsapp", "com.whatsapp.w4b"), HideCategory.MESSENGERS),
        AppPreset("MAX", listOf("ru.oneme.app", "ru.mail.messages", "com.vk.max"), HideCategory.MESSENGERS),
        AppPreset("Viber", listOf("com.viber.voip"), HideCategory.MESSENGERS),
        AppPreset("Signal", listOf("org.thoughtcrime.securesms"), HideCategory.MESSENGERS),
        AppPreset("Discord", listOf("com.discord"), HideCategory.MESSENGERS),
        AppPreset("Messenger", listOf("com.facebook.orca"), HideCategory.MESSENGERS),
        AppPreset("Snapchat", listOf("com.snapchat.android"), HideCategory.MESSENGERS),
        // Maps
        AppPreset("Яндекс Карты", listOf("ru.yandex.yandexmaps"), HideCategory.MAPS),
        AppPreset("Яндекс Навигатор", listOf("ru.yandex.yandexnavi"), HideCategory.MAPS),
        AppPreset("Google Maps", listOf("com.google.android.apps.maps"), HideCategory.MAPS),
        AppPreset("2ГИС", listOf("ru.dublgis.dgismobile"), HideCategory.MAPS),
        AppPreset("Citymapper", listOf("com.citymapper.app.release"), HideCategory.MAPS),
        // Work
        AppPreset("Gmail", listOf("com.google.android.gm"), HideCategory.WORK),
        AppPreset("Outlook", listOf("com.microsoft.office.outlook"), HideCategory.WORK),
        AppPreset("Microsoft Teams", listOf("com.microsoft.teams"), HideCategory.WORK),
        AppPreset("Slack", listOf("com.Slack"), HideCategory.WORK),
        AppPreset("Zoom", listOf("us.zoom.videomeetings"), HideCategory.WORK),
        AppPreset("Битрикс24", listOf("com.bitrix24.android"), HideCategory.WORK),
        AppPreset("Notion", listOf("notion.id"), HideCategory.WORK),
        // Social
        AppPreset("Instagram", listOf("com.instagram.android"), HideCategory.SOCIAL),
        AppPreset("VK", listOf("com.vkontakte.android"), HideCategory.SOCIAL),
        AppPreset("Одноклассники", listOf("ru.ok.android"), HideCategory.SOCIAL),
        AppPreset("TikTok", listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"), HideCategory.SOCIAL),
        AppPreset("Facebook", listOf("com.facebook.katana", "com.facebook.lite"), HideCategory.SOCIAL),
    )

    fun byCategory(category: HideCategory): List<AppPreset> =
        all.filter { it.category == category }

    fun selectedCount(category: HideCategory, selected: Set<String>): Int =
        byCategory(category).count { preset -> preset.packages.any { it in selected } }
}
