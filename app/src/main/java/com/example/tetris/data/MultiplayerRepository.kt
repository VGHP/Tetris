package com.example.tetris.data

import com.example.tetris.domain.TetrisEngine
import com.example.tetris.model.BoardCell
import com.example.tetris.model.GameConfig
import com.example.tetris.model.GameState
import com.example.tetris.model.LobbyMember
import com.example.tetris.model.PowerUpType
import com.example.tetris.model.RoomChatMessage
import com.example.tetris.model.VisualEventKind
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.MutableData
import com.google.firebase.database.Query
import com.google.firebase.database.ServerValue
import com.google.firebase.database.Transaction
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database
import java.security.SecureRandom

data class LobbyUpdate(
    val roomCode: String,
    val playerCount: Int,
    val maxPlayers: Int,
    val powerUpsEnabled: Boolean,
    val isHost: Boolean,
    val members: List<LobbyMember> = emptyList()
)

data class MatchSession(
    val roomCode: String,
    val seed: Long,
    val round: Int,
    val isHost: Boolean,
    val myUid: String,
    val mySlot: Int,
    val myNickname: String,
    val maxPlayers: Int,
    val powerUpsEnabled: Boolean
)

data class OpponentSnapshot(
    val uid: String,
    val slot: Int,
    val nickname: String,
    val score: Int,
    val linesCleared: Int,
    val level: Int,
    val alive: Boolean,
    val connected: Boolean,
    val shields: Int,
    val garbageSent: Int,
    val attackSeq: Int,
    val lastAttackType: PowerUpType?,
    val attackTargetUid: String,
    val visualEventSeq: Int,
    val lastVisualEvent: VisualEventKind,
    val grid: List<List<BoardCell?>>
)

data class LocalPlayerSyncPayload(
    val slot: Int,
    val nickname: String,
    val score: Int,
    val linesCleared: Int,
    val level: Int,
    val alive: Boolean,
    val shields: Int,
    val garbageSent: Int,
    val attackSeq: Int,
    val lastAttackType: PowerUpType?,
    val attackTargetUid: String,
    val visualEventSeq: Int,
    val lastVisualEvent: VisualEventKind,
    val grid: List<List<BoardCell?>>
)

class MultiplayerRepository {
    private val auth: FirebaseAuth by lazy { Firebase.auth }
    private val roomsRef: DatabaseReference by lazy { Firebase.database.reference.child(ROOMS_NODE) }
    private val secureRandom = SecureRandom()

    private var activeRoomRef: DatabaseReference? = null
    private var activeRoomCode: String = ""
    private var activeMyUid: String = ""
    private var activeMySlot: Int = 1
    private var activeMyNickname: String = ""
    private var activeIsHost: Boolean = false
    private var activeMaxPlayers: Int = 2
    private var activePowerUpsEnabled: Boolean = true
    private var currentSyncedRound: Int = 0
    private var inWaitingLobby: Boolean = false

    private var roomMetaListener: ValueEventListener? = null
    private var activeMyPlayerRef: DatabaseReference? = null
    private var activePlayersRef: DatabaseReference? = null
    private var activePlayersListener: ValueEventListener? = null
    private var activeChatQuery: Query? = null
    private var activeChatListener: ValueEventListener? = null

    private val lastValidGrids = mutableMapOf<String, List<List<BoardCell?>>>()

    fun createRoom(
        maxPlayers: Int,
        powerUpsEnabled: Boolean,
        rawNickname: String,
        onLobbyUpdate: (LobbyUpdate) -> Unit,
        onLobbyClosed: () -> Unit,
        onMatchStarted: (MatchSession) -> Unit,
        onRoomPauseChanged: (paused: Boolean, pausedBySlot: Int, pausedByName: String) -> Unit,
        onOpponentsUpdate: (List<OpponentSnapshot>) -> Unit,
        onChatUpdate: (List<RoomChatMessage>) -> Unit,
        onRoomDeleted: () -> Unit,
        onError: (errorKey: String) -> Unit
    ) {
        val safeMaxPlayers = if (maxPlayers == GameConfig.MAX_PVP_PLAYERS) GameConfig.MAX_PVP_PLAYERS else GameConfig.MIN_PVP_PLAYERS
        val nickname = sanitizeNicknameOrNull(rawNickname)
        if (nickname == null) {
            onError(ERROR_NICKNAME_REQUIRED)
            return
        }
        leaveActiveRoom()
        authenticate(onError) { uid ->
            attemptCreateRoom(
                uid = uid,
                maxPlayers = safeMaxPlayers,
                powerUpsEnabled = powerUpsEnabled,
                nickname = nickname,
                attemptsLeft = MAX_CREATE_ATTEMPTS,
                onLobbyUpdate = onLobbyUpdate,
                onLobbyClosed = onLobbyClosed,
                onMatchStarted = onMatchStarted,
                onRoomPauseChanged = onRoomPauseChanged,
                onOpponentsUpdate = onOpponentsUpdate,
                onChatUpdate = onChatUpdate,
                onRoomDeleted = onRoomDeleted,
                onError = onError
            )
        }
    }

