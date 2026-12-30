package io.legado.app.ui.book.agent

internal open class AgentIdSelection(
    private val load: () -> Long,
    private val save: (Long) -> Unit
) {
    var currentId: Long = load().coerceAtLeast(0L)
        private set

    fun select(id: Long) {
        currentId = id.coerceAtLeast(0L)
        save(currentId)
    }

    fun reload(): Long {
        currentId = load().coerceAtLeast(0L)
        return currentId
    }

    protected fun resolveFirstAvailable(availableIds: List<Long>): Long {
        val resolvedId = currentId.takeIf { it in availableIds }
            ?: availableIds.firstOrNull()
            ?: 0L
        if (resolvedId != currentId) {
            select(resolvedId)
        }
        return currentId
    }

    protected fun resolveOrZero(availableIds: Set<Long>): Long {
        if (currentId != 0L && currentId !in availableIds) {
            select(0L)
        }
        return currentId
    }
}

internal class AgentSupplierSelection(
    load: () -> Long,
    save: (Long) -> Unit
) : AgentIdSelection(load, save) {
    fun resolve(availableIds: List<Long>): Long = resolveFirstAvailable(availableIds)
}

internal typealias AgentImageSourceSelection = AgentSupplierSelection

internal typealias AgentSearchSourceSelection = AgentSupplierSelection

internal class AgentPersonaSelection(
    load: () -> Long,
    save: (Long) -> Unit
) : AgentIdSelection(load, save) {
    fun resolve(availableIds: Set<Long>): Long = resolveOrZero(availableIds)
}
