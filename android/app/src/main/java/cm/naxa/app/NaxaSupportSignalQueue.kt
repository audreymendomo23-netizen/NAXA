package cm.naxa.app

import kotlinx.coroutines.channels.Channel

/** Ordered bounded delivery: no silent eviction or parallel SDP/ICE processing. */
internal class NaxaSupportSignalQueue<T>(capacity: Int = 128) {
    private val channel = Channel<T>(capacity)
    fun offer(value: T): Boolean = channel.trySend(value).isSuccess
    suspend fun consume(action: suspend (T) -> Unit) {
        for (value in channel) action(value)
    }
    fun close() { channel.close() }
}