    fun joinRoom(
        rawCode: String,
        rawNickname: String,
        onLobbyUpdate: (LobbyUpdate) -> Unit,
        onLobbyClosed: () -> Unit,
        onMatchStarted: (MatchSession) -> Unit,
        onRoomPauseChanged: (paused: Boolean, pausedBySlot: Int, pausedByName: String) -> Unit,
        onOpponentsUpdate: (List<OpponentSnapshot>) -> Unit,
        onChatUpdate: (List<RoomChatMessage>) -> Unit,
        onRoomDeleted: () -> Unit,
        onError: (errorKey: String) -> Unit
    ) {
        val cleanNickname = sanitizeNicknameOrNull(rawNickname)
        if (cleanNickname == null) {
            onError(ERROR_NICKNAME_REQUIRED)
            return
        }
        val normalizedCode = normalizeRoomCode(rawCode)
        if (!isValidRoomCode(normalizedCode)) {
            onError(ERROR_INVALID_CODE)
            return
        }

        leaveActiveRoom()
        authenticate(onError) { uid ->
            val roomRef = roomsRef.child(normalizedCode)
            roomRef.get()
                .addOnSuccessListener { snapshot ->
                    if (!snapshot.exists()) {
                        onError(ERROR_ROOM_NOT_FOUND)
                        return@addOnSuccessListener
                    }

                    val status = snapshot.child(FIELD_STATUS).getValue(String::class.java)
                    val maxPlayers = (snapshot.child(FIELD_MAX_PLAYERS).getValue(Long::class.java) ?: 2L).toInt()
                    val membersSnapshot = snapshot.child(FIELD_MEMBERS)
                    val alreadyMember = membersSnapshot.hasChild(uid)
                    val currentCount = membersSnapshot.childrenCount.toInt()

                    when {
                        alreadyMember -> onError(ERROR_SELF_JOIN)
                        status != STATUS_WAITING || currentCount >= maxPlayers -> onError(ERROR_ROOM_FULL)
                        else -> claimMemberSlot(
                            roomRef = roomRef,
                            roomCode = normalizedCode,
                            uid = uid,
                            rawNickname = rawNickname,
                            onLobbyUpdate = onLobbyUpdate,
                            onLobbyClosed = onLobbyClosed,
                            onMatchStarted = onMatchStarted,
                            onRoomPauseChanged = onRoomPauseChanged,
                            onOpponentsUpdate = onOpponentsUpdate,
                            onChatUpdate = onChatUpdate,
                            onRoomDeleted = onRoomDeleted,
                            onError = onError
                        )
                    }
                }
                .addOnFailureListener {
                    onError(ERROR_NETWORK)
                }
        }
    }

    fun startWaitingMatchNow() {
        val roomRef = activeRoomRef ?: return
        if (!activeIsHost || !inWaitingLobby) return
        roomRef.child(FIELD_STATUS).setValue(STATUS_PLAYING)
    }

    fun setRoomPaused(paused: Boolean, slot: Int) {
        val roomRef = activeRoomRef ?: return
        val updates = mapOf(
            FIELD_PAUSED to paused,
            FIELD_PAUSED_BY to if (paused) slot.coerceIn(1, GameConfig.MAX_PVP_PLAYERS) else 0
        )
        roomRef.updateChildren(updates)
    }

    fun requestNewRound(onError: (String) -> Unit = {}) {
        val roomRef = activeRoomRef ?: return
        val newSeed = generateMatchSeed()
        roomRef.runTransaction(object : Transaction.Handler {
            override fun doTransaction(currentData: MutableData): Transaction.Result {
                val roomMap = currentData.value as? Map<*, *> ?: return Transaction.success(currentData)
                val currentRound = (roomMap[FIELD_ROUND] as? Number)?.toInt() ?: 1
                if (currentRound >= MAX_ROUNDS) return Transaction.abort()

                currentData.child(FIELD_ROUND).value = currentRound + 1
                currentData.child(FIELD_SEED).value = newSeed
                currentData.child(FIELD_STATUS).value = STATUS_PLAYING
                currentData.child(FIELD_PAUSED).value = false
                currentData.child(FIELD_PAUSED_BY).value = 0
                return Transaction.success(currentData)
            }

            override fun onComplete(error: DatabaseError?, committed: Boolean, currentData: DataSnapshot?) {
                if (error != null) {
                    onError(ERROR_NETWORK)
                }
            }
        })
    }

    fun reopenRoomForInvite(onError: (String) -> Unit = {}) {
        val roomRef = activeRoomRef ?: return
        val uid = activeMyUid
        if (uid.isBlank()) return
        val nickname = sanitizeNickname(activeMyNickname, fallbackSlot = 1)
        val newSeed = generateMatchSeed()

        roomRef.runTransaction(object : Transaction.Handler {
            override fun doTransaction(currentData: MutableData): Transaction.Result {
                val roomMap = currentData.value as? Map<*, *> ?: return Transaction.success(currentData)
                val currentRound = (roomMap[FIELD_ROUND] as? Number)?.toInt() ?: 1
                if (currentRound >= MAX_ROUNDS) return Transaction.abort()

                currentData.child(FIELD_HOST).value = uid
                currentData.child(FIELD_STATUS).value = STATUS_WAITING
                currentData.child(FIELD_ROUND).value = currentRound + 1
                currentData.child(FIELD_SEED).value = newSeed
                currentData.child(FIELD_PAUSED).value = false
                currentData.child(FIELD_PAUSED_BY).value = 0
                currentData.child(FIELD_MEMBERS).value = mapOf(uid to 1)
                currentData.child(FIELD_NICKNAMES).value = mapOf(uid to nickname)
                return Transaction.success(currentData)
            }

            override fun onComplete(error: DatabaseError?, committed: Boolean, currentData: DataSnapshot?) {
                if (error != null || !committed) {
                    onError(ERROR_NETWORK)
                    return
                }
                activeIsHost = true
                activeMySlot = 1
                inWaitingLobby = true
                removePlayersListener()
                activeMyPlayerRef = null
                lastValidGrids.clear()
            }
        })
    }

