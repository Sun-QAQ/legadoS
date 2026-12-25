package io.legado.app.ui.book.agent

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import io.legado.app.data.entities.BookSource
import io.legado.app.exception.NoStackTraceException
import io.legado.app.model.analyzeRule.AnalyzeRule
import io.legado.app.model.analyzeRule.RuleData
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Comment
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/**
 * 书源开发与调试辅助工具集：
 * - HTML DOM 精简（保留书源关键标签和属性，剔除 script/style/svg/噪声属性）
 * - 页面快照缓存（供 inspect_page / test_rule 零网络开销复用）
 * - 定向 DOM/关键词检查（inspect_page）
 * - 离线规则沙盒测试（test_rule，复用 Legado 真实 AnalyzeRule）
 * - JSON Merge Patch 书源局部更新（patch_book_source）
 * - 工具参数严格解析与必填校验
 */
internal enum class PageResponseKind {
    HTML, JSON, XML, TEXT
}

internal data class FormSummary(
    val action: String,
    val method: String,
    val inputs: List<String>
)

internal data class SlimmedPage(
    val kind: PageResponseKind,
    val content: String,
    val totalLength: Int,
    val forms: List<FormSummary>,
    val truncated: Boolean
)

internal data class PageSnapshot(
    val pageId: String,
    val url: String,
    val statusCode: Int,
    val contentType: String,
    val body: String,
    val kind: PageResponseKind,
    val forms: List<FormSummary>
)

internal object HtmlDomSlimmer {

    private val HTML_TAG_HINT = Regex(
        "<(?:!doctype|html|head|body|div|ul|ol|li|dl|dt|dd|table|tr|td|a|p|span|form|section|article|main|h[1-6])\\b",
        RegexOption.IGNORE_CASE
    )
    private val XML_TAG_HINT = Regex("^\\s*<\\?xml\\b", RegexOption.IGNORE_CASE)
    private val STRIP_TAGS = setOf("script", "style", "svg", "noscript", "iframe", "canvas", "template")
    private val KEEP_ATTRIBUTES = setOf(
        "id", "class", "href", "src", "data-src", "data-original", "data-url", "data-href",
        "data-id", "data-book", "data-chapter", "data-bid", "data-cid",
        "action", "method", "name", "value", "type", "placeholder",
        "title", "alt", "content", "property", "charset", "rel", "lang"
    )
    private val WHITESPACE_RUN = Regex("[ \\t\\r]+")
    private val MULTI_NEWLINE = Regex("\\n{3,}")

    fun detectKind(rawBody: String, contentType: String? = null): PageResponseKind {
        val ct = contentType.orEmpty().lowercase()
        val trimmed = rawBody.trimStart()
        if (ct.contains("json")) {
            if (isValidJson(trimmed)) return PageResponseKind.JSON
        }
        if ((trimmed.startsWith("{") || trimmed.startsWith("[")) && isValidJson(trimmed)) {
            return PageResponseKind.JSON
        }
        if (ct.contains("html") || HTML_TAG_HINT.containsMatchIn(trimmed.take(4096))) {
            return PageResponseKind.HTML
        }
        if (ct.contains("xml") || XML_TAG_HINT.containsMatchIn(trimmed.take(256))) {
            return PageResponseKind.XML
        }
        return PageResponseKind.TEXT
    }

    fun extractForms(html: String): List<FormSummary> {
        if (html.isBlank()) return emptyList()
        val doc = runCatching { Jsoup.parse(html) }.getOrNull() ?: return emptyList()
        return doc.select("form").take(8).map { form ->
            val action = form.attr("action").trim()
            val method = form.attr("method").trim().uppercase().ifBlank { "GET" }
            val inputs = form.select("input, select, textarea").take(12).mapNotNull { input ->
                val name = input.attr("name").trim()
                val type = input.attr("type").trim().ifBlank { input.tagName() }
                val placeholder = input.attr("placeholder").trim()
                if (name.isBlank() && placeholder.isBlank()) return@mapNotNull null
                buildString {
                    append(name.ifBlank { "(unnamed)" })
                    append("[")
                    append(type)
                    if (placeholder.isNotBlank()) {
                        append(", placeholder=").append(placeholder.take(24))
                    }
                    append("]")
                }
            }
            FormSummary(action = action, method = method, inputs = inputs)
        }
    }

