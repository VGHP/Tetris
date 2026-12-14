package com.example.tetris.data

import com.example.tetris.domain.TetrisEngine
import com.example.tetris.model.BoardCell
import com.example.tetris.model.GameConfig
import com.example.tetris.model.GameState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.MutableData
import com.google.firebase.database.ServerValue
import com.google.firebase.database.Transaction
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database
import java.security.SecureRandom

data class MatchSession(
    val roomCode: String,
    val seed: Long,
    val isHost: Boolean
)

data class OpponentSnapshot(
    val score: Int,
    val linesCleared: Int,
    val level: Int,
    val alive: Boolean,
    val connected: Boolean,
    val garbageSent: Int,
    val grid: List<List<BoardCell?>>
)

class MultiplayerRepository {
    private val auth: FirebaseAuth by lazy { Firebase.auth }
    private val roomsRef: DatabaseReference by lazy { Firebase.database.reference.child(ROOMS_NODE) }
    private val secureRandom = SecureRandom()

    private var waitingRoomRef: DatabaseReference? = null
    private var activeGuestRef: DatabaseReference? = null
    private var activeGuestListener: ValueEventListener? = null

    private var activeMatchRoomRef: DatabaseReference? = null
    private var activeMyPlayerRef: DatabaseReference? = null
    private var activeOpponentRef: DatabaseReference? = null
    private var activeOpponentListener: ValueEventListener? = null
    private var activeIsHost: Boolean = false
    private var matchFinished: Boolean = false
    private var lastValidOpponentGrid: List<List<BoardCell?>> = GameState.emptyGrid()

    fun createRoom(
        onRoomCreated: (roomCode: String) -> Unit,
        onMatchStarted: (MatchSession) -> Unit,
        onOpponentUpdate: (OpponentSnapshot) -> Unit,
        onOpponentDisconnected: () -> Unit,
        onError: (errorKey: String) -> Unit
    ) {
        leaveActiveRoom()
        authenticate(onError) { uid ->
            attemptCreateRoom(
                uid = uid,
                attemptsLeft = MAX_CREATE_ATTEMPTS,
                onRoomCreated = onRoomCreated,
                onMatchStarted = onMatchStarted,
                onOpponentUpdate = onOpponentUpdate,
                onOpponentDisconnected = onOpponentDisconnected,
                onError = onError
            )
        }
    }

