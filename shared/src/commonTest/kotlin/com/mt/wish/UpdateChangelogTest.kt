package com.mt.wish

import com.mt.wish.data.update.ChangelogBlock
import com.mt.wish.data.update.ChangelogMarkdown
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class UpdateChangelogTest {
    @Test
    fun notificationSummaryStripsMarkdown() {
        val raw = """
            # v1.2.0

            - **修复** [登录问题](https://example.com)
            - 新增 `Markdown` 更新日志

            ```kotlin
            val hidden = true
            ```
            ---
        """.trimIndent()
        val plain = ChangelogMarkdown.toPlain(raw, maxLines = 3, maxChars = 240)
        assertEquals("v1.2.0\n修复 登录问题\n新增 Markdown 更新日志", plain)
    }

    @Test
    fun parsesCommonChangelogBlocks() {
        val raw = """
            ## 更新内容
            - **新功能**：自动检查
            - [x] 任务完成
            1. 第一步
            > 提示
            ---
            ```text
            code
            ```
        """.trimIndent()
        val blocks = ChangelogMarkdown.blocks(raw)
        assertTrue(blocks[0] is ChangelogBlock.Heading)
        assertEquals("更新内容", (blocks[0] as ChangelogBlock.Heading).text)
        assertEquals("**新功能**：自动检查", (blocks[1] as ChangelogBlock.Bullet).text)
        assertEquals("☑ 任务完成", (blocks[2] as ChangelogBlock.Bullet).text)
        assertEquals("1.", (blocks[3] as ChangelogBlock.Ordered).marker)
        assertEquals("提示", (blocks[4] as ChangelogBlock.Quote).text)
        assertEquals(ChangelogBlock.Divider, blocks[5])
        assertEquals("code", (blocks[6] as ChangelogBlock.CodeBlock).code)
    }
}
