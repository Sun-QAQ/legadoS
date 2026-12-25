package io.legado.app.ui.book.agent

import com.google.gson.JsonParser
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.rule.SearchRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookSourceDebugSupportTest {

    private val sampleHtml = """
        <!DOCTYPE html>
        <html>
        <head>
            <title>示例小说站</title>
            <style>.hidden { display: none; }</style>
            <script>var secret = "should_be_removed";</script>
        </head>
        <body>
            <!-- 导航注释 -->
            <form action="/search.php" method="post" onclick="track()">
                <input type="text" name="searchkey" placeholder="输入书名" style="color:red" />
                <button type="submit">搜索</button>
            </form>
            <svg><path d="M0 0 L10 10" /></svg>
            <div id="result-list" class="book-list" data-noise="ignore">
                <div class="item" style="margin:4px">
                    <a class="title" href="/book/1001.html" onclick="go()">星海纪元</a>
                    <span class="author">测试作者甲</span>
                    <img data-src="https://img.example.com/1001.jpg" src="data:image/png;base64,${"A".repeat(120)}" />
                </div>
                <div class="item">
                    <a class="title" href="/book/1002.html">荒原行者</a>
                    <span class="author">测试作者乙</span>
                </div>
            </div>
        </body>
        </html>
    """.trimIndent()

    @Test
    fun `HtmlDomSlimmer保留关键DOM结构与属性并去除噪声与脚本`() {
        val slimmed = HtmlDomSlimmer.slim(sampleHtml, maxChars = 10_000)

        assertEquals(PageResponseKind.HTML, slimmed.kind)
        assertFalse(slimmed.truncated)
        assertTrue(slimmed.content.contains("<div id=\"result-list\" class=\"book-list\">"))
        assertTrue(slimmed.content.contains("href=\"/book/1001.html\""))
        assertTrue(slimmed.content.contains("data-src=\"https://img.example.com/1001.jpg\""))
        assertTrue(slimmed.content.contains("[data-uri]"))
        assertFalse(slimmed.content.contains("should_be_removed"))
        assertFalse(slimmed.content.contains("display: none"))
        assertFalse(slimmed.content.contains("导航注释"))
        assertFalse(slimmed.content.contains("onclick="))
        assertFalse(slimmed.content.contains("style="))
        assertFalse(slimmed.content.contains("<svg"))

        assertEquals(1, slimmed.forms.size)
        val form = slimmed.forms.first()
        assertEquals("/search.php", form.action)
        assertEquals("POST", form.method)
        assertTrue(form.inputs.any { it.startsWith("searchkey[text") })
    }

    @Test
    fun `HtmlDomSlimmer识别JSON响应并保持原始结构`() {
        val json = """{"code":0,"data":{"list":[{"title":"书名甲","id":101}]}}"""
        val slimmed = HtmlDomSlimmer.slim(json, contentType = "application/json; charset=utf-8")

        assertEquals(PageResponseKind.JSON, slimmed.kind)
        assertEquals(json, slimmed.content)
        assertTrue(slimmed.forms.isEmpty())
    }

    @Test
    fun `PageSnapshotCache与BookSourcePageInspector支持按选择器和关键词定位DOM`() {
        val cache = PageSnapshotCache(maxEntries = 2)
        val p1 = cache.put("https://example.com/search", sampleHtml, 200, "text/html")
        val p2 = cache.put("https://example.com/api", """{"books":[{"name":"星海纪元"}]}""", 200, "application/json")
        assertEquals("p1", p1.pageId)
        assertEquals("p2", p2.pageId)
        assertNotNull(cache.get("p1"))

        val bySelector = BookSourcePageInspector.inspect(p1, selector = ".book-list .item")
        assertTrue(bySelector.contains("共命中 2 个元素"))
        assertTrue(bySelector.contains("/book/1001.html"))
        assertTrue(bySelector.contains("/book/1002.html"))

        val byKeyword = BookSourcePageInspector.inspect(p1, keyword = "星海纪元")
        assertTrue(byKeyword.contains("book-list"))
        assertTrue(byKeyword.contains("href=\"/book/1001.html\""))

        val jsonByKeyword = BookSourcePageInspector.inspect(p2, keyword = "星海纪元")
        assertTrue(jsonByKeyword.contains("\"name\":\"星海纪元\""))

        // 写入第 3 页触发 LRU 淘汰最早未访问的 p2 或 p1
        cache.get("p1")
        val p3 = cache.put("https://example.com/3", "hello", 200, "text/plain")
        assertEquals("p3", p3.pageId)
        assertNotNull(cache.get("p1"))
        assertNull(cache.get("p2"))
    }

    @Test
    fun `BookSourcePatcher支持局部嵌套合并与删除字段并保护编辑源地址`() {
        val original = BookSource(
            bookSourceUrl = "https://example.com",
            bookSourceName = "示例源",
            searchUrl = "/search?q={{key}}",
            ruleSearch = SearchRule(
                bookList = "class.item",
                name = "class.title@text",
                author = "class.old-author@text",
                bookUrl = "tag.a@href"
            )
        )

        val patched = BookSourcePatcher.applyPatch(
            current = original,
            patchJson = """{"ruleSearch":{"author":"class.author@text","intro":null},"header":"{\"Referer\":\"https://example.com\"}"}""",
            original = original
        )

        assertEquals("https://example.com", patched.source.bookSourceUrl)
        assertEquals("class.item", patched.source.ruleSearch?.bookList)
        assertEquals("class.title@text", patched.source.ruleSearch?.name)
        assertEquals("class.author@text", patched.source.ruleSearch?.author)
        assertEquals("tag.a@href", patched.source.ruleSearch?.bookUrl)
        assertTrue(patched.changedKeys.contains("ruleSearch.author"))
        assertTrue(patched.changedKeys.contains("-ruleSearch.intro"))

        val urlChangeResult = runCatching {
            BookSourcePatcher.applyPatch(
                current = original,
                patchJson = """{"bookSourceUrl":"https://other.example.com"}""",
                original = original
            )
        }
        assertTrue(urlChangeResult.isFailure)
    }

    @Test
    fun `AgentToolArgumentValidator拒绝畸形JSON与缺失必填参数`() {
        val tool = checkNotNull(AgentTools.find("inspect_page"))

        val invalidJson = AgentToolArgumentValidator.parseAndValidate(tool, "{bad json")
        assertTrue(invalidJson is AgentToolArgumentValidator.ValidationResult.Invalid)
        val invalidObj = JsonParser.parseString((invalidJson as AgentToolArgumentValidator.ValidationResult.Invalid).errorMessage).asJsonObject
        assertFalse(invalidObj.get("ok").asBoolean)
        assertEquals("INVALID_JSON", invalidObj.get("errorCode").asString)

        val missingRequired = AgentToolArgumentValidator.parseAndValidate(tool, "{}")
        assertTrue(missingRequired is AgentToolArgumentValidator.ValidationResult.Invalid)
        val missingObj = JsonParser.parseString((missingRequired as AgentToolArgumentValidator.ValidationResult.Invalid).errorMessage).asJsonObject
        assertEquals("MISSING_REQUIRED_ARGUMENTS", missingObj.get("errorCode").asString)

        val valid = AgentToolArgumentValidator.parseAndValidate(tool, """{"pageId":"p1","selector":".item"}""")
        assertTrue(valid is AgentToolArgumentValidator.ValidationResult.Valid)
        assertEquals("p1", (valid as AgentToolArgumentValidator.ValidationResult.Valid).arguments.get("pageId").asString)
    }

    @Test
    fun `BookSourceAgent验证关键词优先级与历史大体积结果折叠正确`() {
        val source = BookSource(
            bookSourceUrl = "https://example.com",
            ruleSearch = SearchRule(checkKeyWord = "规则内测试词")
        )
        assertEquals("显式词", BookSourceAgent.resolveValidationKeyword("显式词", source, "调试词"))
        assertEquals("规则内测试词", BookSourceAgent.resolveValidationKeyword(null, source, "调试词"))
        val sourceWithoutCheck = BookSource(bookSourceUrl = "https://example.com")
        assertEquals("调试词", BookSourceAgent.resolveValidationKeyword(null, sourceWithoutCheck, "调试词"))
        assertEquals("斗破苍穹", BookSourceAgent.resolveValidationKeyword(null, sourceWithoutCheck, null))

        val hugePage = "pageId=p1\n请求地址：https://example.com\n" + "<div>x</div>".repeat(400)
        val turns = listOf(
            AgentChatTurn("user", "创建书源"),
            AgentChatTurn("assistant", "第1轮"),
            AgentChatTurn("tool", hugePage, toolCallId = "c1"),
            AgentChatTurn("assistant", "第2轮"),
            AgentChatTurn("tool", "短结果", toolCallId = "c2"),
            AgentChatTurn("assistant", "第3轮"),
            AgentChatTurn("tool", hugePage, toolCallId = "c3")
        )
        val compacted = BookSourceAgent.compactHistoryTurns(turns, keepRecentAssistantTurns = 2, largeThreshold = 200)
        assertTrue(compacted[2].content.contains("历史工具结果已折叠"))
        assertTrue(compacted[2].content.contains("inspect_page(pageId=\"p1\""))
        assertEquals(hugePage, compacted[6].content)
    }
}