    fun sendChatMessage(rawText: String, senderSlot: Int, senderName: String, senderAlive: Boolean): Boolean {
        val roomRef = activeRoomRef ?: return false
        val uid = activeMyUid
        if (uid.isBlank()) return false
        val cleanText = sanitizeChatMessage(rawText) ?: return false
        val cleanName = sanitizeNickname(senderName, senderSlot)

        val payload = mapOf(
            FIELD_SENDER_UID to uid,
            FIELD_SENDER_SLOT to senderSlot.coerceIn(1, GameConfig.MAX_PVP_PLAYERS),
            FIELD_SENDER_NAME to cleanName,
            FIELD_SENDER_ALIVE to senderAlive,
            FIELD_CHAT_TEXT to cleanText,
            FIELD_CREATED_AT to ServerValue.TIMESTAMP
        )
        roomRef.child(CHAT_NODE).push().setValue(payload)
        return true
    }

    fun publishPlayerState(payload: LocalPlayerSyncPayload) {
        val playerRef = activeMyPlayerRef ?: return
        val map = mapOf(
            FIELD_SLOT to payload.slot.coerceIn(1, GameConfig.MAX_PVP_PLAYERS),
            FIELD_NICKNAME to sanitizeNickname(payload.nickname, payload.slot),
            FIELD_SCORE to payload.score.coerceIn(0, MAX_SYNC_SCORE),
            FIELD_LINES to payload.linesCleared.coerceIn(0, MAX_SYNC_LINES),
            FIELD_LEVEL to payload.level.coerceIn(1, MAX_SYNC_LEVEL),
            FIELD_ALIVE to payload.alive,
            FIELD_CONNECTED to true,
            FIELD_SHIELDS to payload.shields.coerceIn(0, GameConfig.MAX_SHIELDS),
            FIELD_GARBAGE_SENT to payload.garbageSent.coerceIn(0, MAX_SYNC_GARBAGE),
            FIELD_ATTACK_SEQ to payload.attackSeq.coerceIn(0, MAX_SYNC_SEQ),
            FIELD_LAST_ATTACK to (payload.lastAttackType?.name.orEmpty()),
            FIELD_ATTACK_TARGET to payload.attackTargetUid.take(128),
            FIELD_VISUAL_SEQ to payload.visualEventSeq.coerceIn(0, MAX_SYNC_VISUAL_SEQ),
            FIELD_LAST_VISUAL to (if (payload.lastVisualEvent == VisualEventKind.NONE) "" else payload.lastVisualEvent.name),
            FIELD_BOARD to TetrisEngine.encodeCompactBoard(payload.grid)
        )
        playerRef.updateChildren(map)
    }

    fun markMatchFinished() {
        val roomRef = activeRoomRef ?: return
        roomRef.child(FIELD_STATUS).setValue(STATUS_FINISHED)
    }

    fun leaveActiveRoom() {
        removeRoomMetaListener()
        removePlayersListener()
        removeChatListener()

        val roomRef = activeRoomRef
        val myUid = activeMyUid
        val wasHost = activeIsHost
        val wasWaiting = inWaitingLobby
        val myPlayerRef = activeMyPlayerRef

        activeRoomRef = null
        activeRoomCode = ""
        activeMyUid = ""
        activeMySlot = 1
        activeMyNickname = ""
        activeIsHost = false
        currentSyncedRound = 0
        inWaitingLobby = false
        activeMyPlayerRef = null
        lastValidGrids.clear()

        if (wasWaiting && roomRef != null) {
            if (wasHost) {
                roomRef.removeValue()
            } else if (myUid.isNotBlank()) {
                roomRef.child(FIELD_MEMBERS).child(myUid).removeValue()
                roomRef.child(FIELD_NICKNAMES).child(myUid).removeValue()
            }
        } else if (myPlayerRef != null) {
            myPlayerRef.updateChildren(
                mapOf(
                    FIELD_CONNECTED to false,
                    FIELD_ALIVE to false
                )
            )
        }
    }

    fun release() {
        removeRoomMetaListener()
        removePlayersListener()
        removeChatListener()
        activeRoomRef = null
        activeMyPlayerRef = null
        lastValidGrids.clear()
    }

    private fun authenticate(
        onError: (String) -> Unit,
        onAuthenticated: (uid: String) -> Unit
    ) {
        val existingUser = runCatching { auth.currentUser }.getOrNull()
        if (existingUser != null) {
            onAuthenticated(existingUser.uid)
            return
        }

        runCatching {
            auth.signInAnonymously()
                .addOnSuccessListener { result ->
                    val uid = result.user?.uid
                    if (uid != null) {
                        onAuthenticated(uid)
                    } else {
                        onError(ERROR_AUTH)
                    }
                }
                .addOnFailureListener {
                    onError(ERROR_AUTH)
                }
        }.onFailure {
            onError(ERROR_AUTH)
        }
    }

