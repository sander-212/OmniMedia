package dev.sander212.omnimedia.features.library.data.repository

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.DocumentSnapshot
import dev.gitlive.firebase.firestore.FieldValue
import dev.gitlive.firebase.firestore.firestore
import dev.sander212.omnimedia.features.library.domain.model.LibraryItem
import dev.sander212.omnimedia.features.library.domain.repository.LibraryRepository
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import dev.sander212.omnimedia.features.media.domain.model.MediaKey
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlin.time.Clock

@Serializable
data class LibraryItemDto(
    val mediaId: Int,
    val title: String,
    val posterUrl: String,
    val rating: String,
    val mediaType: String,
    val listType: String,
    val addedAt: Long,
    val isMovie: Boolean? = null
)

class LibraryRepositoryImpl : LibraryRepository {
    private val firestore = Firebase.firestore
    private val auth = Firebase.auth
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val sharedLibraryFlows = linkedMapOf<String, Flow<List<LibraryItem>>>()
    private val activeLibraryCache = linkedMapOf<String, List<LibraryItem>>()
    private val lastSyncedCountsByUser = linkedMapOf<String, Triple<Int, Int, Int>>()
    private val pendingSyncedCountsByUser = mutableMapOf<String, Triple<Int, Int, Int>>()

    companion object {
        private const val MAX_CACHED_LIBRARY_USERS = 15
        private const val MAX_LISTENER_RETRIES = 5L
    }

