package com.example.data

import android.content.Context
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val takaBalance: Long = 0L,
    val unlockedOutfits: List<String> = listOf(CustomizationCatalog.DEFAULT_OUTFIT_ID),
    val equippedOutfit: String = CustomizationCatalog.DEFAULT_OUTFIT_ID,
    val unlockedStickers: List<String> = listOf(CustomizationCatalog.DEFAULT_STICKER_ID),
    val equippedSticker: String = CustomizationCatalog.DEFAULT_STICKER_ID,
    @get:PropertyName("isBanned")
    @PropertyName("isBanned")
    val isBanned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

/**
 * Cloud save repository scoped to /users/{uid} on the named Firestore database,
 * plus Super Admin read/list/manage methods.
 */
class UserProfileRepository(
    private val db: FirebaseFirestore?,
) {
    constructor(context: Context) : this(safeFirestore(context))

    private fun requireUserId(): String =
        safeFirebaseAuth()?.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    suspend fun loadOrCreateProfile(displayName: String?, email: String?): Result<UserProfile> {
        val firestore = db
            ?: return Result.failure(IllegalStateException("Firebase সংযোগ নেই (গেস্ট মোড চালু)।"))
        val uid = try {
            requireUserId()
        } catch (e: IllegalStateException) {
            return Result.failure(e)
        }
        val docPath = "users/$uid"
        val safeEmail = (email ?: "").trim().take(120)
        val safeName = (displayName ?: "").trim().take(80)
        return try {
            val docRef = firestore.collection("users").document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val parsed = parseSafeProfile(snap, uid)
                // Backfill email for existing Step 3 profiles so Super Admin can search them by Gmail
                if (parsed.email.isBlank() && safeEmail.isNotBlank() && !parsed.isBanned) {
                    try {
                        docRef.update(
                            mapOf(
                                "email" to safeEmail,
                                "displayName" to safeName.ifBlank { parsed.displayName },
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        ).await()
                    } catch (_: Exception) {
                    }
                    Result.success(parsed.copy(email = safeEmail))
                } else {
                    Result.success(parsed)
                }
            } else {
                val initial = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "takaBalance" to 0L,
                    "unlockedOutfits" to listOf(CustomizationCatalog.DEFAULT_OUTFIT_ID),
                    "equippedOutfit" to CustomizationCatalog.DEFAULT_OUTFIT_ID,
                    "unlockedStickers" to listOf(CustomizationCatalog.DEFAULT_STICKER_ID),
                    "equippedSticker" to CustomizationCatalog.DEFAULT_STICKER_ID,
                    "isBanned" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (safeEmail.isNotBlank()) {
                    initial["email"] = safeEmail
                }
                docRef.set(initial).await()
                Result.success(
                    UserProfile(
                        userId = uid,
                        email = safeEmail,
                        displayName = safeName,
                        takaBalance = 0L,
                        unlockedOutfits = listOf(CustomizationCatalog.DEFAULT_OUTFIT_ID),
                        equippedOutfit = CustomizationCatalog.DEFAULT_OUTFIT_ID,
                        unlockedStickers = listOf(CustomizationCatalog.DEFAULT_STICKER_ID),
                        equippedSticker = CustomizationCatalog.DEFAULT_STICKER_ID,
                        isBanned = false,
                    ),
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveProgress(
        takaBalance: Int,
        unlockedOutfits: Set<String>,
        equippedOutfit: String,
        unlockedStickers: Set<String>,
        equippedSticker: String,
    ): Result<Unit> {
        val firestore = db
            ?: return Result.failure(IllegalStateException("Firebase সংযোগ নেই।"))
        val uid = try {
            requireUserId()
        } catch (e: IllegalStateException) {
            return Result.failure(e)
        }
        val docPath = "users/$uid"
        return try {
            val safeBalance = takaBalance.coerceIn(0, 99_999_999).toLong()
            val safeOutfits = unlockedOutfits
                .filter { id -> CustomizationCatalog.driverOutfits.any { it.id == id } }
                .ifEmpty { listOf(CustomizationCatalog.DEFAULT_OUTFIT_ID) }
                .take(10)
            val safeEquippedOutfit = if (equippedOutfit in safeOutfits) equippedOutfit else safeOutfits.first()

            val safeStickers = unlockedStickers
                .filter { id -> STICKER_SLUG_REGEX.matches(id) }
                .ifEmpty { listOf(CustomizationCatalog.DEFAULT_STICKER_ID) }
                .take(40)
            val safeEquippedSticker = if (equippedSticker in safeStickers) equippedSticker else safeStickers.first()

            val updateMap = mapOf(
                "takaBalance" to safeBalance,
                "unlockedOutfits" to safeOutfits,
                "equippedOutfit" to safeEquippedOutfit,
                "unlockedStickers" to safeStickers,
                "equippedSticker" to safeEquippedSticker,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            firestore.collection("users").document(uid).update(updateMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /** Super Admin ONLY: fetch all registered users for the Users & Taka tab. */
    suspend fun listAllUsersForAdmin(): Result<List<UserProfile>> {
        val firestore = db
            ?: return Result.failure(IllegalStateException("Firebase সংযোগ নেই।"))
        return try {
            val snaps = firestore.collection("users").get().await()
            val list = snaps.documents.map { doc -> parseSafeProfile(doc, doc.id) }
                .sortedByDescending { it.takaBalance }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users")
            Result.failure(e)
        }
    }

    /** Super Admin ONLY: adjust wallet balance, unlock items, or ban/unban any user. */
    suspend fun adminUpdateUser(
        targetUid: String,
        newBalance: Int? = null,
        unlockOutfits: List<String>? = null,
        unlockStickers: List<String>? = null,
        isBanned: Boolean? = null,
    ): Result<Unit> {
        val firestore = db
            ?: return Result.failure(IllegalStateException("Firebase সংযোগ নেই।"))
        val docPath = "users/$targetUid"
        return try {
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (newBalance != null) {
                updates["takaBalance"] = newBalance.coerceIn(0, 99_999_999).toLong()
            }
            if (unlockOutfits != null) {
                updates["unlockedOutfits"] = unlockOutfits
                    .filter { id -> CustomizationCatalog.driverOutfits.any { it.id == id } }
                    .ifEmpty { listOf(CustomizationCatalog.DEFAULT_OUTFIT_ID) }
                    .distinct()
                    .take(10)
            }
            if (unlockStickers != null) {
                updates["unlockedStickers"] = unlockStickers
                    .filter { id -> STICKER_SLUG_REGEX.matches(id) }
                    .ifEmpty { listOf(CustomizationCatalog.DEFAULT_STICKER_ID) }
                    .distinct()
                    .take(40)
            }
            if (isBanned != null) {
                updates["isBanned"] = isBanned
            }
            firestore.collection("users").document(targetUid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private fun parseSafeProfile(snap: DocumentSnapshot, uid: String): UserProfile {
        val data = snap.data ?: return UserProfile(userId = uid)
        val balance = (data["takaBalance"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
        val outfits = (data["unlockedOutfits"] as? List<*>)
            ?.filterIsInstance<String>()
            ?.filter { id -> CustomizationCatalog.driverOutfits.any { it.id == id } }
            ?.ifEmpty { listOf(CustomizationCatalog.DEFAULT_OUTFIT_ID) }
            ?: listOf(CustomizationCatalog.DEFAULT_OUTFIT_ID)
        val rawOutfit = data["equippedOutfit"] as? String ?: CustomizationCatalog.DEFAULT_OUTFIT_ID
        val eqOutfit = if (rawOutfit in outfits) rawOutfit else outfits.first()

        val stickers = (data["unlockedStickers"] as? List<*>)
            ?.filterIsInstance<String>()
            ?.filter { id -> STICKER_SLUG_REGEX.matches(id) }
            ?.ifEmpty { listOf(CustomizationCatalog.DEFAULT_STICKER_ID) }
            ?: listOf(CustomizationCatalog.DEFAULT_STICKER_ID)
        val rawSticker = data["equippedSticker"] as? String ?: CustomizationCatalog.DEFAULT_STICKER_ID
        val eqSticker = if (rawSticker in stickers) rawSticker else stickers.first()

        return UserProfile(
            userId = uid,
            email = (data["email"] as? String ?: "").take(120),
            displayName = (data["displayName"] as? String ?: "").take(80),
            takaBalance = balance,
            unlockedOutfits = outfits,
            equippedOutfit = eqOutfit,
            unlockedStickers = stickers,
            equippedSticker = eqSticker,
            isBanned = data["isBanned"] as? Boolean ?: false,
            createdAt = snap.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = snap.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
        )
    }

    companion object {
        private val STICKER_SLUG_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,48}$")
    }
}
