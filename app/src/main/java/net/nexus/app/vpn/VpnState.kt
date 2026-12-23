package net.nexus.app.vpn

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class VpnStatus { DISCONNECTED, CONNECTING, CONNECTED, ERROR }

/** Process-wide VPN state; written by [NexusVpnService], observed by the UI. */
object VpnState {
    private val _status = MutableStateFlow(VpnStatus.DISCONNECTED)
    val status: StateFlow<VpnStatus> = _status

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _connectedAt = MutableStateFlow(0L)
    val connectedAt: StateFlow<Long> = _connectedAt

    private val _serverId = MutableStateFlow<String?>(null)
    val serverId: StateFlow<String?> = _serverId

    private val _serverName = MutableStateFlow<String?>(null)
    val serverName: StateFlow<String?> = _serverName

    private val _isAutoSelected = MutableStateFlow(false)
    val isAutoSelected: StateFlow<Boolean> = _isAutoSelected

    private val _sessionRxBytes = MutableStateFlow(0L)

    private val _sessionTxBytes = MutableStateFlow(0L)

    private val _rxSpeedBps = MutableStateFlow(0L)
    val rxSpeedBps: StateFlow<Long> = _rxSpeedBps

    private val _txSpeedBps = MutableStateFlow(0L)
    val txSpeedBps: StateFlow<Long> = _txSpeedBps

    /** Auto is comparing servers before it connects: who takes part and who has answered. Null at any other time. */
    class Scan(val ids: Set<String>, val pings: Map<String, Int>)
    private val _scan = MutableStateFlow<Scan?>(null)
    val scan: StateFlow<Scan?> = _scan

    /** Delays from the last comparison; stays after it, so the server list can take them over. */
    private val _scanPings = MutableStateFlow<Map<String, Int>>(emptyMap())
    val scanPings: StateFlow<Map<String, Int>> = _scanPings

    fun scanning(ids: Set<String>, pings: Map<String, Int>) { _scanPings.value = pings; _scan.value = Scan(ids, pings) }

    fun scanned() { _scan.value = null }

    /** Loopback SOCKS port of the running core (0 = not running). Used by the speed test to go through the VPN. */
    @Volatile
    var socksPort: Int = 0

    fun updateTraffic(rxBytes: Long, txBytes: Long, rxSpeed: Long = 0L, txSpeed: Long = 0L) {
        _sessionRxBytes.value = rxBytes
        _sessionTxBytes.value = txBytes
        _rxSpeedBps.value = rxSpeed
        _txSpeedBps.value = txSpeed
    }

    fun connecting(serverId: String, isAuto: Boolean = false, serverName: String? = null) {
        _scan.value = null
        _serverId.value = serverId
        _isAutoSelected.value = isAuto
        _serverName.value = serverName
        _error.value = null
        _status.value = VpnStatus.CONNECTING
        net.nexus.app.diag.Diag.event("VPN", "connecting ${serverName ?: serverId}${if (isAuto) " (auto)" else ""}")
    }

    fun connected(serverId: String? = null, isAuto: Boolean = false, serverName: String? = null) {
        _scan.value = null
        _connectedAt.value = System.currentTimeMillis()
        _sessionRxBytes.value = 0L
        _sessionTxBytes.value = 0L
        _rxSpeedBps.value = 0L
        _txSpeedBps.value = 0L
        if (serverId != null) _serverId.value = serverId
        if (serverName != null) _serverName.value = serverName
        _isAutoSelected.value = isAuto
        _status.value = VpnStatus.CONNECTED
        net.nexus.app.diag.Diag.event("VPN", "connected ${_serverName.value ?: ""}")
    }

    fun disconnected() {
        _scan.value = null
        socksPort = 0
        _connectedAt.value = 0
        _sessionRxBytes.value = 0L
        _sessionTxBytes.value = 0L
        _rxSpeedBps.value = 0L
        _txSpeedBps.value = 0L
        _serverId.value = null
        _serverName.value = null
        _isAutoSelected.value = false
        if (_status.value != VpnStatus.DISCONNECTED) net.nexus.app.diag.Diag.event("VPN", "disconnected")
        _status.value = VpnStatus.DISCONNECTED
    }

    fun failed(message: String) {
        _scan.value = null
        socksPort = 0
        _connectedAt.value = 0
        _sessionRxBytes.value = 0L
        _sessionTxBytes.value = 0L
        _rxSpeedBps.value = 0L
        _txSpeedBps.value = 0L
        _serverId.value = null
        _serverName.value = null
        _isAutoSelected.value = false
        _error.value = message
        _status.value = VpnStatus.ERROR
        net.nexus.app.diag.Diag.event("VPN", "failed: $message")
    }
}
