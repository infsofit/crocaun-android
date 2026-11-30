package com.infsofit.crocaun.discovery

import java.net.InetAddress
import java.net.InetSocketAddress

internal const val DISCOVERY_PORT_SLOT_STEP = 100
internal const val DISCOVERY_BROADCAST_SLOT_COUNT = 10
internal const val DISCOVERY_UNICAST_SLOT_COUNT = 4

/** A bounded set of Windows-compatible UDP probes, with separate slot counts for broadcast and unicast. */
internal data class SlotDiscoveryPlan(
    val targets: List<InetSocketAddress>,
    val candidateHostCount: Int,
    val selectedBroadcastHostCount: Int,
    val selectedUnicastHostCount: Int,
) {
    val omittedHostCount: Int
        get() = candidateHostCount - selectedBroadcastHostCount - selectedUnicastHostCount
}

/**
 * Windows v1.12 probes all 10 port slots on each broadcast address and the first 4 slots on each
 * unicast address. The cap applies to distinct IP targets before slot expansion, reserving room
 * for broadcasts so a large subnet list cannot crowd out local broadcasts.
 */
internal fun buildSlotDiscoveryPlan(
    broadcastHosts: Collection<String>,
    unicastHosts: Collection<String>,
    basePort: Int,
    maxHostTargets: Int,
): SlotDiscoveryPlan {
    require(basePort in 1..(65_535 - DISCOVERY_PORT_SLOT_STEP * (DISCOVERY_BROADCAST_SLOT_COUNT - 1))) {
        "The base UDP port cannot fit all discovery slots."
    }
    require(maxHostTargets > 0) { "The IP-target limit must be positive." }

    val broadcasts = broadcastHosts.distinct().sorted()
    val unicast = unicastHosts.asSequence()
        .filterNot(broadcasts.toSet()::contains)
        .distinct()
        .sorted()
        .toList()
    val candidateHostCount = broadcasts.size + unicast.size
    val selectedBroadcasts = broadcasts.take(maxHostTargets)
    val selectedUnicast = unicast.take((maxHostTargets - selectedBroadcasts.size).coerceAtLeast(0))

    val targets = buildList {
        selectedBroadcasts.forEach { host ->
            addSlotTargets(host, basePort, DISCOVERY_BROADCAST_SLOT_COUNT)
        }
        selectedUnicast.forEach { host ->
            addSlotTargets(host, basePort, DISCOVERY_UNICAST_SLOT_COUNT)
        }
    }
    return SlotDiscoveryPlan(
        targets = targets,
        candidateHostCount = candidateHostCount,
        selectedBroadcastHostCount = selectedBroadcasts.size,
        selectedUnicastHostCount = selectedUnicast.size,
    )
}

private fun MutableList<InetSocketAddress>.addSlotTargets(host: String, basePort: Int, slotCount: Int) {
    val address = runCatching { InetAddress.getByName(host) }.getOrNull() ?: return
    for (slot in 0 until slotCount) {
        add(InetSocketAddress(address, basePort + slot * DISCOVERY_PORT_SLOT_STEP))
    }
}
