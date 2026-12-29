package com.example.data.db

import com.example.browser.UrlUtils
import kotlinx.coroutines.flow.Flow

class BrowserRepository(private val dao: BrowserDao) {

    val bookmarks: Flow<List<BookmarkEntity>> = dao.observeBookmarks()
    val history: Flow<List<HistoryEntity>> = dao.observeHistory()
    val gpuEvents: Flow<List<GpuEventEntity>> = dao.observeGpuEvents()

    suspend fun addBookmark(title: String, url: String) {
        if (!UrlUtils.isAllowedWebUrl(url) || url == com.example.browser.HOME_URL) return
        val domain = UrlUtils.extractDomain(url)
        dao.deleteBookmarkByUrl(url)
        dao.insertBookmark(
            BookmarkEntity(
                title = title.ifBlank { domain },
                url = url,
                domain = domain
            )
        )
    }

    suspend fun removeBookmarkByUrl(url: String) {
        dao.deleteBookmarkByUrl(url)
    }

    suspend fun removeBookmarkById(id: Long) {
        dao.deleteBookmarkById(id)
    }

    suspend fun recordVisit(title: String, url: String, hadGpuUsage: Boolean = false) {
        if (!UrlUtils.isAllowedWebUrl(url) || url == com.example.browser.HOME_URL) return
        val domain = UrlUtils.extractDomain(url)
        dao.insertHistory(
            HistoryEntity(
                title = title.ifBlank { domain },
                url = url,
                domain = domain,
                hadGpuUsage = hadGpuUsage
            )
        )
    }

    suspend fun deleteHistoryItem(id: Long) {
        dao.deleteHistoryItem(id)
    }

    suspend fun clearHistory() {
        dao.clearHistory()
    }

    suspend fun logGpuEvent(
        url: String,
        eventType: String,
        message: String,
        resolved: Boolean = false
    ) {
        dao.insertGpuEvent(
            GpuEventEntity(
                url = url.take(300),
                eventType = eventType.take(48),
                message = message.take(300),
                resolved = resolved
            )
        )
    }

    suspend fun markEventsResolvedForUrl(url: String) {
        dao.markUrlEventsResolved(url)
    }

    suspend fun clearGpuEvents() {
        dao.clearGpuEvents()
    }
}