    fun slim(
        rawBody: String,
        maxChars: Int = 10_000,
        offset: Int = 0,
        contentType: String? = null
    ): SlimmedPage {
        val kind = detectKind(rawBody, contentType)
        val forms = if (kind == PageResponseKind.HTML) extractForms(rawBody) else emptyList()
        val normalized = when (kind) {
            PageResponseKind.HTML -> slimHtmlDom(rawBody)
            PageResponseKind.JSON -> rawBody.trim()
            PageResponseKind.XML -> rawBody.trim()
            PageResponseKind.TEXT -> rawBody.trim()
        }
        val safeOffset = offset.coerceIn(0, normalized.length)
        val safeMax = maxChars.coerceIn(200, 30_000)
        val end = (safeOffset + safeMax).coerceAtMost(normalized.length)
        val slice = normalized.substring(safeOffset, end)
        return SlimmedPage(
            kind = kind,
            content = slice,
            totalLength = normalized.length,
            forms = forms,
            truncated = end < normalized.length
        )
    }

    /**
     * 将 HTML 精简为保留 DOM 骨架与关键属性的结构化 HTML（用于 AI 分析选择器）。
     */
    fun slimHtmlDom(html: String): String {
        if (html.isBlank()) return ""
        val doc = runCatching { Jsoup.parse(html) }.getOrNull() ?: return html.trim()
        doc.outputSettings().prettyPrint(false)
        cleanElementInPlace(doc)
        val rawOut = doc.body().html().takeIf { it.isNotBlank() } ?: doc.html()
        return rawOut
            .replace(WHITESPACE_RUN, " ")
            .replace(Regex(">\\s+<"), ">\n<")
            .replace(MULTI_NEWLINE, "\n\n")
            .trim()
    }

    /**
     * 精简单个元素子树，供 inspect_page 返回局部 DOM 结构。
     */
    fun slimElement(element: Element, maxChars: Int = 2000): String {
        val clone = element.clone()
        cleanElementInPlace(clone)
        val out = clone.outerHtml()
            .replace(WHITESPACE_RUN, " ")
            .replace(Regex(">\\s+<"), ">\n<")
            .replace(MULTI_NEWLINE, "\n\n")
            .trim()
        return if (out.length > maxChars) out.take(maxChars) + "…[已截断]" else out
    }

