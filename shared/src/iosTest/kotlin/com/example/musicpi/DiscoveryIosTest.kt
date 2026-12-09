package com.example.musicpi

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DiscoveryIosTest {
    private fun sockaddr(family: Int, vararg address: Int) =
        byteArrayOf(16, family.toByte(), 0x01, 0xBB.toByte(), *address.map { it.toByte() }.toByteArray(), 0, 0, 0, 0, 0, 0, 0, 0)

    @Test
    fun readsTheIpv4AddressTheAnnouncementResolvedTo() {
        assertEquals("192.168.1.97", ipv4Address(sockaddr(2, 192, 168, 1, 97)))
    }

    @Test
    fun skipsIpv6AndLinkLocalAddresses() {
        assertNull(ipv4Address(sockaddr(30, 0xFE, 0x80, 0, 0)), "IPv6")
        assertNull(ipv4Address(sockaddr(2, 169, 254, 3, 4)), "link-local")
        assertNull(ipv4Address(byteArrayOf(16, 2)), "too short")
    }
}