    private fun attemptCreateRoom(
        uid: String,
        maxPlayers: Int,
        powerUpsEnabled: Boolean,
        nickname: String,
        attemptsLeft: Int,
        onLobbyUpdate: (LobbyUpdate) -> Unit,
        onLobbyClosed: () -> Unit,
        onMatchStarted: (MatchSession) -> Unit,
        onRoomPauseChanged: (paused: Boolean, pausedBySlot: Int, pausedByName: String) -> Unit,
        onOpponentsUpdate: (List<OpponentSnapshot>) -> Unit,
        onChatUpdate: (List<RoomChatMessage>) -> Unit,
        onRoomDeleted: () -> Unit,
        onError: (errorKey: String) -> Unit
    ) {
        if (attemptsLeft <= 0) {
            onError(ERROR_ROOM_CREATE)
            return
        }

        val code = generateRoomCode()
        val seed = generateMatchSeed()
        val roomRef = roomsRef.child(code)

        roomRef.runTransaction(object : Transaction.Handler {
            override fun doTransaction(currentData: MutableData): Transaction.Result {
                if (currentData.value != null) {
                    return Transaction.abort()
                }
                currentData.value = mapOf(
                    FIELD_HOST to uid,
                    FIELD_STATUS to STATUS_WAITING,
                    FIELD_MAX_PLAYERS to maxPlayers,
                    FIELD_POWERUPS to powerUpsEnabled,
                    FIELD_SEED to seed,
                    FIELD_ROUND to 1,
                    FIELD_PAUSED to false,
                    FIELD_PAUSED_BY to 0,
                    FIELD_CREATED_AT to ServerValue.TIMESTAMP,
                    FIELD_MEMBERS to mapOf(uid to 1),
                    FIELD_NICKNAMES to mapOf(uid to nickname)
                )
                return Transaction.success(currentData)
            }

            override fun onComplete(
                error: DatabaseError?,
                committed: Boolean,
                currentData: DataSnapshot?
            ) {
                if (error != null) {
                    onError(ERROR_NETWORK)
                    return
                }
                if (!committed) {
                    attemptCreateRoom(
                        uid = uid,
                        maxPlayers = maxPlayers,
                        powerUpsEnabled = powerUpsEnabled,
                        nickname = nickname,
                        attemptsLeft = attemptsLeft - 1,
                        onLobbyUpdate = onLobbyUpdate,
                        onLobbyClosed = onLobbyClosed,
                        onMatchStarted = onMatchStarted,
                        onRoomPauseChanged = onRoomPauseChanged,
                        onOpponentsUpdate = onOpponentsUpdate,
                        onChatUpdate = onChatUpdate,
                        onRoomDeleted = onRoomDeleted,
                        onError = onError
                    )
                    return
                }

                bindRoomContext(
                    roomRef = roomRef,
                    roomCode = code,
                    uid = uid,
                    slot = 1,
                    nickname = nickname,
                    isHost = true,
                    maxPlayers = maxPlayers,
                    powerUpsEnabled = powerUpsEnabled,
                    waiting = true
                )
                onLobbyUpdate(
                    LobbyUpdate(
                        roomCode = code,
                        playerCount = 1,
                        maxPlayers = maxPlayers,
                        powerUpsEnabled = powerUpsEnabled,
                        isHost = true,
                        members = listOf(LobbyMember(slot = 1, nickname = nickname, isHost = true, isMe = true))
                    )
                )
                attachRoomMetaListener(
                    roomRef = roomRef,
                    onLobbyUpdate = onLobbyUpdate,
                    onLobbyClosed = onLobbyClosed,
                    onMatchStarted = onMatchStarted,
                    onRoomPauseChanged = onRoomPauseChanged,
                    onOpponentsUpdate = onOpponentsUpdate,
                    onChatUpdate = onChatUpdate,
                    onRoomDeleted = onRoomDeleted
                )
            }
        })
    }