    /**
     * 纯文本清洗：仅用于展示小说正文预览，绝不用于 HTML 结构分析。
     */
    fun cleanPlainText(text: String, maxChars: Int): String {
        return text
            .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<br\\s*/?\\s*>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<[^>]+>"), " ")
            .replace(Regex("[ \\t\\r]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
            .take(maxChars)
    }

    private fun cleanElementInPlace(root: Element) {
        val toRemove = ArrayList<Node>()
        collectNodesToClean(root, toRemove)
        toRemove.forEach { it.remove() }
    }

    private fun collectNodesToClean(node: Node, toRemove: MutableList<Node>) {
        when (node) {
            is Comment -> {
                toRemove.add(node)
                return
            }
            is TextNode -> {
                if (node.wholeText.isBlank()) {
                    toRemove.add(node)
                }
                return
            }
            is Element -> {
                val tag = node.tagName().lowercase()
                if (tag in STRIP_TAGS) {
                    toRemove.add(node)
                    return
                }
                if (node !is Document) {
                    val attrKeys = node.attributes().map { it.key }
                    for (key in attrKeys) {
                        val lower = key.lowercase()
                        if (lower !in KEEP_ATTRIBUTES) {
                            node.removeAttr(key)
                        } else {
                            val value = node.attr(key).trim()
                            if (value.isEmpty()) {
                                node.removeAttr(key)
                            } else if (value.startsWith("data:", ignoreCase = true) && value.length > 64) {
                                node.attr(key, "[data-uri]")
                            } else if (value.length > 300) {
                                node.attr(key, value.take(300) + "…")
                            }
                        }
                    }
                }
            }
        }
        val children = node.childNodes().toList()
        for (child in children) {
            collectNodesToClean(child, toRemove)
        }
    }

    private fun isValidJson(text: String): Boolean {
        if (text.isEmpty()) return false
        return runCatching {
            val el = JsonParser.parseString(text)
            el.isJsonObject || el.isJsonArray
        }.getOrDefault(false)
    }
}

internal class PageSnapshotCache(
    private val maxEntries: Int = 16,
    private val maxBodyChars: Int = 1_000_000
) {
    private val lock = Any()
    private var seq = 0
    private val map = object : LinkedHashMap<String, PageSnapshot>(maxEntries + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, PageSnapshot>?): Boolean {
            return size > maxEntries
        }
    }

    fun put(
        url: String,
        body: String,
        statusCode: Int = 200,
        contentType: String = ""
    ): PageSnapshot = synchronized(lock) {
        val id = "p${++seq}"
        val cappedBody = if (body.length > maxBodyChars) body.take(maxBodyChars) else body
        val kind = HtmlDomSlimmer.detectKind(cappedBody, contentType)
        val forms = if (kind == PageResponseKind.HTML) HtmlDomSlimmer.extractForms(cappedBody) else emptyList()
        val snapshot = PageSnapshot(
            pageId = id,
            url = url,
            statusCode = statusCode,
            contentType = contentType,
            body = cappedBody,
            kind = kind,
            forms = forms
        )
        map[id] = snapshot
        snapshot
    }

    fun get(pageId: String): PageSnapshot? = synchronized(lock) { map[pageId.trim()] }

    fun clear() = synchronized(lock) {
        map.clear()
        seq = 0
    }
}

internal object BookSourcePageInspector {

    fun formatFetchResult(
        snapshot: PageSnapshot,
        maxChars: Int = 10_000,
        offset: Int = 0
    ): String {
        val slimmed = HtmlDomSlimmer.slim(snapshot.body, maxChars = maxChars, offset = offset, contentType = snapshot.contentType)
        return buildString {
            appendLine("pageId=${snapshot.pageId}")
            appendLine("请求地址：${snapshot.url}")
            appendLine("HTTP状态：${snapshot.statusCode}，类型：${slimmed.kind.name}" +
                snapshot.contentType.takeIf { it.isNotBlank() }?.let { "（$it）" }.orEmpty())
            if (snapshot.forms.isNotEmpty()) {
                appendLine("页面表单摘要：")
                snapshot.forms.forEach { form ->
                    append("- action=\"${form.action}\" method=${form.method}")
                    if (form.inputs.isNotEmpty()) {
                        append(" inputs=${form.inputs.joinToString(", ")}")
                    }
                    appendLine()
                }
            }
            appendLine("内容片段（offset=$offset, 返回=${slimmed.content.length}/${slimmed.totalLength} 字符${if (slimmed.truncated) "，已截断" else ""}）：")
            appendLine(slimmed.content)
            if (slimmed.truncated) {
                append("提示：可用 inspect_page(pageId=\"${snapshot.pageId}\", selector=.../keyword=.../offset=${offset + slimmed.content.length}) 查看其余部分，或用 test_rule(pageId=\"${snapshot.pageId}\", ...) 离线验证选择器。")
            } else {
                append("提示：可用 test_rule(pageId=\"${snapshot.pageId}\", ...) 离线验证选择器与正则。")
            }
        }.trimEnd()
    }

