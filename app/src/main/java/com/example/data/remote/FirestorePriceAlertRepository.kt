package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.model.AlertTradeIntent
import com.example.model.PreciousMetal
import com.example.model.PriceAlertEvaluator
import com.example.model.PriceAlertRule
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestorePriceAlertRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        ),
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول أولاً لإدارة تنبيهات الأسعار.")

    private fun alertsCollection(userId: String) =
        db.collection("users").document(userId).collection("price_alerts")

    fun observePriceAlerts(userId: String): Flow<List<PriceAlertRule>> = flow {
        val path = "users/$userId/price_alerts"
        emitAll(
            alertsCollection(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PriceAlertRuleRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                        .map { it.toDomain() }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw (fsErr ?: error)
                },
        )
    }

    suspend fun createAlertRule(
        metal: PreciousMetal,
        intent: AlertTradeIntent,
        targetPriceEgp: Double,
        repeatAfterRearm: Boolean = true,
        note: String = "",
    ): Result<PriceAlertRule> {
        val cleanNote = note.trim().take(PriceAlertEvaluator.MAX_NOTE_LENGTH)
        if (!targetPriceEgp.isFinite() ||
            targetPriceEgp < PriceAlertEvaluator.MIN_TARGET_EGP ||
            targetPriceEgp > PriceAlertEvaluator.MAX_TARGET_EGP
        ) {
            return Result.failure(IllegalArgumentException("السعر المستهدف غير صالح."))
        }
        val uid = try {
            requireUserId()
        } catch (e: IllegalStateException) {
            return Result.failure(e)
        }
        val docRef = alertsCollection(uid).document()
        val nowMs = System.currentTimeMillis()
        val record = PriceAlertRuleRecord(
            id = docRef.id,
            userId = uid,
            metal = metal.name,
            intent = intent.name,
            targetPriceEgp = targetPriceEgp,
            enabled = true,
            repeatAfterRearm = repeatAfterRearm,
            wasTriggered = false,
            note = cleanNote,
        )
        return try {
            docRef.set(record.toCreateMap()).await()
            Result.success(
                record.toDomain().copy(
                    createdAtMs = nowMs,
                    updatedAtMs = nowMs,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun setAlertEnabled(alertId: String, enabled: Boolean): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: IllegalStateException) {
            return Result.failure(e)
        }
        val docRef = alertsCollection(uid).document(alertId)
        val updates = mutableMapOf<String, Any>(
            "enabled" to enabled,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (enabled) {
            updates["wasTriggered"] = false
        }
        return try {
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun markAlertTriggeredState(
        alertId: String,
        wasTriggered: Boolean,
        triggeredPriceEgp: Double? = null,
        triggeredAtMs: Long? = null,
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: IllegalStateException) {
            return Result.failure(e)
        }
        val docRef = alertsCollection(uid).document(alertId)
        val updates = mutableMapOf<String, Any>(
            "wasTriggered" to wasTriggered,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (wasTriggered && triggeredPriceEgp != null && triggeredPriceEgp >= 1.0) {
            updates["lastTriggeredPriceEgp"] = triggeredPriceEgp
            updates["lastTriggeredAtMs"] = (triggeredAtMs ?: System.currentTimeMillis()).coerceAtLeast(0L)
        }
        return try {
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteAlertRule(alertId: String): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: IllegalStateException) {
            return Result.failure(e)
        }
        val docRef = alertsCollection(uid).document(alertId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }
}
