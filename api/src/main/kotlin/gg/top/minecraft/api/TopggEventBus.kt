package gg.top.minecraft.api


class TopggEventBus {
    private val listeners = mutableMapOf<Class<*>, MutableList<(Any) -> Unit>>()

    fun <T : Any> register(eventClass: Class<T>, listener: (T) -> Unit) {
        listeners.computeIfAbsent(eventClass) { mutableListOf() }.add(@Suppress("UNCHECKED_CAST") (listener as (Any) -> Unit))
    }

    fun publish(event: Any) {
        listeners[event::class.java]?.forEach { it(event) }
    }
}