package com.example.data

import android.content.Context
import com.example.R
import com.example.model.CallSession
import com.example.model.CallStatus
import com.example.model.CallType
import com.example.model.IceCandidateDoc
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class CallSignalingRepository(private val db: FirebaseFirestore) {

    companion object {
        private const val COL_CALLS = "calls"
        private const val SUB_OFFER = "offerCandidates"
        private const val SUB_ANSWER = "answerCandidates"

        fun create(context: Context): CallSignalingRepository {
            val databaseId = context.getString(R.string.firestore_database_id)
            return CallSignalingRepository(FirebaseFirestore.getInstance(databaseId))
        }

        fun generateCallId(): String = "call_${UUID.randomUUID().toString().replace("-", "").take(20)}"
    }

    fun observeCalls(myUid: String): Flow<List<CallSession>> = callbackFlow {
        val reg = db.collection(COL_CALLS)
            .whereArrayContains("memberUids", myUid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, COL_CALLS)
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.map { it.toCallSession() }
                    ?.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeCall(callId: String): Flow<CallSession?> = callbackFlow {
        val path = "$COL_CALLS/$callId"
        val reg = db.collection(COL_CALLS).document(callId)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.GET, path)
                    close(error)
                    return@addSnapshotListener
                }
                trySend(if (snap != null && snap.exists()) snap.toCallSession() else null)
            }
        awaitClose { reg.remove() }
    }

    suspend fun createCall(
        callId: String,
        callerUid: String,
        calleeUid: String,
        callType: String,
        offerSdp: String,
    ): Result<Unit> {
        if (callerUid.isBlank() || calleeUid.isBlank() || callerUid == calleeUid) {
            return Result.failure(Exception("Invalid call participants."))
        }
        val path = "$COL_CALLS/$callId"
        return try {
            val now = FieldValue.serverTimestamp()
            val payload = mutableMapOf<String, Any>(
                "memberUids" to listOf(callerUid, calleeUid).sorted(),
                "callerUid" to callerUid,
                "calleeUid" to calleeUid,
                "callType" to if (callType == CallType.VIDEO) CallType.VIDEO else CallType.AUDIO,
                "status" to CallStatus.RINGING,
                "offer" to offerSdp.take(60_000),
                "createdAt" to now,
                "updatedAt" to now,
            )
            db.collection(COL_CALLS).document(callId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.CREATE, path), e))
        }
    }

    suspend fun answerCall(callId: String, answerSdp: String): Result<Unit> {
        val path = "$COL_CALLS/$callId"
        return try {
            db.collection(COL_CALLS).document(callId)
                .update(
                    mapOf(
                        "status" to CallStatus.ACTIVE,
                        "answer" to answerSdp.take(60_000),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun updateCallStatus(callId: String, status: String): Result<Unit> {
        val path = "$COL_CALLS/$callId"
        return try {
            db.collection(COL_CALLS).document(callId)
                .update(
                    mapOf(
                        "status" to status,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun addIceCandidate(
        callId: String,
        isCaller: Boolean,
        memberUids: List<String>,
        senderUid: String,
        candidate: String,
        sdpMid: String,
        sdpMLineIndex: Int,
    ) {
        val cleanMembers = memberUids.filter { it.isNotBlank() }.distinct().sorted()
        if (candidate.isBlank() || cleanMembers.size != 2 || !cleanMembers.contains(senderUid)) return
        val sub = if (isCaller) SUB_OFFER else SUB_ANSWER
        val path = "$COL_CALLS/$callId/$sub"
        try {
            db.collection(COL_CALLS).document(callId)
                .collection(sub).document()
                .set(
                    mapOf(
                        "memberUids" to cleanMembers,
                        "senderUid" to senderUid,
                        "candidate" to candidate.take(4000),
                        "sdpMid" to sdpMid.take(120),
                        "sdpMLineIndex" to sdpMLineIndex.coerceIn(0, 32),
                    ),
                )
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
        }
    }

    fun observeRemoteCandidates(
        callId: String,
        isCaller: Boolean,
        myUid: String,
    ): Flow<IceCandidateDoc> = callbackFlow {
        val sub = if (isCaller) SUB_ANSWER else SUB_OFFER
        val path = "$COL_CALLS/$callId/$sub"
        val reg = db.collection(COL_CALLS).document(callId)
            .collection(sub)
            .whereArrayContains("memberUids", myUid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, path)
                    return@addSnapshotListener
                }
                snap?.documentChanges?.forEach { change ->
                    if (change.type == DocumentChange.Type.ADDED) {
                        val doc = change.document
                        val candidate = doc.getString("candidate").orEmpty()
                        if (candidate.isNotEmpty()) {
                            trySend(
                                IceCandidateDoc(
                                    id = doc.id,
                                    memberUids = (doc.get("memberUids") as? List<*>)
                                        ?.mapNotNull { it as? String }.orEmpty(),
                                    senderUid = doc.getString("senderUid").orEmpty(),
                                    candidate = candidate,
                                    sdpMid = doc.getString("sdpMid").orEmpty(),
                                    sdpMLineIndex = (doc.get("sdpMLineIndex") as? Number)?.toInt() ?: 0,
                                ),
                            )
                        }
                    }
                }
            }
        awaitClose { reg.remove() }
    }

    private fun DocumentSnapshot.toCallSession(): CallSession = CallSession(
        id = id,
        memberUids = (get("memberUids") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
        callerUid = getString("callerUid").orEmpty(),
        calleeUid = getString("calleeUid").orEmpty(),
        callType = getString("callType") ?: CallType.AUDIO,
        status = getString("status") ?: CallStatus.ENDED,
        offer = getString("offer"),
        answer = getString("answer"),
        createdAt = getTimestamp("createdAt", ServerTimestampBehavior.ESTIMATE),
        updatedAt = getTimestamp("updatedAt", ServerTimestampBehavior.ESTIMATE),
    )
}
