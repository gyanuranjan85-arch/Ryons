package com.example.game.network

/**
 * Future-ready multiplayer transport contract and state packets.
 * Single-player uses OfflineMultiplayerService; a real WebSocket/UDP/Firebase
 * backend can be swapped in here later without modifying the 3D engine.
 */
data class PlayerNetState(
    val playerId: String,
    val displayName: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
    val speed: Float,
    val outfitId: String,
    val inVehicle: Boolean = false,
    val vehicleModelId: String = "",
    val timestampMs: Long = 0L
)

data class RoomInfo(
    val roomId: String,
    val name: String,
    val playerCount: Int,
    val maxPlayers: Int,
    val region: String
)

enum class MultiplayerStatus {
    LOCKED,
    DISCONNECTED,
    CONNECTING,
    CONNECTED
}

interface MultiplayerService {
    val status: MultiplayerStatus
    fun connect(serverUrl: String, authToken: String, onResult: (Boolean, String) -> Unit)
    fun disconnect()
    fun sendLocalState(state: PlayerNetState)
    fun pollRemoteStates(): List<PlayerNetState>
    fun listRooms(): List<RoomInfo>
}

class OfflineMultiplayerService : MultiplayerService {
    override val status: MultiplayerStatus = MultiplayerStatus.LOCKED

    override fun connect(serverUrl: String, authToken: String, onResult: (Boolean, String) -> Unit) {
        onResult(false, "Multiplayer servers are coming in a future update.")
    }

    override fun disconnect() {}
    override fun sendLocalState(state: PlayerNetState) {}
    override fun pollRemoteStates(): List<PlayerNetState> = emptyList()
    override fun listRooms(): List<RoomInfo> = emptyList()
}
