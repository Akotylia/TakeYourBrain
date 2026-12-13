package com.takeyourbrain.app.domain

import androidx.annotation.StringRes
import com.takeyourbrain.app.R

/**
 * Часть приложения, которую можно заблокировать, не блокируя приложение целиком.
 * Узнаём её на экране по id элементов (их видно через службу специальных возможностей).
 * Новый элемент — новая строка здесь и его тексты в strings.xml.
 *
 * Внимание: id — внутренние имена приложения, после его обновления они могут смениться.
 * Тогда смотрим новые через отладочный дамп (Настройки → Для разработчика) и дописываем сюда.
 */
enum class BlockableElement(
    val id: String,               // так элемент хранится в правиле
    val packageName: String,
    val viewIds: List<String>,    // любой из них виден на экране — значит, элемент открыт
    @StringRes val title: Int,        // переключатель на экране правила
    @StringRes val description: Int,  // пояснение под ним
    @StringRes val blockedToast: Int, // сообщение, когда закрыли
    @StringRes val limitToast: Int,   // сообщение, когда закрыли по лимиту
    @StringRes val summary: Int,      // в кратком описании правила: "заблокированы"
    @StringRes val summaryLimit: Int, // в кратком описании правила: "N в день"
) {
    YOUTUBE_SHORTS(
        id = "youtube_shorts",
        packageName = "com.google.android.youtube",
        viewIds = shortsIds("com.google.android.youtube"),
        title = R.string.element_youtube_shorts,
        description = R.string.element_youtube_shorts_desc,
        blockedToast = R.string.element_blocked_toast,
        limitToast = R.string.element_limit_toast,
        summary = R.string.summary_shorts,
        summaryLimit = R.string.summary_shorts_limit,
    ),

    // YouTube, пропатченный Morphe (свой пакет, внутри тот же YouTube): id те же, другая приставка.
    // Отдельный id элемента — свой лимит на Shorts
    MORPHE_SHORTS(
        id = "morphe_shorts",
        packageName = "app.morphe.android.youtube",
        viewIds = shortsIds("app.morphe.android.youtube"),
        title = R.string.element_youtube_shorts,
        description = R.string.element_youtube_shorts_desc,
        blockedToast = R.string.element_blocked_toast,
        limitToast = R.string.element_limit_toast,
        summary = R.string.summary_shorts,
        summaryLimit = R.string.summary_shorts_limit,
    ),

    // Reels в Instagram: вкладка Reels, а также Reels из ленты, "Интересного" и сообщений
    // (все открываются в одном полноэкранном плеере)
    INSTAGRAM_REELS(
        id = "instagram_reels",
        packageName = "com.instagram.android",
        viewIds = listOf(
            "com.instagram.android:id/clips_viewer_view_pager",
            "com.instagram.android:id/root_clips_layout",
            "com.instagram.android:id/clips_viewer_container",
        ),
        title = R.string.element_instagram_reels,
        description = R.string.element_instagram_reels_desc,
        blockedToast = R.string.element_reels_blocked_toast,
        limitToast = R.string.element_reels_limit_toast,
        summary = R.string.summary_reels,
        summaryLimit = R.string.summary_reels_limit,
    );

    companion object {
        /** Элементы, которые можно заблокировать в приложении [packageName]. */
        fun forPackage(packageName: String): List<BlockableElement> = entries.filter { it.packageName == packageName }

        fun byId(id: String): BlockableElement? = entries.firstOrNull { it.id == id }
    }
}

/** Плеер Shorts в YouTube (проверено в YouTube 21.42 и в YouTube Morphe): [pkg] — приставка id. */
private fun shortsIds(pkg: String) = listOf("reel_recycler", "reel_player_page_container", "reel_watch_player", "shorts_player_container")
    .map { "$pkg:id/$it" }
