package io.legado.app

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.legado.app.data.AppDatabase
import io.legado.app.data.DatabaseMigrations
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InnerModeMigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    @Test
    fun migrate94To95AddsDefaultInnerModeColumnAndUpdatesView() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dbName = "inner-mode-migration-test"
        context.deleteDatabase(dbName)
        helper.createDatabase(dbName, 94).apply {
            execSQL(
                """INSERT INTO book_sources
                (bookSourceUrl, bookSourceName, bookSourceType, customOrder, enabled, enabledExplore, lastUpdateTime, respondTime, weight)
                VALUES ('https://source.test', '测试书源', 0, 1, 1, 1, 0, 180000, 0)"""
            )
            execSQL(
                """INSERT INTO rssSources
                (sourceUrl, sourceName, sourceIcon, enabled, singleUrl, articleStyle, enableJs, loadWithBaseUrl, lastUpdateTime, customOrder)
                VALUES ('https://rss.test', '测试订阅', '', 1, 0, 0, 1, 1, 0, 1)"""
            )
            execSQL(
                """INSERT INTO books
                (bookUrl, tocUrl, origin, originName, name, author, type, `group`, latestChapterTime, lastCheckTime, lastCheckCount, totalChapterNum, durChapterIndex, durChapterPos, durChapterTime, canUpdate, `order`, originOrder, syncTime)
                VALUES ('/local/test.txt', '', 'loc_book', 'test.txt', '本地书', '作者', 32, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0)"""
            )
            close()
        }

        try {
            val db = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
                .addMigrations(*DatabaseMigrations.migrations)
                .allowMainThreadQueries()
                .build()
            try {
                val source = requireNotNull(db.bookSourceDao.getBookSource("https://source.test"))
                assertEquals(0, source.innerMode)

                val sourcePart = requireNotNull(db.bookSourceDao.getBookSourcePart("https://source.test"))
                assertEquals(0, sourcePart.innerMode)

                val rss = requireNotNull(db.rssSourceDao.getByKey("https://rss.test"))
                assertEquals(0, rss.innerMode)

                val book = requireNotNull(db.bookDao.getBook("/local/test.txt"))
                assertEquals(0, book.innerMode)

                db.bookSourceDao.setInnerMode("https://source.test", 1)
                db.rssSourceDao.setInnerMode("https://rss.test", 1)
                db.bookDao.setInnerMode("/local/test.txt", 1)

                assertEquals(listOf("https://source.test"), db.bookSourceDao.getInnerModeUrls())
                assertEquals(listOf("https://rss.test"), db.rssSourceDao.getInnerModeUrls())
                assertEquals(1, db.bookDao.getBook("/local/test.txt")?.innerMode)
            } finally {
                db.close()
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }
}
