package com.iopo.chat

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.atomic.AtomicBoolean

class SupabaseRealtime(
    private val session: IopoSession,
    private val chatId: String?,
    private val onMessagesChanged: () -> Unit,
    private val onCallSignal: (JSONObject) -> Unit,
    private val onStatus: (String) -> Unit,
    private val onNotificationsChanged: () -> Unit = {}
) {
    private val client = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
    private val scheduler = Executors.newSingleThreadScheduledExecutor()
    private val stopped = AtomicBoolean(false)
    private val reconnectScheduled = AtomicBoolean(false)
    @Volatile private var socket: WebSocket? = null
    @Volatile private var joined = false
    private val topic = "realtime:iopo-" + (chatId ?: "inbox") + "-" + session.userId
    private val joinRef = "1"
    private var ref = 1
    @Volatile private var heartbeatTask: ScheduledFuture<*>? = null

    fun connect() {
        if (stopped.get()) return
        val base = BuildConfig.SUPABASE_URL
            .replace("https://", "wss://")
            .trimEnd('/')
        val key = URLEncoder.encode(BuildConfig.SUPABASE_PUBLISHABLE_KEY, "UTF-8")
        val request = Request.Builder()
            .url("$base/realtime/v1/websocket?apikey=$key&vsn=2.0.0")
            .build()
        socket = client.newWebSocket(request, listener)
    }

    private fun scheduleReconnect() {
        if (stopped.get() || !reconnectScheduled.compareAndSet(false, true)) return
        joined = false
        heartbeatTask?.cancel(false)
        socket?.close(1012, "reconnecting")
        onStatus("ارتباط لحظه‌ای قطع شد؛ تلاش دوباره…")
        try {
            scheduler.schedule({
                reconnectScheduled.set(false)
                if (!stopped.get()) connect()
            }, 3, TimeUnit.SECONDS)
        } catch (_: Exception) {
            reconnectScheduled.set(false)
        }
    }

    private val listener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            if (stopped.get()) {
                webSocket.close(1000, "chat closed")
                return
            }
            joined = false
            val changes = JSONArray()
            if (chatId != null) {
                changes.put(JSONObject().put("event", "INSERT").put("schema", "public")
                    .put("table", "messages").put("filter", "chat_id=eq.$chatId"))
                changes.put(JSONObject().put("event", "UPDATE").put("schema", "public")
                    .put("table", "messages").put("filter", "chat_id=eq.$chatId"))
            }
            changes.put(JSONObject().put("event", "INSERT").put("schema", "public")
                .put("table", "call_signals").put("filter", "recipient_id=eq.${session.userId}"))
            changes.put(JSONObject().put("event", "INSERT").put("schema", "public")
                .put("table", "notifications").put("filter", "user_id=eq.${session.userId}"))
            changes.put(JSONObject().put("event", "INSERT").put("schema", "public")
                .put("table", "message_reads"))
            val config = JSONObject()
                .put("broadcast", JSONObject().put("ack", false).put("self", false))
                .put("presence", JSONObject().put("enabled", false))
                .put("postgres_changes", changes)
                .put("private", false)
            val payload = JSONObject().put("config", config).put("access_token", session.accessToken)
            sendFrame(joinRef, joinRef, topic, "phx_join", payload)
            heartbeatTask?.cancel(false)
            heartbeatTask = scheduler.scheduleAtFixedRate({
                if (!stopped.get() && joined) {
                    val heartbeatRef = nextRef()
                    sendFrame(null, heartbeatRef, "phoenix", "heartbeat", JSONObject())
                }
            }, 25, 25, TimeUnit.SECONDS)
            onStatus("اتصال لحظه‌ای در حال راه‌اندازی است…")
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            try {
                val frame = JSONArray(text)
                if (frame.length() < 5) return
                val event = frame.optString(3)
                val payload = frame.optJSONObject(4) ?: JSONObject()
                when (event) {
                    "phx_reply" -> {
                        val status = payload.optString("status")
                        if (status == "ok") {
                            joined = true
                            reconnectScheduled.set(false)
                            onStatus("")
                        } else {
                            onStatus("اتصال لحظه‌ای برقرار نشد.")
                            scheduleReconnect()
                        }
                    }
                    "postgres_changes" -> {
                        val data = payload.optJSONObject("data") ?: return
                        when (data.optString("table")) {
                            "messages", "message_reads" -> onMessagesChanged()
                            "call_signals" -> data.optJSONObject("record")?.let(onCallSignal)
                            "notifications" -> onNotificationsChanged()
                        }
                    }
                    "phx_error", "phx_close" -> scheduleReconnect()
                }
            } catch (_: Exception) {
                // Ignore malformed frames; the next valid database event can still be processed.
            }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            scheduleReconnect()
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            scheduleReconnect()
        }
    }

    @Synchronized
    private fun nextRef(): String = (++ref).toString()

    private fun sendFrame(join: String?, messageRef: String, channel: String, event: String, payload: JSONObject) {
        val frame = JSONArray()
            .put(join ?: JSONObject.NULL)
            .put(messageRef)
            .put(channel)
            .put(event)
            .put(payload)
        socket?.send(frame.toString())
    }

    fun close() {
        if (!stopped.compareAndSet(false, true)) return
        joined = false
        heartbeatTask?.cancel(false)
        scheduler.shutdownNow()
        socket?.close(1000, "chat closed")
        socket = null
        client.dispatcher.executorService.shutdown()
    }
}
