package com.infsofit.crocaun.discovery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscoveryPortSlotsTest {
    @Test
    fun `Croc discovery uses all broadcast slots and first four unicast slots`() {
        val plan = buildSlotDiscoveryPlan(
            broadcastHosts = listOf("192.168.1.255", "255.255.255.255", "192.168.1.255"),
            unicastHosts = listOf("192.168.1.42", "192.168.1.42", "192.168.1.255"),
            basePort = 29008,
            maxHostTargets = 20,
        )

        assertEquals(3, plan.candidateHostCount)
        assertEquals(2, plan.selectedBroadcastHostCount)
        assertEquals(1, plan.selectedUnicastHostCount)
        assertEquals(0, plan.omittedHostCount)
        assertEquals(24, plan.targets.size)
        assertEquals((0..9).map { 29008 + it * 100 }, portsFor(plan, "192.168.1.255"))
        assertEquals((0..9).map { 29008 + it * 100 }, portsFor(plan, "255.255.255.255"))
        assertEquals((0..3).map { 29008 + it * 100 }, portsFor(plan, "192.168.1.42"))
        assertEquals(plan.targets.size, plan.targets.map { it.address.hostAddress to it.port }.toSet().size)
    }

    @Test
    fun `LAN chat discovery uses its own Windows slot base ports`() {
        val plan = buildSlotDiscoveryPlan(
            broadcastHosts = listOf("10.0.0.255"),
            unicastHosts = listOf("10.0.0.17"),
            basePort = 29015,
            maxHostTargets = 2,
        )

        assertEquals((0..9).map { 29015 + it * 100 }, portsFor(plan, "10.0.0.255"))
        assertEquals((0..3).map { 29015 + it * 100 }, portsFor(plan, "10.0.0.17"))
    }

    @Test
    fun `IP-target limit reserves capacity for broadcasts before unicast expansion`() {
        val plan = buildSlotDiscoveryPlan(
            broadcastHosts = listOf("10.0.0.255", "255.255.255.255"),
            unicastHosts = listOf("10.0.0.1", "10.0.0.2", "10.0.0.3"),
            basePort = 29008,
            maxHostTargets = 2,
        )

        assertEquals(5, plan.candidateHostCount)
        assertEquals(2, plan.selectedBroadcastHostCount)
        assertEquals(0, plan.selectedUnicastHostCount)
        assertEquals(3, plan.omittedHostCount)
        assertEquals(20, plan.targets.size)
        assertTrue(plan.targets.all { it.address.hostAddress.orEmpty() in setOf("10.0.0.255", "255.255.255.255") })
    }

    private fun portsFor(plan: SlotDiscoveryPlan, host: String): List<Int> =
        plan.targets.filter { it.address.hostAddress == host }.map { it.port }
}
