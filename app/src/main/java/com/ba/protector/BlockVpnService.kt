package com.ba.protector

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.system.OsConstants
import android.system.Os
import android.system.StructPollfd
import android.util.Log
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress

/** DNS-only local VPN. See docs/blocklist-source.md for coverage and bypass limitations. */
class BlockVpnService : VpnService() {
    private class Session(val tunnel: ParcelFileDescriptor) {
        @Volatile var socket: DatagramSocket? = null
        var worker: Thread? = null
    }

    @Volatile private var session: Session? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var loadingBlocklist = false
    private var loadGeneration = 0
    private var destroyed = false
    private var lastTunnelRecoveryMs: Long? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val store = ProtectionStateStore(this)
        if (intent == null) {
            val snapshot = store.reconcileBoot()
            if (store.wasVpnAuthorizationRevoked() ||
                !ProtectionLifecyclePolicy.shouldRestoreAfterBoot(snapshot, System.currentTimeMillis())) {
                stopSelf()
                return START_NOT_STICKY
            }
        }
        if (session != null && prepare(this) == null) {
            isRunning = true
            val snapshot = store.load()
            if (snapshot.mode !in setOf(ProtectionMode.WAITING, ProtectionMode.READY_TO_DISABLE)) {
                store.save(snapshot.copy(mode = ProtectionMode.PROTECTED, waitStartedElapsedMs = null, disableUntilEpochMs = null))
            }
            return START_STICKY
        }
        if (loadingBlocklist) return START_STICKY
        closeSession()
        try {
            startForeground(NOTIFICATION_ID, notification())
            check(prepare(this) == null) { "VPN authorization is missing." }
            store.reconcileBoot()
            check(store.load().message.isNotBlank()) { "Personal message is required." }
            loadingBlocklist = true
            isStarting = true
            val generation = ++loadGeneration
            Thread({
                val result = runCatching {
                    DomainBlocklistRepository(this).also {
                        check(!it.isEmpty()) { "Blocklist is empty." }
                    }
                }
                mainHandler.post {
                    if (generation != loadGeneration) return@post
                    loadingBlocklist = false
                    result.fold(
                        onSuccess = { repository ->
                            try {
                                establishVpn(store, repository)
                            } catch (failure: Exception) {
                                activationFailed(failure)
                            }
                        },
                        onFailure = ::activationFailed,
                    )
                    isStarting = false
                }
            }, "load-domain-blocklist").start()
        } catch (failure: Exception) {
            activationFailed(failure)
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun establishVpn(store: ProtectionStateStore, repository: DomainBlocklistRepository) {
        check(prepare(this) == null) { "VPN authorization is missing." }
        val tunnel = Builder()
            .setSession("Bloqueador DNS")
            .setMtu(1500)
            .addAddress("10.111.0.1", 32)
            .addDnsServer(DNS_ADDRESS)
            .addRoute(DNS_ADDRESS, 32)
            .allowFamily(OsConstants.AF_INET6)
            .setBlocking(false)
            .establish() ?: error("VPN interface could not be established.")
        val activeSession = Session(tunnel)
        session = activeSession
        isRunning = true
        store.recordVpnEstablished()
        val snapshot = store.load()
        if (snapshot.mode !in setOf(ProtectionMode.WAITING, ProtectionMode.READY_TO_DISABLE)) {
            store.save(snapshot.copy(mode = ProtectionMode.PROTECTED, waitStartedElapsedMs = null, disableUntilEpochMs = null))
        }
        activeSession.worker = Thread({ processDns(activeSession, repository) }, "local-dns-vpn").also { it.start() }
    }

    private fun activationFailed(failure: Throwable) {
        Log.w(TAG, "Unable to establish the VPN", failure)
        loadingBlocklist = false
        isStarting = false
        recordError()
        closeSession()
        stopSelf()
    }

    private fun processDns(active: Session, repository: DomainBlocklistRepository) {
        try {
            val input = FileInputStream(active.tunnel.fileDescriptor)
            val output = FileOutputStream(active.tunnel.fileDescriptor)
            val buffer = ByteArray(65535)
            val poll = StructPollfd().apply {
                fd = active.tunnel.fileDescriptor
                events = OsConstants.POLLIN.toShort()
            }
            while (session === active) {
                if (Os.poll(arrayOf(poll), 1000) == 0) continue
                if (session !== active) break
                val length = input.read(buffer)
                check(length > 0) { "VPN interface closed." }
                val query = DnsPacketCodec.parseIpv4Udp(buffer, length) ?: continue
                if (!query.destinationIp.contentEquals(byteArrayOf(10, 111, 0, 2))) continue
                val host = DnsPacketCodec.questionHost(query.payload) ?: continue
                val response = if (repository.shouldBlock(host)) {
                    DnsPacketCodec.errorResponse(query.payload, 3)
                } else {
                    (if (ProtectionStateStore(this).safeSearchEnabled()) DnsPacketCodec.safeSearchResponse(query.payload) else null)
                        ?: forward(active, query.payload) ?: DnsPacketCodec.errorResponse(query.payload, 2)
                }
                if (response != null && session === active) output.write(DnsPacketCodec.replyIpv4Udp(query, response))
            }
        } catch (failure: Exception) {
            mainHandler.post {
                if (session === active) recoverTunnel(repository, failure)
            }
        }
    }

    private fun recoverTunnel(repository: DomainBlocklistRepository, failure: Exception) {
        Log.w(TAG, "VPN packet loop interrupted", failure)
        closeSession()
        val store = ProtectionStateStore(this)
        val snapshot = store.load()
        if (!ProtectionLifecyclePolicy.shouldRestoreAfterBoot(snapshot, System.currentTimeMillis())) {
            stopSelf()
            return
        }
        val now = SystemClock.elapsedRealtime()
        val lastRecovery = lastTunnelRecoveryMs
        if (prepare(this) != null || (lastRecovery != null && now - lastRecovery < TUNNEL_RETRY_INTERVAL_MS)) {
            recordError()
            stopSelf()
            return
        }
        lastTunnelRecoveryMs = now
        try {
            establishVpn(store, repository)
        } catch (retryFailure: Exception) {
            activationFailed(retryFailure)
        }
    }

    private fun forward(active: Session, query: ByteArray): ByteArray? = try {
        DatagramSocket().use { socket ->
            active.socket = socket
            if (session !== active) return@use null
            check(protect(socket)) { "Could not protect upstream DNS socket." }
            socket.soTimeout = 3000
            socket.connect(InetSocketAddress("1.1.1.1", 53))
            socket.send(DatagramPacket(query, query.size))
            val packet = DatagramPacket(ByteArray(65507), 65507)
            socket.receive(packet)
            val response = packet.data.copyOf(packet.length)
            response.takeIf {
                it.size >= 12 && it[0] == query[0] && it[1] == query[1] && it[2].toInt() and 0x80 != 0
            }
        }
    } catch (_: IOException) {
        // An unavailable upstream network only fails this DNS query.
        null
    } finally {
        active.socket = null
    }

    override fun onRevoke() {
        mainHandler.post {
            if (destroyed) return@post
            loadGeneration++
            loadingBlocklist = false
            isStarting = false
            Log.i(TAG, "Android revoked VPN authorization")
            val store = ProtectionStateStore(this)
            store.recordVpnAuthorizationRevoked()
            val snapshot = store.load()
            if (ProtectionLifecyclePolicy.shouldRestoreAfterBoot(snapshot, System.currentTimeMillis())) recordError()
            closeSession()
            stopSelf()
        }
    }

    override fun onDestroy() {
        destroyed = true
        loadGeneration++
        loadingBlocklist = false
        isStarting = false
        closeSession()
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE) else stopForeground(true)
        super.onDestroy()
    }

