package com.mmk.ecotrackplus.data.firebase

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.mmk.ecotrackplus.data.carbon.CarbonRemoteDataSource
import com.mmk.ecotrackplus.domain.model.EmissionCategory
import com.mmk.ecotrackplus.domain.model.EmissionEntry
import kotlinx.coroutines.tasks.await
import kotlinx.datetime.LocalDate

/**
 * Firebase Firestore implementation of [CarbonRemoteDataSource].
 * Handles cloud synchronization of carbon emission entries.
 *
 * Firestore Structure:
 * ```
 * users/{userId}/carbon_entries/{entryId}
 * ```
 *
 * @property firestore The Firebase Firestore instance.
 */
class FirestoreCarbonDataSource(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
) : CarbonRemoteDataSource {

    companion object {
        private const val USERS_COLLECTION = "users"
        private const val ENTRIES_COLLECTION = "carbon_entries"
    }

    /**
     * Fetches all emission entries for a specific user from Firestore.
     * Uses [await] from kotlinx-coroutines-play-services for suspending calls.
     */
    override suspend fun fetchAll(userId: String): List<EmissionEntry> {
        return try {
            val snapshot = firestore
                .collection(USERS_COLLECTION)
                .document(userId)
                .collection(ENTRIES_COLLECTION)
                .get()
                .await()

            snapshot.documents.mapNotNull { doc ->
                doc.toEmissionEntry()
            }
        } catch (e: Exception) {
            // Log error but don't crash - offline-first means local data is primary
            emptyList()
        }
    }

    /**
     * Pushes a new entry to Firestore.
     * Uses [SetOptions.merge()] to avoid overwriting existing fields.
     */
    override suspend fun pushEntry(entry: EmissionEntry): Result<Unit> = runCatching {
        val data = entry.toFirestoreMap()
        firestore
            .collection(USERS_COLLECTION)
            .document(entry.userId)
            .collection(ENTRIES_COLLECTION)
            .document(entry.id)
            .set(data, SetOptions.merge())
            .await()
    }

    /**
     * Removes an entry from Firestore by its ID.
     * Note: This requires knowing the userId, which we extract from the entry path.
     */
    override suspend fun deleteEntry(id: String): Result<Unit> = runCatching {
        // We need to query to find the document first since we only have the ID
        // In a real app, you might want to pass userId as well
        val querySnapshot = firestore
            .collectionGroup(ENTRIES_COLLECTION)
            .whereEqualTo("id", id)
            .get()
            .await()

        querySnapshot.documents.forEach { doc ->
            doc.reference.delete().await()
        }
    }

    /**
     * Pushes multiple entries in batch for efficient background sync.
     * Uses Firestore batch writes for atomicity and better performance.
     */
    override suspend fun pushBatch(entries: List<EmissionEntry>): Result<Unit> = runCatching {
        if (entries.isEmpty()) return@runCatching

        // Firestore batch limit is 500 operations
        entries.chunked(500).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { entry ->
                val docRef = firestore
                    .collection(USERS_COLLECTION)
                    .document(entry.userId)
                    .collection(ENTRIES_COLLECTION)
                    .document(entry.id)
                batch.set(docRef, entry.toFirestoreMap(), SetOptions.merge())
            }
            batch.commit().await()
        }
    }

    /**
     * Converts an [EmissionEntry] to a Firestore-compatible map.
     */
    private fun EmissionEntry.toFirestoreMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "userId" to userId,
        "category" to category.name,
        "subType" to subType,
        "quantity" to quantity,
        "unit" to unit,
        "co2Kg" to co2Kg,
        "dateIso" to date.toString(),
        "note" to note,
        "isSynced" to true,
        "createdAt" to com.google.firebase.Timestamp.now(),
    )

    /**
     * Converts a Firestore document to an [EmissionEntry].
     * Returns null if the document is malformed.
     */
    private fun com.google.firebase.firestore.DocumentSnapshot.toEmissionEntry(): EmissionEntry? {
        return try {
            EmissionEntry(
                id = getString("id") ?: id,
                userId = getString("userId") ?: return null,
                category = EmissionCategory.valueOf(getString("category") ?: return null),
                subType = getString("subType") ?: return null,
                quantity = getDouble("quantity") ?: return null,
                unit = getString("unit") ?: return null,
                co2Kg = getDouble("co2Kg") ?: return null,
                date = LocalDate.parse(getString("dateIso") ?: return null),
                note = getString("note"),
                isSynced = true,
            )
        } catch (e: Exception) {
            null
        }
    }
}
