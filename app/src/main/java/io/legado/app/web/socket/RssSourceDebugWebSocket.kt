package io.legado.app.web.socket

import fi.iki.elonen.NanoHTTPD
import io.legado.app.R
import io.legado.app.data.appDb
import io.legado.app.model.Debug
import kotlinx.coroutines.CoroutineScope
import splitties.init.appCtx

/**
 * web端订阅源调试
 */
class RssSourceDebugWebSocket(handshakeRequest: NanoHTTPD.IHTTPSession) :
    BaseSourceDebugWebSocket(handshakeRequest) {

    override suspend fun CoroutineScope.onDebugRequest(debugBean: Map<String, String>) {
        val tag = debugBean["tag"]
        if (tag.isNullOrBlank()) {
            closeDebug(appCtx.getString(R.string.cannot_empty))
            return
        }
        appDb.rssSourceDao.getByKey(tag)?.let {
            Debug.callback = this@RssSourceDebugWebSocket
            Debug.startDebug(this, it)
        }
    }
}