    fun inspect(
        snapshot: PageSnapshot,
        selector: String? = null,
        keyword: String? = null,
        offset: Int = 0,
        maxChars: Int = 8_000
    ): String {
        val cleanSelector = selector?.trim().orEmpty()
        val cleanKeyword = keyword?.trim().orEmpty()
        if (cleanSelector.isNotEmpty()) {
            if (snapshot.kind != PageResponseKind.HTML && snapshot.kind != PageResponseKind.XML) {
                return "当前页面类型为 ${snapshot.kind.name}，不支持 CSS 选择器检查；请改用 keyword 或 offset，或使用 test_rule 测试 JSONPath。"
            }
            val doc = Jsoup.parse(snapshot.body, snapshot.url)
            val matched = runCatching { doc.select(cleanSelector) }.getOrElse { e ->
                return "CSS 选择器语法错误（$cleanSelector）：${e.localizedMessage ?: e.message}"
            }
            if (matched.isEmpty()) {
                return "选择器 `$cleanSelector` 在 ${snapshot.pageId} 中未匹配到任何元素。"
            }
            val perItemLimit = (maxChars / minOf(matched.size, 8).coerceAtLeast(1)).coerceIn(400, 2400)
            return buildString {
                appendLine("pageId=${snapshot.pageId}，选择器 `$cleanSelector` 共命中 ${matched.size} 个元素（展示前 ${minOf(matched.size, 8)} 个）：")
                matched.take(8).forEachIndexed { idx, el ->
                    appendLine("--- [$idx] ---")
                    appendLine(HtmlDomSlimmer.slimElement(el, perItemLimit))
                }
            }.trimEnd()
        }
        if (cleanKeyword.isNotEmpty()) {
            return if (snapshot.kind == PageResponseKind.HTML) {
                inspectHtmlByKeyword(snapshot, cleanKeyword, maxChars)
            } else {
                inspectTextByKeyword(snapshot, cleanKeyword, maxChars)
            }
        }
        return formatFetchResult(snapshot, maxChars = maxChars, offset = offset)
    }

    private fun inspectHtmlByKeyword(snapshot: PageSnapshot, keyword: String, maxChars: Int): String {
        val doc = Jsoup.parse(snapshot.body, snapshot.url)
        val candidates = doc.allElements.filter { el ->
            el.tagName().lowercase() !in setOf("html", "body", "head", "script", "style") &&
                (el.ownText().contains(keyword, ignoreCase = true) ||
                    el.attributes().any { it.value.contains(keyword, ignoreCase = true) })
        }
        if (candidates.isEmpty()) {
            return "在 ${snapshot.pageId} 中未找到包含关键词“$keyword”的 DOM 元素。"
        }
        val contexts = LinkedHashSet<Element>()
        for (el in candidates) {
            var ancestor: Element = el
            var steps = 0
            while (steps < 2 && ancestor.parent() != null && ancestor.parent()!!.tagName().lowercase() !in setOf("body", "html")) {
                ancestor = ancestor.parent()!!
                steps++
            }
            contexts.add(ancestor)
            if (contexts.size >= 6) break
        }
        val perItemLimit = (maxChars / contexts.size.coerceAtLeast(1)).coerceIn(500, 2500)
        return buildString {
            appendLine("pageId=${snapshot.pageId}，关键词“$keyword”命中 ${candidates.size} 处，展示 ${contexts.size} 段父级 DOM 上下文：")
            contexts.forEachIndexed { idx, el ->
                appendLine("--- [上下文 $idx] ---")
                appendLine(HtmlDomSlimmer.slimElement(el, perItemLimit))
            }
        }.trimEnd()
    }