    override suspend fun addMediaToList(item: MediaPreview, listType: LibraryListType): Result<Unit> {
        return try {
            val userId = auth.currentUser?.uid ?: throw Exception("User is not authenticated")
            val now = Clock.System.now().toEpochMilliseconds()

            val libraryItem = LibraryItemDto(
                mediaId = item.id,
                title = item.title,
                posterUrl = item.posterUrl,
                rating = item.rating,
                mediaType = item.mediaType.name,
                listType = listType.name,
                addedAt = now,
                isMovie = item.isMovie
            )

            val canonicalDocId = item.canonicalKey
            val libraryCollection = firestore.collection("users").document(userId).collection("library")
            libraryCollection.document(canonicalDocId).set(libraryItem)

            // Migrate legacy numeric doc ID if it belongs to the same media endpoint (Movie vs TV).
            deleteMatchingLegacyNumericDocIfPresent(
                userId = userId,
                mediaId = item.id,
                isMovie = item.isMovie
            )

            activeLibraryCache[userId]?.let { cached ->
                val updatedDomain = LibraryItem(
                    mediaId = item.id,
                    title = item.title,
                    posterUrl = item.posterUrl,
                    rating = item.rating,
                    mediaType = item.mediaType.name,
                    listType = listType,
                    addedAt = now,
                    isMovie = item.isMovie
                )
                val next = cached.filterNot { it.canonicalKey == canonicalDocId } + updatedDomain
                activeLibraryCache[userId] = next
                syncDenormalizedCountsIfNeeded(userId, next)
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun addMediaBatchToList(items: List<Pair<MediaPreview, LibraryListType>>): Result<Int> {
        if (items.isEmpty()) return Result.success(0)
        return try {
            val userId = auth.currentUser?.uid ?: throw Exception("User is not authenticated")
            val baseNow = Clock.System.now().toEpochMilliseconds()
            val deduplicated = linkedMapOf<String, Pair<MediaPreview, LibraryListType>>()
            items.forEach { pair -> deduplicated[pair.first.canonicalKey] = pair }
            val uniqueList = deduplicated.values.toList()

            val libraryCollection = firestore.collection("users").document(userId).collection("library")
            val addedDomainItems = mutableListOf<LibraryItem>()

            // Firestore WriteBatch supports up to 500 writes; use 400 per chunk for safety.
            uniqueList.chunked(400).forEachIndexed { chunkIndex, chunk ->
                val batch = firestore.batch()
                chunk.forEachIndexed { itemIdx, (item, listType) ->
                    val timestamp = baseNow + (chunkIndex * 400L) + itemIdx
                    val dto = LibraryItemDto(
                        mediaId = item.id,
                        title = item.title,
                        posterUrl = item.posterUrl,
                        rating = item.rating,
                        mediaType = item.mediaType.name,
                        listType = listType.name,
                        addedAt = timestamp,
                        isMovie = item.isMovie
                    )
                    batch.set(libraryCollection.document(item.canonicalKey), dto)
                    addedDomainItems.add(
                        LibraryItem(
                            mediaId = item.id,
                            title = item.title,
                            posterUrl = item.posterUrl,
                            rating = item.rating,
                            mediaType = item.mediaType.name,
                            listType = listType,
                            addedAt = timestamp,
                            isMovie = item.isMovie
                        )
                    )
                }
                batch.commit()
            }

            val currentCached = activeLibraryCache[userId]
                ?: fetchLibraryItemsSnapshotResult(userId).getOrNull()
            if (currentCached != null) {
                val addedKeys = addedDomainItems.map { it.canonicalKey }.toSet()
                val merged = currentCached.filterNot { it.canonicalKey in addedKeys } + addedDomainItems
                activeLibraryCache[userId] = merged
                syncDenormalizedCountsIfNeeded(userId, merged)
            }

            Result.success(uniqueList.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun fetchLibraryItemsSnapshotResult(userId: String): Result<List<LibraryItem>> {
        return try {
            val snapshot = firestore.collection("users")
                .document(userId)
                .collection("library")
                .get()
            val parsed = parseLibraryDocuments(snapshot.documents)
            activeLibraryCache[userId] = parsed
            Result.success(parsed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getLibraryItemsSnapshot(): List<LibraryItem> {
        val userId = auth.currentUser?.uid ?: return emptyList()
        activeLibraryCache[userId]?.let { return it }
        return fetchLibraryItemsSnapshotResult(userId).getOrDefault(emptyList())
    }

    override fun getLibraryItemsFlow(): Flow<List<LibraryItem>> {
        val userId = auth.currentUser?.uid ?: return flowOf(emptyList())
        return getUserLibraryItemsFlow(userId)
    }

    override fun getUserLibraryItemsFlow(userId: String): Flow<List<LibraryItem>> {
        if (userId.isBlank()) return flowOf(emptyList())

        sharedLibraryFlows[userId]?.let { return it }

        if (sharedLibraryFlows.size >= MAX_CACHED_LIBRARY_USERS) {
            val currentUid = auth.currentUser?.uid
            val evictKey = sharedLibraryFlows.keys.firstOrNull { it != currentUid && it !in activeLibraryCache }
                ?: sharedLibraryFlows.keys.firstOrNull { it != currentUid }
            if (evictKey != null) {
                sharedLibraryFlows.remove(evictKey)
                lastSyncedCountsByUser.remove(evictKey)
            }
        }

        val flow = firestore.collection("users").document(userId).collection("library")
            .snapshots()
            .map { querySnapshot ->
                parseLibraryDocuments(querySnapshot.documents)
            }
            .onEach { items ->
                activeLibraryCache[userId] = items
                if (auth.currentUser?.uid == userId) {
                    syncDenormalizedCountsIfNeeded(userId, items)
                }
            }
            .retryWhen { cause, attempt ->
                if (cause is CancellationException || attempt >= MAX_LISTENER_RETRIES) {
                    false
                } else {
                    delay(1_000L * (1L shl attempt.toInt().coerceAtMost(4)))
                    true
                }
            }
            .catch {
                emit(activeLibraryCache[userId] ?: emptyList())
            }
            .onCompletion {
                activeLibraryCache.remove(userId)
            }
            .shareIn(
                scope = scope,
                started = SharingStarted.WhileSubscribed(
                    stopTimeoutMillis = 5_000L,
                    replayExpirationMillis = 0L
                ),
                replay = 1
            )
        sharedLibraryFlows[userId] = flow
        return flow
    }

    override suspend fun getMediaListType(mediaId: Int, isMovie: Boolean): Result<LibraryListType?> {
        return try {
            val userId = auth.currentUser?.uid ?: throw Exception("User is not authenticated")
            val canonicalDocId = MediaKey.canonical(mediaId, isMovie)

            activeLibraryCache[userId]?.let { cachedItems ->
                return Result.success(cachedItems.firstOrNull { it.canonicalKey == canonicalDocId }?.listType)
            }

            val libraryCollection = firestore.collection("users").document(userId).collection("library")
            val canonicalDoc = libraryCollection.document(canonicalDocId).get()
            if (canonicalDoc.exists) {
                return Result.success(parseLibraryDoc(canonicalDoc)?.listType)
            }

            // Backwards-compatible lookup for legacy numeric document IDs (only if Movie/TV type matches).
            val legacyDoc = libraryCollection.document(mediaId.toString()).get()
            if (legacyDoc.exists) {
                val parsed = parseLibraryDoc(legacyDoc)
                if (parsed != null && parsed.resolvedIsMovie == isMovie) {
                    return Result.success(parsed.listType)
                }
            }

            Result.success(null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun syncDenormalizedCountsIfNeeded(userId: String, items: List<LibraryItem>) {
        val countedItems = items.filter {
            it.listType == LibraryListType.WATCHED || it.listType == LibraryListType.FAVORITES
        }
        val movies = countedItems.count { it.mediaType == MediaType.MOVIE.name }
        val series = countedItems.count { it.mediaType == MediaType.SERIAL.name }
        val anime = countedItems.count { it.mediaType == MediaType.ANIME.name }
        val counts = Triple(movies, series, anime)
        if (lastSyncedCountsByUser[userId] == counts || pendingSyncedCountsByUser[userId] == counts) return
        pendingSyncedCountsByUser[userId] = counts

        scope.launch {
            try {
                firestore.collection("users")
                    .document(userId)
                    .set(
                        mapOf(
                            "moviesCount" to movies,
                            "seriesCount" to series,
                            "animeCount" to anime,
                            "email" to FieldValue.delete
                        ),
                        merge = true
                    )
                if (lastSyncedCountsByUser.size >= MAX_CACHED_LIBRARY_USERS && userId !in lastSyncedCountsByUser) {
                    val evictKey = lastSyncedCountsByUser.keys.firstOrNull { it != auth.currentUser?.uid }
                    if (evictKey != null) lastSyncedCountsByUser.remove(evictKey)
                }
                lastSyncedCountsByUser[userId] = counts
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Leave lastSyncedCountsByUser unchanged so next library event retries cleanly.
            } finally {
                if (pendingSyncedCountsByUser[userId] == counts) {
                    pendingSyncedCountsByUser.remove(userId)
                }
            }
        }
    }

    private fun parseLibraryDoc(doc: DocumentSnapshot): LibraryItem? {
        runCatching {
            val dto = doc.data<LibraryItemDto>()
            val parsedListType = runCatching { LibraryListType.valueOf(dto.listType) }.getOrNull()
                ?: LibraryListType.WATCHED
            return LibraryItem(
                mediaId = dto.mediaId,
                title = dto.title,
                posterUrl = dto.posterUrl,
                rating = dto.rating,
                mediaType = dto.mediaType,
                listType = parsedListType,
                addedAt = dto.addedAt,
                isMovie = dto.isMovie
            )
        }

        val mediaId = runCatching { doc.get<Int>("mediaId") }.getOrNull()
            ?: doc.id.toIntOrNull()
            ?: return null
        val title = runCatching { doc.get<String>("title") }.getOrNull() ?: ""
        val posterUrl = runCatching { doc.get<String>("posterUrl") }.getOrNull() ?: ""
        val rating = runCatching { doc.get<String>("rating") }.getOrNull() ?: "0.0"
        val mediaType = runCatching { doc.get<String>("mediaType") }.getOrNull() ?: MediaType.MOVIE.name
        val listTypeStr = runCatching { doc.get<String>("listType") }.getOrNull() ?: LibraryListType.WATCHED.name
        val listType = runCatching { LibraryListType.valueOf(listTypeStr) }.getOrNull() ?: LibraryListType.WATCHED
        val addedAt = runCatching { doc.get<Long>("addedAt") }.getOrNull() ?: 0L
        val isMovie = runCatching { doc.get<Boolean>("isMovie") }.getOrNull()

        return LibraryItem(
            mediaId = mediaId,
            title = title,
            posterUrl = posterUrl,
            rating = rating,
            mediaType = mediaType,
            listType = listType,
            addedAt = addedAt,
            isMovie = isMovie
        )
    }

    private fun parseLibraryDocuments(docs: List<DocumentSnapshot>): List<LibraryItem> {
        val byCanonicalKey = linkedMapOf<String, Pair<Boolean, LibraryItem>>()
        for (doc in docs) {
            val item = parseLibraryDoc(doc) ?: continue
            val key = item.canonicalKey
            val isCanonicalDoc = doc.id == key
            val existing = byCanonicalKey[key]
            if (existing == null || (isCanonicalDoc && !existing.first) ||
                (isCanonicalDoc == existing.first && item.addedAt >= existing.second.addedAt)
            ) {
                byCanonicalKey[key] = isCanonicalDoc to item
            }
        }
        return byCanonicalKey.values.map { it.second }
    }

    private suspend fun deleteMatchingLegacyNumericDocIfPresent(
        userId: String,
        mediaId: Int,
        isMovie: Boolean
    ) {
        runCatching {
            val legacyRef = firestore.collection("users").document(userId)
                .collection("library").document(mediaId.toString())
            val legacyDoc = legacyRef.get()
            if (legacyDoc.exists) {
                val parsed = parseLibraryDoc(legacyDoc)
                if (parsed != null && parsed.resolvedIsMovie == isMovie) {
                    legacyRef.delete()
                }
            }
        }
    }

    override suspend fun removeMediaFromList(mediaId: Int, isMovie: Boolean): Result<Unit> {
        return try {
            val userId = auth.currentUser?.uid ?: throw Exception("User is not authenticated")
            val canonicalDocId = MediaKey.canonical(mediaId, isMovie)

            firestore.collection("users").document(userId)
                .collection("library").document(canonicalDocId)
                .delete()

            deleteMatchingLegacyNumericDocIfPresent(
                userId = userId,
                mediaId = mediaId,
                isMovie = isMovie
            )

            activeLibraryCache[userId]?.let { cached ->
                val next = cached.filterNot { it.canonicalKey == canonicalDocId }
                activeLibraryCache[userId] = next
                syncDenormalizedCountsIfNeeded(userId, next)
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun clearLocalCacheForUser(userId: String) {
        if (userId.isBlank()) return
        activeLibraryCache.remove(userId)
        lastSyncedCountsByUser.remove(userId)
        pendingSyncedCountsByUser.remove(userId)
        sharedLibraryFlows.remove(userId)
    }
}