    private fun closeSession() {
        val active = session ?: return
        session = null
        isRunning = false
        active.socket?.close()
        runCatching { active.tunnel.close() }
        active.worker?.interrupt()
    }

    private fun recordError() {
        val store = ProtectionStateStore(this)
        store.save(store.load().copy(mode = ProtectionMode.PROTECTION_ERROR))
    }

    private fun notification(): Notification {
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Proteção de sites", NotificationManager.IMPORTANCE_LOW),
            )
        }
        val launch = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL_ID) else Notification.Builder(this)
        return builder.setSmallIcon(R.drawable.notification_anchor)
            .setContentTitle("Filtro DNS ativo")
            .setContentText("Toque para abrir o Bloqueador")
            .setOngoing(true)
            .setContentIntent(launch)
            .build()
    }

    companion object {
        @Volatile var isRunning: Boolean = false
            private set
        @Volatile var isStarting: Boolean = false
            private set
        private const val TAG = "BoadVpn"
        private const val TUNNEL_RETRY_INTERVAL_MS = 60_000L
        private const val DNS_ADDRESS = "10.111.0.2"
        private const val NOTIFICATION_ID = 1
        private const val CHANNEL_ID = "protection"

        /** Call after the Activity has completed the Android VPN consent flow. */
        fun startProtection(context: Context) {
            check(prepare(context) == null) { "Complete Android VPN consent before starting protection." }
            val intent = Intent(context, BlockVpnService::class.java)
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent) else context.startService(intent)
        }

        /** Persist an authorized disabled state before stopping, so destruction does not report a failure. */
        fun stopProtection(context: Context) {
            context.stopService(Intent(context, BlockVpnService::class.java))
        }
    }
}