    fun joinRoom(
        rawCode: String,
        onMatchStarted: (MatchSession) -> Unit,
        onOpponentUpdate: (OpponentSnapshot) -> Unit,
        onOpponentDisconnected: () -> Unit,
        onError: (errorKey: String) -> Unit
    ) {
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

                    val host = snapshot.child(FIELD_HOST).getValue(String::class.java)
                    val status = snapshot.child(FIELD_STATUS).getValue(String::class.java)
                    val guest = snapshot.child(FIELD_GUEST).getValue(String::class.java)

                    when {
                        host == uid -> onError(ERROR_SELF_JOIN)
                        status != STATUS_WAITING || !guest.isNullOrBlank() -> onError(ERROR_ROOM_FULL)
                        else -> claimGuestSlot(
                            roomRef = roomRef,
                            roomCode = normalizedCode,
                            uid = uid,
                            onMatchStarted = onMatchStarted,
                            onOpponentUpdate = onOpponentUpdate,
                            onOpponentDisconnected = onOpponentDisconnected,
                            onError = onError
                        )
                    }
                }
                .addOnFailureListener {
                    onError(ERROR_NETWORK)
                }
        }
    }

    fun publishPlayerState(
        score: Int,
        linesCleared: Int,
        level: Int,
        alive: Boolean,
        garbageSent: Int,
        grid: List<List<BoardCell?>>
    ) {
        val playerRef = activeMyPlayerRef ?: return
        val payload = mapOf(
            FIELD_SCORE to score.coerceIn(0, MAX_SYNC_SCORE),
            FIELD_LINES to linesCleared.coerceIn(0, MAX_SYNC_LINES),
            FIELD_LEVEL to level.coerceIn(1, MAX_SYNC_LEVEL),
            FIELD_ALIVE to alive,
            FIELD_CONNECTED to true,
            FIELD_GARBAGE_SENT to garbageSent.coerceIn(0, MAX_SYNC_GARBAGE),
            FIELD_BOARD to TetrisEngine.encodeCompactBoard(grid)
        )
        playerRef.updateChildren(payload)

        if (!alive) {
            markMatchFinished()
        }
    }

    fun markMatchFinished() {
        if (matchFinished) return
        matchFinished = true
        activeMatchRoomRef?.child(FIELD_STATUS)?.setValue(STATUS_FINISHED)
    }

    fun leaveActiveRoom() {
        removeGuestListener()
        removeOpponentListener()

        val waitingRoom = waitingRoomRef
        waitingRoomRef = null
        if (waitingRoom != null) {
            waitingRoom.onDisconnect().cancel()
            waitingRoom.removeValue()
        }

        val myPlayerRef = activeMyPlayerRef
        val matchRoomRef = activeMatchRoomRef
        val wasHost = activeIsHost
        val wasFinished = matchFinished

        activeMyPlayerRef = null
        activeMatchRoomRef = null
        activeIsHost = false
        matchFinished = false
        lastValidOpponentGrid = GameState.emptyGrid()

        if (myPlayerRef != null) {
            myPlayerRef.child(FIELD_CONNECTED).onDisconnect().cancel()
            myPlayerRef.child(FIELD_CONNECTED).setValue(false)
        }
        if (wasHost && wasFinished && matchRoomRef != null) {
            matchRoomRef.removeValue()
        }
    }

    fun release() {
        leaveActiveRoom()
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
        attemptsLeft: Int,
        onRoomCreated: (roomCode: String) -> Unit,
        onMatchStarted: (MatchSession) -> Unit,
        onOpponentUpdate: (OpponentSnapshot) -> Unit,
        onOpponentDisconnected: () -> Unit,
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
                    FIELD_SEED to seed,
                    FIELD_CREATED_AT to ServerValue.TIMESTAMP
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
                        attemptsLeft = attemptsLeft - 1,
                        onRoomCreated = onRoomCreated,
                        onMatchStarted = onMatchStarted,
                        onOpponentUpdate = onOpponentUpdate,
                        onOpponentDisconnected = onOpponentDisconnected,
                        onError = onError
                    )
                    return
                }

                waitingRoomRef = roomRef
                roomRef.onDisconnect().removeValue()
                onRoomCreated(code)
                listenForGuest(
                    roomRef = roomRef,
                    roomCode = code,
                    seed = seed,
                    hostUid = uid,
                    onMatchStarted = onMatchStarted,
                    onOpponentUpdate = onOpponentUpdate,
                    onOpponentDisconnected = onOpponentDisconnected
                )
            }
        })
    }

    private fun listenForGuest(
        roomRef: DatabaseReference,
        roomCode: String,
        seed: Long,
        hostUid: String,
        onMatchStarted: (MatchSession) -> Unit,
        onOpponentUpdate: (OpponentSnapshot) -> Unit,
        onOpponentDisconnected: () -> Unit
    ) {
        removeGuestListener()
        val guestRef = roomRef.child(FIELD_GUEST)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val guestUid = snapshot.getValue(String::class.java)
                if (!guestUid.isNullOrBlank() && guestUid != hostUid) {
                    removeGuestListener()
                    roomRef.onDisconnect().cancel()
                    waitingRoomRef = null

                    startMatchSync(
                        roomRef = roomRef,
                        myUid = hostUid,
                        opponentUid = guestUid,
                        isHost = true,
                        onOpponentUpdate = onOpponentUpdate,
                        onOpponentDisconnected = onOpponentDisconnected
                    )
                    onMatchStarted(MatchSession(roomCode = roomCode, seed = seed, isHost = true))
                }
            }

            override fun onCancelled(error: DatabaseError) {
                removeGuestListener()
            }
        }
        activeGuestRef = guestRef
        activeGuestListener = listener
        guestRef.addValueEventListener(listener)
    }

    private fun claimGuestSlot(
        roomRef: DatabaseReference,
        roomCode: String,
        uid: String,
        onMatchStarted: (MatchSession) -> Unit,
        onOpponentUpdate: (OpponentSnapshot) -> Unit,
        onOpponentDisconnected: () -> Unit,
        onError: (errorKey: String) -> Unit
    ) {
        roomRef.runTransaction(object : Transaction.Handler {
            override fun doTransaction(currentData: MutableData): Transaction.Result {
                val roomMap = currentData.value as? Map<*, *> ?: return Transaction.success(currentData)
                val host = roomMap[FIELD_HOST] as? String
                val status = roomMap[FIELD_STATUS] as? String
                val guest = roomMap[FIELD_GUEST] as? String

                if (host.isNullOrBlank() || host == uid || status != STATUS_WAITING || !guest.isNullOrBlank()) {
                    return Transaction.abort()
                }

                currentData.child(FIELD_GUEST).value = uid
                currentData.child(FIELD_STATUS).value = STATUS_PLAYING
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
                val assignedGuest = currentData?.child(FIELD_GUEST)?.getValue(String::class.java)
                val hostUid = currentData?.child(FIELD_HOST)?.getValue(String::class.java)
                val seed = currentData?.child(FIELD_SEED)?.getValue(Long::class.java) ?: 0L

                when {
                    committed && assignedGuest == uid && !hostUid.isNullOrBlank() -> {
                        startMatchSync(
                            roomRef = roomRef,
                            myUid = uid,
                            opponentUid = hostUid,
                            isHost = false,
                            onOpponentUpdate = onOpponentUpdate,
                            onOpponentDisconnected = onOpponentDisconnected
                        )
                        onMatchStarted(MatchSession(roomCode = roomCode, seed = seed, isHost = false))
                    }
                    currentData == null || !currentData.exists() -> onError(ERROR_ROOM_NOT_FOUND)
                    hostUid == uid -> onError(ERROR_SELF_JOIN)
                    else -> onError(ERROR_ROOM_FULL)
                }
            }
        })
    }

    private fun startMatchSync(
        roomRef: DatabaseReference,
        myUid: String,
        opponentUid: String,
        isHost: Boolean,
        onOpponentUpdate: (OpponentSnapshot) -> Unit,
        onOpponentDisconnected: () -> Unit
    ) {
        removeOpponentListener()
        activeMatchRoomRef = roomRef
        activeIsHost = isHost
        matchFinished = false
        lastValidOpponentGrid = GameState.emptyGrid()

        val playersRef = roomRef.child(PLAYERS_NODE)
        val myPlayerRef = playersRef.child(myUid)
        activeMyPlayerRef = myPlayerRef

        val initialPayload = mapOf(
            FIELD_SCORE to 0,
            FIELD_LINES to 0,
            FIELD_LEVEL to 1,
            FIELD_ALIVE to true,
            FIELD_CONNECTED to true,
            FIELD_GARBAGE_SENT to 0,
            FIELD_BOARD to TetrisEngine.encodeCompactBoard(GameState.emptyGrid())
        )
        myPlayerRef.setValue(initialPayload)
        myPlayerRef.child(FIELD_CONNECTED).onDisconnect().setValue(false)

        val opponentRef = playersRef.child(opponentUid)
        var opponentSeen = false
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) {
                    if (opponentSeen) {
                        onOpponentDisconnected()
                    }
                    return
                }
                opponentSeen = true

                val score = (snapshot.child(FIELD_SCORE).getValue(Long::class.java) ?: 0L)
                    .coerceIn(0L, MAX_SYNC_SCORE.toLong()).toInt()
                val lines = (snapshot.child(FIELD_LINES).getValue(Long::class.java) ?: 0L)
                    .coerceIn(0L, MAX_SYNC_LINES.toLong()).toInt()
                val level = (snapshot.child(FIELD_LEVEL).getValue(Long::class.java) ?: 1L)
                    .coerceIn(1L, MAX_SYNC_LEVEL.toLong()).toInt()
                val alive = snapshot.child(FIELD_ALIVE).getValue(Boolean::class.java) ?: true
                val connected = snapshot.child(FIELD_CONNECTED).getValue(Boolean::class.java) ?: true
                val garbageSent = (snapshot.child(FIELD_GARBAGE_SENT).getValue(Long::class.java) ?: 0L)
                    .coerceIn(0L, MAX_SYNC_GARBAGE.toLong()).toInt()
                val boardRaw = snapshot.child(FIELD_BOARD).getValue(String::class.java)
                val decodedGrid = boardRaw?.let { TetrisEngine.decodeCompactBoard(it) }
                if (decodedGrid != null) {
                    lastValidOpponentGrid = decodedGrid
                }

                onOpponentUpdate(
                    OpponentSnapshot(
                        score = score,
                        linesCleared = lines,
                        level = level,
                        alive = alive,
                        connected = connected,
                        garbageSent = garbageSent,
                        grid = lastValidOpponentGrid
                    )
                )
            }

            override fun onCancelled(error: DatabaseError) {
                removeOpponentListener()
            }
        }
        activeOpponentRef = opponentRef
        activeOpponentListener = listener
        opponentRef.addValueEventListener(listener)
    }

    private fun removeGuestListener() {
        val ref = activeGuestRef
        val listener = activeGuestListener
        activeGuestRef = null
        activeGuestListener = null
        if (ref != null && listener != null) {
            ref.removeEventListener(listener)
        }
    }

    private fun removeOpponentListener() {
        val ref = activeOpponentRef
        val listener = activeOpponentListener
        activeOpponentRef = null
        activeOpponentListener = null
        if (ref != null && listener != null) {
            ref.removeEventListener(listener)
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
        private const val PLAYERS_NODE = "players"

        private const val FIELD_HOST = "host"
        private const val FIELD_GUEST = "guest"
        private const val FIELD_STATUS = "status"
        private const val FIELD_SEED = "seed"
        private const val FIELD_CREATED_AT = "createdAt"

        private const val FIELD_SCORE = "score"
        private const val FIELD_LINES = "lines"
        private const val FIELD_LEVEL = "level"
        private const val FIELD_ALIVE = "alive"
        private const val FIELD_CONNECTED = "connected"
        private const val FIELD_GARBAGE_SENT = "garbageSent"
        private const val FIELD_BOARD = "board"

        private const val STATUS_WAITING = "waiting"
        private const val STATUS_PLAYING = "playing"
        private const val STATUS_FINISHED = "finished"

        private const val MAX_CREATE_ATTEMPTS = 5
        private const val MAX_SYNC_SCORE = 10_000_000
        private const val MAX_SYNC_LINES = 100_000
        private const val MAX_SYNC_LEVEL = 1_000
        private const val MAX_SYNC_GARBAGE = 10_000

        const val ERROR_AUTH = "error_auth"
        const val ERROR_NETWORK = "error_network"
        const val ERROR_ROOM_CREATE = "error_room_create"
        const val ERROR_ROOM_NOT_FOUND = "error_room_not_found"
        const val ERROR_ROOM_FULL = "error_room_full"
        const val ERROR_INVALID_CODE = "error_invalid_code"
        const val ERROR_SELF_JOIN = "error_self_join"

        fun normalizeRoomCode(raw: String): String = raw.trim().uppercase()

        fun isValidRoomCode(code: String): Boolean = GameConfig.ROOM_CODE_REGEX.matches(code)
    }
}
