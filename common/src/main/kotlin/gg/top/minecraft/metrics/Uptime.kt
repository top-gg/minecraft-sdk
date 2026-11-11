package gg.top.minecraft.metrics

import java.lang.management.ManagementFactory

fun jvmUptimeSeconds(): Long = ManagementFactory.getRuntimeMXBean().uptime / 1000