    private fun claimMemberSlot(
        roomRef: DatabaseReference,
        roomCode: String,
        uid: String,
        rawNickname: String,
        onLobbyUpdate: (LobbyUpdate) -> Unit,
        onLobbyClosed: () -> Unit,
        onMatchStarted: (MatchSession) -> Unit,
        onRoomPauseChanged: (paused: Boolean, pausedBySlot: Int, pausedByName: String) -> Unit,
        onOpponentsUpdate: (List<OpponentSnapshot>) -> Unit,
        onChatUpdate: (List<RoomChatMessage>) -> Unit,
        onRoomDeleted: () -> Unit,
        onError: (errorKey: String) -> Unit
    ) {
        roomRef.runTransaction(object : Transaction.Handler {
            override fun doTransaction(currentData: MutableData): Transaction.Result {
                val roomMap = currentData.value as? Map<*, *> ?: return Transaction.success(currentData)
                val status = roomMap[FIELD_STATUS] as? String
                val maxPlayers = (roomMap[FIELD_MAX_PLAYERS] as? Number)?.toInt() ?: 2
                val membersMap = (roomMap[FIELD_MEMBERS] as? Map<*, *>).orEmpty()

                if (status != STATUS_WAITING || membersMap.containsKey(uid) || membersMap.size >= maxPlayers) {
                    return Transaction.abort()
                }

                val usedSlots = membersMap.values.mapNotNull { (it as? Number)?.toInt() }.toSet()
                val assignedSlot = (1..maxPlayers).firstOrNull { it !in usedSlots } ?: return Transaction.abort()
                val cleanName = sanitizeNickname(rawNickname, assignedSlot)

                currentData.child(FIELD_MEMBERS).child(uid).value = assignedSlot
                currentData.child(FIELD_NICKNAMES).child(uid).value = cleanName
                if (membersMap.size + 1 >= maxPlayers) {
                    currentData.child(FIELD_STATUS).value = STATUS_PLAYING
                }
                return Transaction.success(currentData)
            }

            override fun onComplete(
                error: DatabaseError?,
                committed: Boolean,
                currentData: DataSnapshot?
            ) {
                if (error != null) {
                    onError(ERROR_NETWORK)
                    return
                }
                if (currentData == null || !currentData.exists()) {
                    onError(ERROR_ROOM_NOT_FOUND)
                    return
                }

                val assignedSlot = currentData.child(FIELD_MEMBERS).child(uid).getValue(Long::class.java)?.toInt()
                if (!committed || assignedSlot == null) {
                    val alreadyMember = currentData.child(FIELD_MEMBERS).hasChild(uid)
                    onError(if (alreadyMember) ERROR_SELF_JOIN else ERROR_ROOM_FULL)
                    return
                }

                val status = currentData.child(FIELD_STATUS).getValue(String::class.java) ?: STATUS_WAITING
                val maxPlayers = (currentData.child(FIELD_MAX_PLAYERS).getValue(Long::class.java) ?: 2L).toInt()
                val powerUps = currentData.child(FIELD_POWERUPS).getValue(Boolean::class.java) ?: true
                val count = currentData.child(FIELD_MEMBERS).childrenCount.toInt()
                val cleanName = sanitizeNickname(rawNickname, assignedSlot)
                val members = extractLobbyMembers(currentData, uid)

                bindRoomContext(
                    roomRef = roomRef,
                    roomCode = roomCode,
                    uid = uid,
                    slot = assignedSlot,
                    nickname = cleanName,
                    isHost = false,
                    maxPlayers = maxPlayers,
                    powerUpsEnabled = powerUps,
                    waiting = status == STATUS_WAITING
                )

                if (status == STATUS_WAITING) {
                    onLobbyUpdate(
                        LobbyUpdate(
                            roomCode = roomCode,
                            playerCount = count,
                            maxPlayers = maxPlayers,
                            powerUpsEnabled = powerUps,
                            isHost = false,
                            members = members
                        )
                    )
                }

                attachRoomMetaListener(
                    roomRef = roomRef,
                    onLobbyUpdate = onLobbyUpdate,
                    onLobbyClosed = onLobbyClosed,
                    onMatchStarted = onMatchStarted,
                    onRoomPauseChanged = onRoomPauseChanged,
                    onOpponentsUpdate = onOpponentsUpdate,
                    onChatUpdate = onChatUpdate,
                    onRoomDeleted = onRoomDeleted
                )
            }
        })
    }

    private fun extractLobbyMembers(roomSnapshot: DataSnapshot, myUid: String): List<LobbyMember> {
        val hostUid = roomSnapshot.child(FIELD_HOST).getValue(String::class.java).orEmpty()
        val members = roomSnapshot.child(FIELD_MEMBERS)
        val nicknames = roomSnapshot.child(FIELD_NICKNAMES)
        val entries = mutableListOf<LobbyMember>()
        for (member in members.children) {
            val uid = member.key ?: continue
            val slot = (member.getValue(Long::class.java) ?: 1L).toInt()
            val nick = nicknames.child(uid).getValue(String::class.java)
            entries.add(
                LobbyMember(
                    slot = slot,
                    nickname = sanitizeNickname(nick.orEmpty(), slot),
                    isHost = uid == hostUid,
                    isMe = uid == myUid
                )
            )
        }
        return entries.sortedBy { it.slot }
    }

    private fun findNameForSlot(roomSnapshot: DataSnapshot, targetSlot: Int): String {
        if (targetSlot <= 0) return ""
        val members = roomSnapshot.child(FIELD_MEMBERS)
        val nicknames = roomSnapshot.child(FIELD_NICKNAMES)
        for (member in members.children) {
            val uid = member.key ?: continue
            val slot = (member.getValue(Long::class.java) ?: 0L).toInt()
            if (slot == targetSlot) {
                val nick = nicknames.child(uid).getValue(String::class.java)
                return sanitizeNickname(nick.orEmpty(), slot)
            }
        }
        return ""
    }

    private fun bindRoomContext(
        roomRef: DatabaseReference,
        roomCode: String,
        uid: String,
        slot: Int,
        nickname: String,
        isHost: Boolean,
        maxPlayers: Int,
        powerUpsEnabled: Boolean,
        waiting: Boolean
    ) {
        activeRoomRef = roomRef
        activeRoomCode = roomCode
        activeMyUid = uid
        activeMySlot = slot
        activeMyNickname = nickname
        activeIsHost = isHost
        activeMaxPlayers = maxPlayers
        activePowerUpsEnabled = powerUpsEnabled
        currentSyncedRound = 0
        inWaitingLobby = waiting
    }

    private fun attachRoomMetaListener(
        roomRef: DatabaseReference,
        onLobbyUpdate: (LobbyUpdate) -> Unit,
        onLobbyClosed: () -> Unit,
        onMatchStarted: (MatchSession) -> Unit,
        onRoomPauseChanged: (paused: Boolean, pausedBySlot: Int, pausedByName: String) -> Unit,
        onOpponentsUpdate: (List<OpponentSnapshot>) -> Unit,
        onChatUpdate: (List<RoomChatMessage>) -> Unit,
        onRoomDeleted: () -> Unit
    ) {
        removeRoomMetaListener()
        var lastPaused: Boolean? = null
        var lastPausedBy = 0

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) {
                    val wasWaiting = inWaitingLobby
                    removeRoomMetaListener()
                    removePlayersListener()
                    removeChatListener()
                    activeRoomRef = null
                    activeMyPlayerRef = null
                    inWaitingLobby = false
                    if (wasWaiting) onLobbyClosed() else onRoomDeleted()
                    return
                }

