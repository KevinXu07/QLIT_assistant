package com.schedule.qlit.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** 学习通登录表单编码：Base64 密文里的 '+' / '=' 必须百分号编码。 */
class JsonMapsUrlEncodeTest {

    @Test
    fun `plus and equals in base64 ciphertext are percent-encoded`() {
        val encoded = urlEncodeForm("zM1wF8yreifM0v+TKTdevg==")
        assertEquals("zM1wF8yreifM0v%2BTKTdevg%3D%3D", encoded)
        assertFalse(encoded.contains('+'))
    }

    @Test
    fun `non-ascii letters are utf8 percent-encoded`() {
        assertEquals("%E4%B8%AD%E6%96%87", urlEncodeForm("中文"))
    }
}
