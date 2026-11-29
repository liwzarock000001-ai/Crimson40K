package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

sealed class CloudSaveUiState {
    data object Idle : CloudSaveUiState()
    data object Syncing : CloudSaveUiState()
    data class Success(val message: String) : CloudSaveUiState()
    data class Error(val message: String) : CloudSaveUiState()
}

class CloudSaveRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    constructor(context: Context) : this(
        try {
            val dbId = context.applicationContext.getString(R.string.firestore_database_id).trim()
            if (dbId.isNotBlank() && dbId != "(default)") {
                FirebaseFirestore.getInstance(dbId)
            } else {
                FirebaseFirestore.getInstance()
            }
        } catch (_: Exception) {
            FirebaseFirestore.getInstance()
        },
        FirebaseAuth.getInstance()
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Must be signed in with Google for Cloud Save.")
    }

    suspend fun saveSection(
        saveType: String,
        schemaVersion: Int,
        payload: Map<String, Any?>
    ): Result<Unit> {
        return runCatching {
            val uid = requireUserId()
            val path = "users/$uid/saves/$saveType"
            val docRef = db.collection("users").document(uid).savesDocument(saveType) // helper below
            val nowMs = System.currentTimeMillis()

            val snapshot = db.collection("users").document(uid).collection("saves").document(saveType).get().await()
            val exists = snapshot.exists()

            val data = buildMap<String, Any?> {
                put("userId", uid)
                put("saveType", saveType)
                put("schemaVersion", schemaVersion)
                put("clientUpdatedAtMs", nowMs)
                put("payload", payload)
                put("updatedAt", FieldValue.serverTimestamp())
                if (!exists || !snapshot.contains("createdAt")) {
                    put("createdAt", FieldValue.serverTimestamp())
                }
            }

            db.collection("users").document(uid).collection("saves").document(saveType)
                .set(data, SetOptions.merge())
                .await()
            Unit
        }.onFailure { e ->
            val uid = auth.currentUser?.uid ?: "unauth"
            val path = "users/$uid/saves/$saveType"
            handleFirestoreError(e, OperationType.WRITE, path)
        }
    }

    suspend fun fetchSection(saveType: String): Result<Map<String, Any?>?> {
        return runCatching {
            val uid = requireUserId()
            val doc = db.collection("users").document(uid).collection("saves").document(saveType).get().await()
            if (doc.exists()) doc.data else null
        }.onFailure { e ->
            val uid = auth.currentUser?.uid ?: "unauth"
            val path = "users/$uid/saves/$saveType"
            handleFirestoreError(e, OperationType.GET, path)
        }
    }

    suspend fun fetchAllSaves(): Result<Map<String, Map<String, Any?>?>> {
        return runCatching {
            val uid = requireUserId()
            val sections = listOf("settings", "setup", "battle", "coop_setup", "career")
            val results = mutableMapOf<String, Map<String, Any?>?>()
            for (sec in sections) {
                val doc = db.collection("users").document(uid).collection("saves").document(sec).get().await()
                results[sec] = if (doc.exists()) doc.data else null
            }
            results
        }.onFailure { e ->
            val uid = auth.currentUser?.uid ?: "unauth"
            handleFirestoreError(e, OperationType.LIST, "users/$uid/saves")
        }
    }

    suspend fun syncBattleRecords(localRecords: List<BattleRecordEntity>): Result<List<BattleRecordEntity>> {
        return runCatching {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("battle_records")
            
            // Upload local records that may be missing in cloud
            for (rec in localRecords) {
                val recordId = "rec_${rec.timestamp}_${rec.id}"
                val docRef = colRef.document(recordId)
                val doc = docRef.get().await()
                if (!doc.exists()) {
                    val data = mapOf(
                        "userId" to uid,
                        "winnerFaction" to rec.winnerFaction,
                        "playerFaction" to rec.playerFaction,
                        "playerWon" to rec.playerWon,
                        "rounds" to rec.rounds,
                        "playerKills" to rec.playerKills,
                        "enemyKills" to rec.enemyKills,
                        "recordedAtMs" to rec.timestamp,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                    docRef.set(data).await()
                }
            }

            // Fetch cloud records and return merged list
            val cloudSnap = colRef.get().await()
            val cloudRecords = cloudSnap.documents.mapNotNull { doc ->
                val m = doc.data ?: return@mapNotNull null
                BattleRecordEntity(
                    winnerFaction = (m["winnerFaction"] as? String) ?: "Marines",
                    playerFaction = (m["playerFaction"] as? String) ?: "Marines",
                    playerWon = (m["playerWon"] as? Boolean) ?: true,
                    rounds = (m["rounds"] as? Number)?.toInt() ?: 1,
                    playerKills = (m["playerKills"] as? Number)?.toInt() ?: 0,
                    enemyKills = (m["enemyKills"] as? Number)?.toInt() ?: 0,
                    timestamp = (m["recordedAtMs"] as? Number)?.toLong() ?: System.currentTimeMillis()
                )
            }

            // Combine and sort by timestamp descending, keep top 30
            val combined = (localRecords + cloudRecords)
                .distinctBy { it.timestamp to it.playerKills to it.enemyKills }
                .sortedByDescending { it.timestamp }
                .take(30)

            combined
        }.onFailure { e ->
            val uid = auth.currentUser?.uid ?: "unauth"
            handleFirestoreError(e, OperationType.LIST, "users/$uid/battle_records")
        }
    }
}

private fun com.google.firebase.firestore.DocumentReference.savesDocument(saveType: String) =
    collection("saves").document(saveType)