                val status = snapshot.child(FIELD_STATUS).getValue(String::class.java) ?: STATUS_WAITING
                val maxPlayers = (snapshot.child(FIELD_MAX_PLAYERS).getValue(Long::class.java) ?: activeMaxPlayers.toLong()).toInt()
                val powerUps = snapshot.child(FIELD_POWERUPS).getValue(Boolean::class.java) ?: activePowerUpsEnabled
                val seed = snapshot.child(FIELD_SEED).getValue(Long::class.java) ?: 0L
                val round = (snapshot.child(FIELD_ROUND).getValue(Long::class.java) ?: 1L).toInt().coerceAtLeast(1)
                val paused = snapshot.child(FIELD_PAUSED).getValue(Boolean::class.java) ?: false
                val pausedBy = (snapshot.child(FIELD_PAUSED_BY).getValue(Long::class.java) ?: 0L).toInt()
                val playerCount = snapshot.child(FIELD_MEMBERS).childrenCount.toInt()

                if (status == STATUS_WAITING) {
                    inWaitingLobby = true
                    val hostUid = snapshot.child(FIELD_HOST).getValue(String::class.java)
                    activeIsHost = hostUid == activeMyUid
                    val myMemberSlot = snapshot.child(FIELD_MEMBERS).child(activeMyUid).getValue(Long::class.java)?.toInt()
                    if (myMemberSlot != null) {
                        activeMySlot = myMemberSlot
                    }
                    onLobbyUpdate(
                        LobbyUpdate(
                            roomCode = activeRoomCode,
                            playerCount = playerCount,
                            maxPlayers = maxPlayers,
                            powerUpsEnabled = powerUps,
                            isHost = activeIsHost,
                            members = extractLobbyMembers(snapshot, activeMyUid)
                        )
                    )
                    return
                }

                if (status == STATUS_PLAYING && round > currentSyncedRound) {
                    inWaitingLobby = false
                    currentSyncedRound = round
                    lastPaused = false
                    lastPausedBy = 0

                    val session = MatchSession(
                        roomCode = activeRoomCode,
                        seed = seed,
                        round = round,
                        isHost = activeIsHost,
                        myUid = activeMyUid,
                        mySlot = activeMySlot,
                        myNickname = activeMyNickname,
                        maxPlayers = maxPlayers,
                        powerUpsEnabled = powerUps
                    )
                    startRoundSync(
                        roomRef = roomRef,
                        session = session,
                        onOpponentsUpdate = onOpponentsUpdate,
                        onChatUpdate = onChatUpdate
                    )
                    onMatchStarted(session)
                    return
                }