    private fun inspectTextByKeyword(snapshot: PageSnapshot, keyword: String, maxChars: Int): String {
        val body = snapshot.body
        val snippets = ArrayList<String>()
        var searchFrom = 0
        val radius = 350
        while (snippets.size < 6 && searchFrom < body.length) {
            val found = body.indexOf(keyword, startIndex = searchFrom, ignoreCase = true)
            if (found < 0) break
            val start = (found - radius).coerceAtLeast(0)
            val end = (found + keyword.length + radius).coerceAtMost(body.length)
            snippets.add(body.substring(start, end))
            searchFrom = end
        }
        if (snippets.isEmpty()) {
            return "在 ${snapshot.pageId} 中未找到关键词“$keyword”。"
        }
        return buildString {
            appendLine("pageId=${snapshot.pageId}，关键词“$keyword”命中 ${snippets.size} 处：")
            var used = 0
            snippets.forEachIndexed { idx, snippet ->
                if (used >= maxChars) return@forEachIndexed
                val part = snippet.take((maxChars - used).coerceAtLeast(200))
                used += part.length
                appendLine("--- [片段 $idx] ---")
                appendLine(part)
            }
        }.trimEnd()
    }
}

internal object BookSourceRuleTester {

    fun test(
        snapshot: PageSnapshot,
        source: BookSource?,
        rule: String,
        listRule: String? = null,
        maxItems: Int = 5
    ): String {
        val cleanRule = rule.trim()
        val cleanListRule = listRule?.trim().orEmpty()
        if (cleanRule.isEmpty() && cleanListRule.isEmpty()) {
            return GSON.toJson(mapOf("ok" to false, "error" to "rule 和 listRule 不能同时为空"))
        }
        return try {
            val analyzeRule = AnalyzeRule(RuleData(), source)
            analyzeRule.setContent(snapshot.body, snapshot.url)
            if (cleanListRule.isNotEmpty()) {
                val elements = analyzeRule.getElements(cleanListRule)
                val limit = maxItems.coerceIn(1, 10)
                val samples = elements.take(limit).map { item ->
                    if (cleanRule.isEmpty()) {
                        when (item) {
                            is Element -> HtmlDomSlimmer.slimElement(item, 600)
                            else -> item.toString().take(600)
                        }
                    } else {
                        val sub = AnalyzeRule(RuleData(), source)
                        sub.setContent(item, snapshot.url)
                        sub.getString(cleanRule).take(500)
                    }
                }
                GSON.toJson(
                    mapOf(
                        "ok" to true,
                        "pageId" to snapshot.pageId,
                        "listRule" to cleanListRule,
                        "rule" to cleanRule,
                        "listCount" to elements.size,
                        "samples" to samples
                    )
                )
            } else {
                val strResult = analyzeRule.getString(cleanRule)
                val listResult = if (strResult.isBlank()) {
                    runCatching { analyzeRule.getStringList(cleanRule)?.take(maxItems.coerceIn(1, 10)) }.getOrNull()
                } else {
                    null
                }
                GSON.toJson(
                    mapOf(
                        "ok" to true,
                        "pageId" to snapshot.pageId,
                        "rule" to cleanRule,
                        "value" to strResult.take(2000),
                        "length" to strResult.length,
                        "listValues" to listResult
                    )
                )
            }
        } catch (e: Exception) {
            GSON.toJson(
                mapOf(
                    "ok" to false,
                    "pageId" to snapshot.pageId,
                    "listRule" to cleanListRule,
                    "rule" to cleanRule,
                    "error" to "${e.javaClass.simpleName}: ${e.localizedMessage ?: e.message ?: "规则执行异常"}"
                )
            )
        }
    }
}

internal object BookSourcePatcher {

    data class PatchResult(
        val source: BookSource,
        val changedKeys: List<String>
    )

    fun applyPatch(
        current: BookSource,
        patchJson: String,
        original: BookSource?
    ): PatchResult {
        val cleaned = extractJsonObjectString(patchJson)
        val patchObj = runCatching { JsonParser.parseString(cleaned).asJsonObject }
            .getOrElse { throw NoStackTraceException("patchJson 必须是合法的 JSON 对象：${it.localizedMessage ?: it.message}") }
        if (patchObj.size() == 0) {
            throw NoStackTraceException("patchJson 不能为空对象")
        }
        val baseObj = JsonParser.parseString(GSON.toJson(current)).asJsonObject
        val changedKeys = ArrayList<String>()
        mergeInto(baseObj, patchObj, prefix = "", changedKeys = changedKeys)
        val merged = GSON.fromJsonObject<BookSource>(baseObj.toString()).getOrNull()
            ?: throw NoStackTraceException("合并后的书源 JSON 无法解析为 BookSource")
        if (merged.bookSourceUrl.isBlank()) {
            throw NoStackTraceException("合并后 bookSourceUrl 不能为空")
        }
        if (original != null && merged.bookSourceUrl != original.bookSourceUrl) {
            throw NoStackTraceException("编辑已有书源时不可更换 bookSourceUrl")
        }
        return PatchResult(merged, changedKeys)
    }

