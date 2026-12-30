package io.legado.app.web.socket

import fi.iki.elonen.NanoHTTPD
import io.legado.app.R
import io.legado.app.data.appDb
import io.legado.app.model.Debug
import kotlinx.coroutines.CoroutineScope
import splitties.init.appCtx

/**
 * web端书源调试
 */
class BookSourceDebugWebSocket(handshakeRequest: NanoHTTPD.IHTTPSession) :
    BaseSourceDebugWebSocket(handshakeRequest) {

    override val notifyOnInvalidBean: Boolean = true

    override suspend fun CoroutineScope.onDebugRequest(debugBean: Map<String, String>) {
        val tag = debugBean["tag"]
        val key = debugBean["key"]
        if (tag.isNullOrBlank() || key.isNullOrBlank()) {
            closeDebug(appCtx.getString(R.string.cannot_empty))
            return
        }
        appDb.bookSourceDao.getBookSource(tag)?.let {
            Debug.callback = this@BookSourceDebugWebSocket
            Debug.startDebug(this, it, key)
        }
    }
}