                if (status == STATUS_PLAYING && round == currentSyncedRound) {
                    if (lastPaused != paused || lastPausedBy != pausedBy) {
                        lastPaused = paused
                        lastPausedBy = pausedBy
                        val pausedName = findNameForSlot(snapshot, pausedBy)
                        onRoomPauseChanged(paused, pausedBy, pausedName)
                    }
                }
            }

            override fun onCancelled(error: DatabaseError) {
                removeRoomMetaListener()
            }
        }
        roomMetaListener = listener
        roomRef.addValueEventListener(listener)
    }

    private fun startRoundSync(
        roomRef: DatabaseReference,
        session: MatchSession,
        onOpponentsUpdate: (List<OpponentSnapshot>) -> Unit,
        onChatUpdate: (List<RoomChatMessage>) -> Unit
    ) {
        removePlayersListener()
        lastValidGrids.clear()

        val playersRef = roomRef.child(ROUNDS_NODE).child(session.round.toString()).child(PLAYERS_NODE)
        val myPlayerRef = playersRef.child(session.myUid)
        activeMyPlayerRef = myPlayerRef

        val initialPayload = mapOf(
            FIELD_SLOT to session.mySlot,
            FIELD_NICKNAME to session.myNickname,
            FIELD_SCORE to 0,
            FIELD_LINES to 0,
            FIELD_LEVEL to 1,
            FIELD_ALIVE to true,
            FIELD_CONNECTED to true,
            FIELD_SHIELDS to 0,
            FIELD_GARBAGE_SENT to 0,
            FIELD_ATTACK_SEQ to 0,
            FIELD_LAST_ATTACK to "",
            FIELD_ATTACK_TARGET to "",
            FIELD_VISUAL_SEQ to 0,
            FIELD_LAST_VISUAL to "",
            FIELD_BOARD to TetrisEngine.encodeCompactBoard(GameState.emptyGrid())
        )
        myPlayerRef.setValue(initialPayload)

        val playersListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) return

                val opponents = mutableListOf<OpponentSnapshot>()
                for (child in snapshot.children) {
                    val uid = child.key ?: continue
                    if (uid == session.myUid) continue

                    val slot = (child.child(FIELD_SLOT).getValue(Long::class.java) ?: 2L)
                        .coerceIn(1L, GameConfig.MAX_PVP_PLAYERS.toLong()).toInt()
                    val nickname = sanitizeNickname(
                        child.child(FIELD_NICKNAME).getValue(String::class.java).orEmpty(),
                        slot
                    )
                    val score = (child.child(FIELD_SCORE).getValue(Long::class.java) ?: 0L)
                        .coerceIn(0L, MAX_SYNC_SCORE.toLong()).toInt()
                    val lines = (child.child(FIELD_LINES).getValue(Long::class.java) ?: 0L)
                        .coerceIn(0L, MAX_SYNC_LINES.toLong()).toInt()
                    val level = (child.child(FIELD_LEVEL).getValue(Long::class.java) ?: 1L)
                        .coerceIn(1L, MAX_SYNC_LEVEL.toLong()).toInt()
                    val alive = child.child(FIELD_ALIVE).getValue(Boolean::class.java) ?: true
                    val connected = child.child(FIELD_CONNECTED).getValue(Boolean::class.java) ?: true
                    val shields = (child.child(FIELD_SHIELDS).getValue(Long::class.java) ?: 0L)
                        .coerceIn(0L, GameConfig.MAX_SHIELDS.toLong()).toInt()
                    val garbageSent = (child.child(FIELD_GARBAGE_SENT).getValue(Long::class.java) ?: 0L)
                        .coerceIn(0L, MAX_SYNC_GARBAGE.toLong()).toInt()
                    val attackSeq = (child.child(FIELD_ATTACK_SEQ).getValue(Long::class.java) ?: 0L)
                        .coerceIn(0L, MAX_SYNC_SEQ.toLong()).toInt()
                    val lastAttackRaw = child.child(FIELD_LAST_ATTACK).getValue(String::class.java).orEmpty()
                    val attackTarget = child.child(FIELD_ATTACK_TARGET).getValue(String::class.java).orEmpty()
                    val visualSeq = (child.child(FIELD_VISUAL_SEQ).getValue(Long::class.java) ?: 0L)
                        .coerceIn(0L, MAX_SYNC_VISUAL_SEQ.toLong()).toInt()
                    val lastVisualRaw = child.child(FIELD_LAST_VISUAL).getValue(String::class.java).orEmpty()
                    val boardRaw = child.child(FIELD_BOARD).getValue(String::class.java)
                    val decodedGrid = boardRaw?.let { TetrisEngine.decodeCompactBoard(it) }
                    if (decodedGrid != null) {
                        lastValidGrids[uid] = decodedGrid
                    }
                    val grid = lastValidGrids[uid] ?: GameState.emptyGrid()

                    opponents.add(
                        OpponentSnapshot(
                            uid = uid,
                            slot = slot,
                            nickname = nickname,
                            score = score,
                            linesCleared = lines,
                            level = level,
                            alive = alive,
                            connected = connected,
                            shields = shields,
                            garbageSent = garbageSent,
                            attackSeq = attackSeq,
                            lastAttackType = PowerUpType.fromAttackNameOrNull(lastAttackRaw),
                            attackTargetUid = attackTarget,
                            visualEventSeq = visualSeq,
                            lastVisualEvent = VisualEventKind.fromNameOrNone(lastVisualRaw),
                            grid = grid
                        )
                    )
                }

                if (opponents.isNotEmpty()) {
                    onOpponentsUpdate(opponents.sortedBy { it.slot })
                }
            }

            override fun onCancelled(error: DatabaseError) {
                removePlayersListener()
            }
        }
        activePlayersRef = playersRef
        activePlayersListener = playersListener
        playersRef.addValueEventListener(playersListener)

        if (activeChatListener == null) {
            val chatQuery = roomRef.child(CHAT_NODE).limitToLast(MAX_CHAT_HISTORY)
            val chatListener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val messages = mutableListOf<RoomChatMessage>()
                    for (child in snapshot.children) {
                        val id = child.key ?: continue
                        val senderUid = child.child(FIELD_SENDER_UID).getValue(String::class.java).orEmpty()
                        val senderSlot = (child.child(FIELD_SENDER_SLOT).getValue(Long::class.java) ?: 1L)
                            .coerceIn(1L, GameConfig.MAX_PVP_PLAYERS.toLong()).toInt()
                        val senderName = sanitizeNickname(
                            child.child(FIELD_SENDER_NAME).getValue(String::class.java).orEmpty(),
                            senderSlot
                        )
                        val senderAlive = child.child(FIELD_SENDER_ALIVE).getValue(Boolean::class.java) ?: true
                        val text = child.child(FIELD_CHAT_TEXT).getValue(String::class.java)?.let(::sanitizeChatMessage) ?: continue
                        val createdAt = child.child(FIELD_CREATED_AT).getValue(Long::class.java) ?: 0L
                        messages.add(
                            RoomChatMessage(
                                id = id,
                                senderUid = senderUid,
                                senderSlot = senderSlot,
                                senderName = senderName,
                                senderAlive = senderAlive,
                                text = text,
                                createdAt = createdAt
                            )
                        )
                    }
                    onChatUpdate(messages)
                }

                override fun onCancelled(error: DatabaseError) {
                    removeChatListener()
                }
            }
            activeChatQuery = chatQuery
            activeChatListener = chatListener
            chatQuery.addValueEventListener(chatListener)
        }
    }

    private fun removeRoomMetaListener() {
        val ref = activeRoomRef
        val listener = roomMetaListener
        roomMetaListener = null
        if (ref != null && listener != null) {
            ref.removeEventListener(listener)
        }
    }

    private fun removePlayersListener() {
        val ref = activePlayersRef
        val listener = activePlayersListener
        activePlayersRef = null
        activePlayersListener = null
        if (ref != null && listener != null) {
            ref.removeEventListener(listener)
        }
    }

    private fun removeChatListener() {
        val query = activeChatQuery
        val listener = activeChatListener
        activeChatQuery = null
        activeChatListener = null
        if (query != null && listener != null) {
            query.removeEventListener(listener)
        }
    }

    private fun generateRoomCode(): String {
        val alphabet = GameConfig.ROOM_CODE_ALPHABET
        return buildString(GameConfig.ROOM_CODE_LENGTH) {
            repeat(GameConfig.ROOM_CODE_LENGTH) {
                append(alphabet[secureRandom.nextInt(alphabet.length)])
            }
        }
    }

    private fun generateMatchSeed(): Long {
        return secureRandom.nextInt(Int.MAX_VALUE).toLong()
    }

    companion object {
        private const val ROOMS_NODE = "rooms"
        private const val ROUNDS_NODE = "rounds"
        private const val PLAYERS_NODE = "players"
        private const val CHAT_NODE = "chat"

        private const val FIELD_HOST = "host"
        private const val FIELD_STATUS = "status"
        private const val FIELD_MAX_PLAYERS = "maxPlayers"
        private const val FIELD_POWERUPS = "powerUps"
        private const val FIELD_SEED = "seed"
        private const val FIELD_ROUND = "round"
        private const val FIELD_PAUSED = "paused"
        private const val FIELD_PAUSED_BY = "pausedBySlot"
        private const val FIELD_CREATED_AT = "createdAt"
        private const val FIELD_MEMBERS = "members"
        private const val FIELD_NICKNAMES = "nicknames"

        private const val FIELD_SENDER_UID = "senderUid"
        private const val FIELD_SENDER_SLOT = "senderSlot"
        private const val FIELD_SENDER_NAME = "senderName"
        private const val FIELD_SENDER_ALIVE = "senderAlive"
        private const val FIELD_CHAT_TEXT = "text"

        private const val FIELD_SLOT = "slot"
        private const val FIELD_NICKNAME = "nickname"
        private const val FIELD_SCORE = "score"
        private const val FIELD_LINES = "lines"
        private const val FIELD_LEVEL = "level"
        private const val FIELD_ALIVE = "alive"
        private const val FIELD_CONNECTED = "connected"
        private const val FIELD_SHIELDS = "shields"
        private const val FIELD_GARBAGE_SENT = "garbageSent"
        private const val FIELD_ATTACK_SEQ = "attackSeq"
        private const val FIELD_LAST_ATTACK = "lastAttackType"
        private const val FIELD_ATTACK_TARGET = "attackTarget"
        private const val FIELD_VISUAL_SEQ = "visualEventSeq"
        private const val FIELD_LAST_VISUAL = "lastVisualEvent"
        private const val FIELD_BOARD = "board"

        private const val STATUS_WAITING = "waiting"
        private const val STATUS_PLAYING = "playing"
        private const val STATUS_FINISHED = "finished"

        private const val MAX_CREATE_ATTEMPTS = 5
        private const val MAX_ROUNDS = 999
        private const val MAX_CHAT_HISTORY = 30
        const val MAX_CHAT_MESSAGE_LENGTH = 120
        const val MAX_NICKNAME_LENGTH = 16
        private const val MAX_SYNC_SCORE = 10_000_000
        private const val MAX_SYNC_LINES = 100_000
        private const val MAX_SYNC_LEVEL = 1_000
        private const val MAX_SYNC_GARBAGE = 10_000
        private const val MAX_SYNC_SEQ = 10_000
        private const val MAX_SYNC_VISUAL_SEQ = 100_000

        const val TARGET_ALL = "ALL"

        const val ERROR_AUTH = "error_auth"
        const val ERROR_NETWORK = "error_network"
        const val ERROR_ROOM_CREATE = "error_room_create"
        const val ERROR_ROOM_NOT_FOUND = "error_room_not_found"
        const val ERROR_ROOM_FULL = "error_room_full"
        const val ERROR_INVALID_CODE = "error_invalid_code"
        const val ERROR_SELF_JOIN = "error_self_join"
        const val ERROR_NICKNAME_REQUIRED = "error_nickname_required"

        fun normalizeRoomCode(raw: String): String = raw.trim().uppercase()

        fun isValidRoomCode(code: String): Boolean = GameConfig.ROOM_CODE_REGEX.matches(code)

        fun sanitizeChatMessage(raw: String): String? {
            val cleaned = raw
                .replace(Regex("[\\r\\n\\t]+"), " ")
                .replace(Regex("\\p{Cc}"), "")
                .trim()
                .take(MAX_CHAT_MESSAGE_LENGTH)
            return cleaned.takeIf { it.isNotEmpty() }
        }

        fun sanitizeNicknameOrNull(raw: String): String? {
            val cleaned = raw
                .replace(Regex("[\\r\\n\\t]+"), " ")
                .replace(Regex("\\p{Cc}"), "")
                .trim()
                .take(MAX_NICKNAME_LENGTH)
            return cleaned.takeIf { it.isNotEmpty() }
        }

        fun sanitizeNickname(raw: String, fallbackSlot: Int): String {
            return sanitizeNicknameOrNull(raw)
                ?: "P${fallbackSlot.coerceIn(1, GameConfig.MAX_PVP_PLAYERS)}"
        }
    }
}