    private fun mergeInto(
        target: JsonObject,
        patch: JsonObject,
        prefix: String,
        changedKeys: MutableList<String>
    ) {
        for ((key, value) in patch.entrySet()) {
            val fullKey = if (prefix.isEmpty()) key else "$prefix.$key"
            when {
                value.isJsonNull -> {
                    target.remove(key)
                    changedKeys.add("-$fullKey")
                }
                value.isJsonObject -> {
                    val existing = target.get(key)
                    if (existing != null && existing.isJsonObject) {
                        mergeInto(existing.asJsonObject, value.asJsonObject, fullKey, changedKeys)
                    } else {
                        target.add(key, value.deepCopy())
                        changedKeys.add(fullKey)
                    }
                }
                else -> {
                    target.add(key, value.deepCopy())
                    changedKeys.add(fullKey)
                }
            }
        }
    }

    private fun extractJsonObjectString(raw: String): String {
        val fenced = Regex("```(?:json)?\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE).find(raw)
        val candidate = (fenced?.groupValues?.getOrNull(1) ?: raw).trim()
        val start = candidate.indexOf('{')
        val end = candidate.lastIndexOf('}')
        return if (start >= 0 && end > start) candidate.substring(start, end + 1) else candidate
    }
}

internal object AgentToolArgumentValidator {

    sealed class ValidationResult {
        data class Valid(val arguments: JsonObject) : ValidationResult()
        data class Invalid(val errorMessage: String) : ValidationResult()
    }

    fun parseAndValidate(tool: AgentTool, rawArguments: String): ValidationResult {
        val requiredFields = tool.parameters.getAsJsonArray("required")
            ?.mapNotNull { it.takeIf { el -> el.isJsonPrimitive }?.asString }
            .orEmpty()
        val trimmed = rawArguments.trim()
        val parsed = if (trimmed.isEmpty()) {
            JsonObject()
        } else {
            val element: JsonElement = runCatching { JsonParser.parseString(trimmed) }
                .getOrElse { e ->
                    return ValidationResult.Invalid(
                        GSON.toJson(
                            mapOf(
                                "ok" to false,
                                "errorCode" to "INVALID_JSON",
                                "message" to "工具 ${tool.name} 的参数不是合法 JSON：${e.localizedMessage ?: e.message}。请修正 JSON 语法后重新调用。"
                            )
                        )
                    )
                }
            if (!element.isJsonObject) {
                return ValidationResult.Invalid(
                    GSON.toJson(
                        mapOf(
                            "ok" to false,
                            "errorCode" to "INVALID_ARGUMENTS_TYPE",
                            "message" to "工具 ${tool.name} 的参数必须是 JSON 对象（{...}）。"
                        )
                    )
                )
            }
            element.asJsonObject
        }

        val missing = requiredFields.filter { key ->
            val el = parsed.get(key)
            el == null || el.isJsonNull || (el.isJsonPrimitive && el.asJsonPrimitive.isString && el.asString.isBlank())
        }
        if (missing.isNotEmpty()) {
            return ValidationResult.Invalid(
                GSON.toJson(
                    mapOf(
                        "ok" to false,
                        "errorCode" to "MISSING_REQUIRED_ARGUMENTS",
                        "missing" to missing,
                        "message" to "工具 ${tool.name} 缺少必填参数：${missing.joinToString(", ")}。请补全后重新调用。"
                    )
                )
            )
        }
        return ValidationResult.Valid(parsed)
    }
}
