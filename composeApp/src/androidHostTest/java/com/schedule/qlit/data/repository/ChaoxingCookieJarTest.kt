package com.schedule.qlit.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 域感知 cookie 容器。
 *
 * 背景：超星在 passport2.chaoxing.com 与 mooc1-api.chaoxing.com 都会下发同名 host-only
 * cookie（route / k8s / jrose）。老实现 name→value 扁平存储，同名互顶、串域发送，
 * 导致登录成功后待办接口仍然回“请重新登录”。
 */
class ChaoxingCookieJarTest {

    private fun jar() = ChaoxingRepository.CookieJar()

    @Test
    fun `同名 host-only cookie 在不同域下互不覆盖`() {
        val j = jar()
        j.merge("passport2.chaoxing.com", "route=aaa; Path=/")
        j.merge("mooc1-api.chaoxing.com", "route=bbb; Path=/")

        assertEquals("route=aaa", j.header("passport2.chaoxing.com", "/fanyalogin"))
        assertEquals("route=bbb", j.header("mooc1-api.chaoxing.com", "/mooc-ans/work/transfer/stu-work"))
    }

    @Test
    fun `host-only cookie 不会外泄到其它域`() {
        val j = jar()
        j.merge("passport2.chaoxing.com", "JSESSIONID=s1; Path=/; HttpOnly")

        assertTrue(j.header("mooc1-api.chaoxing.com", "/mooc-ans/work/transfer/stu-work").isBlank())
        assertEquals("JSESSIONID=s1", j.header("passport2.chaoxing.com", "/fanyalogin"))
    }

    @Test
    fun `带 Domain 属性的一级域 cookie 会发往各子域`() {
        val j = jar()
        j.merge("passport2.chaoxing.com", "vc3=v; Domain=.chaoxing.com; Path=/")

        assertTrue(j.header("mooc1-api.chaoxing.com", "/mooc-ans/work/transfer/stu-work").contains("vc3=v"))
        assertTrue(j.header("passport2.chaoxing.com", "/fanyalogin").contains("vc3=v"))
    }

    @Test
    fun `path 不匹配的 cookie 不发送`() {
        val j = jar()
        j.merge("mooc1-api.chaoxing.com", "scope=1; Path=/mooc-ans/")

        assertTrue(j.header("mooc1-api.chaoxing.com", "/mycourse/backclazzdata").isBlank())
        assertTrue(j.header("mooc1-api.chaoxing.com", "/mooc-ans/work/transfer/stu-work").contains("scope=1"))
    }

    @Test
    fun `删除指令会把已有 cookie 摘掉`() {
        val j = jar()
        j.merge("h5api.m.taobao.com", "cookie2=keepme; Path=/; Domain=.taobao.com")
        assertTrue(j.names("h5api.m.taobao.com").contains("cookie2"))

        j.merge("h5api.m.taobao.com", "cookie2=gone; Path=/; Domain=.taobao.com; Max-Age=-1")
        assertFalse(j.names("h5api.m.taobao.com").contains("cookie2"))
    }

    @Test
    fun `结构化持久化可以原样读回`() {
        val j = jar()
        j.merge("passport2.chaoxing.com", "route=aaa; Path=/")
        j.merge("mooc1-api.chaoxing.com", "route=bbb; Path=/")
        j.merge("passport2.chaoxing.com", "vc3=v; Domain=.chaoxing.com; Path=/")

        val dump = j.toCookieString()
        assertTrue(dump.contains("Domain=passport2.chaoxing.com"))
        assertTrue(dump.contains("Domain=chaoxing.com"))

        val restored = jar()
        restored.merge("chaoxing.com", dump) // 模拟 loadCookieJar 的装载
        assertEquals("route=aaa", restored.header("passport2.chaoxing.com", "/fanyalogin"))
        assertEquals("route=bbb", restored.header("mooc1-api.chaoxing.com", "/mooc-ans/work/transfer/stu-work"))
        assertTrue(restored.header("mooc1-api.chaoxing.com", "/mooc-ans/work/transfer/stu-work").contains("vc3=v"))
    }

    @Test
    fun `空 jar 的 header 为空串`() {
        assertTrue(jar().header("mooc1-api.chaoxing.com", "/mooc-ans/work/transfer/stu-work").isBlank())
        assertTrue(jar().isEmpty())
    }
}
