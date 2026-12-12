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
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import android.util.Log
import java.io.FileInputStream
import java.io.IOException

/** Local VPN that filters DNS over UDP/IPv4. */
class BlockVpnService : VpnService() {
    private class Session(val tunnel: ParcelFileDescriptor, val resolver: DnsNetworkResolver) {
        lateinit var queries: DnsQueryDispatcher
        var worker: Thread? = null
    }

    @Volatile private var session: Session? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val extraBlocklists by lazy { BlocklistSources.get(this) }
    private var loadingBlocklist = false
    private var loadGeneration = 0
    private var destroyed = false
    private var lastTunnelRecoveryMs: Long? = null

    override fun onCreate() {
        super.onCreate()
        currentService = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            val action = intent?.action
            val appRequestedForeground = Build.VERSION.SDK_INT >= 26 &&
                (action == ACTION_MANUAL_START || action == ACTION_RESTORE)
            // Honor startForegroundService even if authorization changed since the caller checked it.
            if (appRequestedForeground) startForeground(NOTIFICATION_ID, notification())

            val origin = when {
                action == ACTION_MANUAL_START -> VpnStartOrigin.MANUAL
                intent == null || action == ACTION_RESTORE -> VpnStartOrigin.RESTORE
                Build.VERSION.SDK_INT >= 29 && isAlwaysOn() -> VpnStartOrigin.SYSTEM_ALWAYS_ON
                Build.VERSION.SDK_INT < 29 && action == SERVICE_INTERFACE -> VpnStartOrigin.SYSTEM_ALWAYS_ON
                else -> VpnStartOrigin.RESTORE
            }
            val store = ProtectionStateStore(this)
            val snapshot = store.reconcileBoot()
            val shouldStart = ProtectionLifecyclePolicy.canStartVpn(
                snapshot, System.currentTimeMillis(), origin, store.wasVpnAuthorizationRevoked(),
            ) { prepare(this) == null }
            if (!shouldStart) {
                if (session != null || loadingBlocklist) return START_STICKY
                stopSelf(startId)
                return START_NOT_STICKY
            }
            if (session != null) {
                isRunning = true
                if (snapshot.mode !in setOf(ProtectionMode.WAITING, ProtectionMode.READY_TO_DISABLE)) {
                    store.save(snapshot.copy(mode = ProtectionMode.PROTECTED, waitStartedElapsedMs = null, disableUntilEpochMs = null))
                }
                return START_STICKY
            }
            if (loadingBlocklist) return START_STICKY
            if (!appRequestedForeground) startForeground(NOTIFICATION_ID, notification())
            loadingBlocklist = true
            isStarting = true
            val generation = ++loadGeneration
            Thread({
                val result = runCatching {
                    runCatching { extraBlocklists.entries() }.onFailure {
                        Log.w(TAG, "Unable to load user-added blocked sites", it)
                    }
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
        val resolver = DnsNetworkResolver(this)
        val tunnel = Builder()
            .setSession("Bloqueador DNS")
            .setMtu(1500)
            .addAddress("10.111.0.1", 32)
            .addDnsServer(DNS_ADDRESS)
            .addRoute(DNS_ADDRESS, 32)
            .allowFamily(OsConstants.AF_INET6)
            .setBlocking(false)
            .establish() ?: error("VPN interface could not be established.")
        val activeSession = Session(tunnel, resolver)
        activeSession.queries = DnsQueryDispatcher(
            { host -> repository.shouldBlock(host) || extraBlocklists.shouldBlock(host) },
            resolver::resolve,
        ) { query, response ->
            writeDnsResponse(activeSession, repository, query, response)
        }
        session = activeSession
        resolver.start(mainHandler)
        isRunning = true
        store.recordVpnEstablished()
        val snapshot = store.load()
        if (snapshot.mode !in setOf(ProtectionMode.WAITING, ProtectionMode.READY_TO_DISABLE)) {
            store.save(snapshot.copy(mode = ProtectionMode.PROTECTED, waitStartedElapsedMs = null, disableUntilEpochMs = null))
        }
        activeSession.worker = Thread({ processDns(activeSession, repository, store) }, "local-dns-vpn").also { it.start() }
    }

    private fun activationFailed(failure: Throwable) {
        Log.w(TAG, "Unable to establish the VPN", failure)
        loadingBlocklist = false
        isStarting = false
        recordError()
        closeSession()
        stopSelf()
    }

    private fun processDns(active: Session, repository: DomainBlocklistRepository, store: ProtectionStateStore) {
        try {
            val input = FileInputStream(active.tunnel.fileDescriptor)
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
                if (!query.destinationIp.contentEquals(DNS_IPV4)) continue
                active.queries.handle(query, store.safeSearchEnabled())
            }
        } catch (failure: Exception) {
            reportTunnelFailure(active, repository, failure)
        }
    }

    private fun writeDnsResponse(
        active: Session,
        repository: DomainBlocklistRepository,
        query: DnsPacketCodec.UdpQuery,
        response: ByteArray,
    ) {
        val packet = DnsPacketCodec.replyIpv4Udp(query, response)
        try {
            synchronized(active) {
                if (session === active) Os.write(active.tunnel.fileDescriptor, packet, 0, packet.size)
            }
        } catch (failure: ErrnoException) {
            // A full nonblocking tunnel can drop one datagram. The DNS client can retry it.
            if (failure.errno !in setOf(OsConstants.EAGAIN, OsConstants.ENOBUFS, OsConstants.EINTR)) {
                reportTunnelFailure(active, repository, failure)
            }
        } catch (failure: IOException) {
            reportTunnelFailure(active, repository, failure)
        }
    }

    private fun reportTunnelFailure(active: Session, repository: DomainBlocklistRepository, failure: Exception) {
        mainHandler.post {
            if (session === active) recoverTunnel(repository, failure)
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

    override fun onRevoke() {
        mainHandler.post {
            if (destroyed) return@post
            Log.i(TAG, "Android revoked VPN authorization")
            val store = ProtectionStateStore(this)
            store.recordVpnAuthorizationRevoked()
            val snapshot = store.load()
            if (ProtectionLifecyclePolicy.shouldRestoreAfterBoot(snapshot, System.currentTimeMillis())) recordError()
            stopFiltering()
            stopSelf()
        }
    }

    override fun onDestroy() {
        destroyed = true
        if (currentService === this) currentService = null
        stopFiltering()
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE) else stopForeground(true)
        super.onDestroy()
    }

    private fun stopFiltering() {
        loadGeneration++
        loadingBlocklist = false
        isStarting = false
        closeSession()
    }

    private fun closeSession() {
        val active = session ?: return
        session = null
        isRunning = false
        active.queries.close()
        synchronized(active) { runCatching { active.tunnel.close() } }
        active.resolver.close()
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
        private var currentService: BlockVpnService? = null
        val alwaysOnActive: Boolean
            get() = Build.VERSION.SDK_INT >= 29 && currentService?.isAlwaysOn() == true
        val lockdownActive: Boolean
            get() = Build.VERSION.SDK_INT >= 29 && currentService?.isLockdownEnabled() == true
        @Volatile var isRunning: Boolean = false
            private set
        @Volatile var isStarting: Boolean = false
            private set
        private const val TAG = "BoadVpn"
        private const val ACTION_MANUAL_START = "com.ba.protector.START_VPN"
        private const val ACTION_RESTORE = "com.ba.protector.RESTORE_VPN"
        private const val TUNNEL_RETRY_INTERVAL_MS = 60_000L
        private const val DNS_ADDRESS = "10.111.0.2"
        private val DNS_IPV4 = byteArrayOf(10, 111, 0, 2)
        private const val NOTIFICATION_ID = 1
        private const val CHANNEL_ID = "protection"

        /** Call only with existing Android VPN authorization. */
        fun startProtection(context: Context, automatic: Boolean = false) {
            check(prepare(context) == null) { "Complete Android VPN consent before starting protection." }
            val intent = Intent(context, BlockVpnService::class.java)
                .setAction(if (automatic) ACTION_RESTORE else ACTION_MANUAL_START)
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent) else context.startService(intent)
        }

        /** Persist an authorized disabled state before stopping, so destruction does not report a failure. */
        fun stopProtection(context: Context) {
            // Android can keep the service bound while its tunnel is open.
            currentService?.stopFiltering()
            context.stopService(Intent(context, BlockVpnService::class.java))
        }
    }
}
