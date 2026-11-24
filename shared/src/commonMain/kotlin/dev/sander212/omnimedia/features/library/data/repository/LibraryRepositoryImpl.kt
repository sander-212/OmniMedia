package dev.sander212.omnimedia.features.library.data.repository

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.DocumentSnapshot
import dev.gitlive.firebase.firestore.firestore
import dev.sander212.omnimedia.features.library.domain.model.LibraryItem
import dev.sander212.omnimedia.features.library.domain.repository.LibraryRepository
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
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

    private val sharedLibraryFlows = mutableMapOf<String, Flow<List<LibraryItem>>>()
    private val activeLibraryCache = mutableMapOf<String, List<LibraryItem>>()
    private val lastSyncedCountsByUser = mutableMapOf<String, Triple<Int, Int, Int>>()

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

            firestore.collection("users").document(userId)
                .collection("library").document(item.id.toString())
                .set(libraryItem)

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
                val next = cached.filterNot { it.mediaId == item.id } + updatedDomain
                activeLibraryCache[userId] = next
                syncDenormalizedCountsIfNeeded(userId, next)
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun addMediaBatchToList(items: List<Pair<MediaPreview, LibraryListType>>): Result<Int> {
        if (items.isEmpty()) return Result.success(0)
        return try {
            val userId = auth.currentUser?.uid ?: throw Exception("User is not authenticated")
            val baseNow = Clock.System.now().toEpochMilliseconds()
            val deduplicated = linkedMapOf<Int, Pair<MediaPreview, LibraryListType>>()
            items.forEach { pair -> deduplicated[pair.first.id] = pair }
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
                    batch.set(libraryCollection.document(item.id.toString()), dto)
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

            val currentCached = activeLibraryCache[userId] ?: getLibraryItemsSnapshot()
            val addedIds = addedDomainItems.map { it.mediaId }.toSet()
            val merged = currentCached.filterNot { it.mediaId in addedIds } + addedDomainItems
            activeLibraryCache[userId] = merged
            syncDenormalizedCountsIfNeeded(userId, merged)

            Result.success(uniqueList.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getLibraryItemsSnapshot(): List<LibraryItem> {
        val userId = auth.currentUser?.uid ?: return emptyList()
        activeLibraryCache[userId]?.let { return it }
        return runCatching {
            val snapshot = firestore.collection("users")
                .document(userId)
                .collection("library")
                .get()
            val parsed = snapshot.documents.mapNotNull { parseLibraryDoc(it) }
            activeLibraryCache[userId] = parsed
            parsed
        }.getOrElse { emptyList() }
    }

    override fun getLibraryItemsFlow(): Flow<List<LibraryItem>> {
        val userId = auth.currentUser?.uid ?: return flowOf(emptyList())
        return getUserLibraryItemsFlow(userId)
    }

    override fun getUserLibraryItemsFlow(userId: String): Flow<List<LibraryItem>> {
        if (userId.isBlank()) return flowOf(emptyList())

        return sharedLibraryFlows.getOrPut(userId) {
            firestore.collection("users").document(userId).collection("library")
                .snapshots()
                .map { querySnapshot ->
                    querySnapshot.documents.mapNotNull { doc ->
                        parseLibraryDoc(doc)
                    }
                }
                .onEach { items ->
                    activeLibraryCache[userId] = items
                    if (auth.currentUser?.uid == userId) {
                        syncDenormalizedCountsIfNeeded(userId, items)
                    }
                }
                .catch {
                    emit(emptyList())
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
        }
    }

    override suspend fun getMediaListType(mediaId: Int): Result<LibraryListType?> {
        return try {
            val userId = auth.currentUser?.uid ?: throw Exception("User is not authenticated")

            activeLibraryCache[userId]?.let { cachedItems ->
                return Result.success(cachedItems.firstOrNull { it.mediaId == mediaId }?.listType)
            }

            val document = firestore.collection("users").document(userId)
                .collection("library").document(mediaId.toString())
                .get()

            if (document.exists) {
                val parsed = parseLibraryDoc(document)
                Result.success(parsed?.listType)
            } else {
                Result.success(null)
            }
        } catch (e: Exception) {
            Result.success(null)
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
        if (lastSyncedCountsByUser[userId] == counts) return
        lastSyncedCountsByUser[userId] = counts

        scope.launch {
            runCatching {
                firestore.collection("users")
                    .document(userId)
                    .set(
                        mapOf(
                            "moviesCount" to movies,
                            "seriesCount" to series,
                            "animeCount" to anime
                        ),
                        merge = true
                    )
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

    override suspend fun removeMediaFromList(mediaId: Int): Result<Unit> {
        return try {
            val userId = auth.currentUser?.uid ?: throw Exception("User is not authenticated")

            firestore.collection("users").document(userId)
                .collection("library").document(mediaId.toString())
                .delete()

            activeLibraryCache[userId]?.let { cached ->
                val next = cached.filterNot { it.mediaId == mediaId }
                activeLibraryCache[userId] = next
                syncDenormalizedCountsIfNeeded(userId, next)
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun clearLocalCacheForUser(userId: String) {
        if (userId.isBlank()) return
        activeLibraryCache.remove(userId)
        lastSyncedCountsByUser.remove(userId)
        sharedLibraryFlows.remove(userId)
    }
}
