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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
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
    val addedAt: Long
)

class LibraryRepositoryImpl : LibraryRepository {
    private val firestore = Firebase.firestore
    private val auth = Firebase.auth

    override suspend fun addMediaToList(item: MediaPreview, listType: LibraryListType): Result<Unit> {
        return try {
            val userId = auth.currentUser?.uid ?: throw Exception("User is not authenticated")

            val libraryItem = LibraryItemDto(
                mediaId = item.id,
                title = item.title,
                posterUrl = item.posterUrl,
                rating = item.rating,
                mediaType = item.mediaType.name,
                listType = listType.name,
                addedAt = Clock.System.now().toEpochMilliseconds()
            )

            firestore.collection("users").document(userId)
                .collection("library").document(item.id.toString())
                .set(libraryItem)

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun getLibraryItemsFlow(): Flow<List<LibraryItem>> {
        val userId = auth.currentUser?.uid ?: return flowOf(emptyList())
        return getUserLibraryItemsFlow(userId)
    }

    override fun getUserLibraryItemsFlow(userId: String): Flow<List<LibraryItem>> {
        if (userId.isBlank()) return flowOf(emptyList())

        return firestore.collection("users").document(userId).collection("library")
            .snapshots()
            .map { querySnapshot ->
                querySnapshot.documents.mapNotNull { doc ->
                    parseLibraryDoc(doc)
                }
            }
            .catch {
                emit(emptyList())
            }
    }

    override suspend fun getMediaListType(mediaId: Int): Result<LibraryListType?> {
        return try {
            val userId = auth.currentUser?.uid ?: throw Exception("User is not authenticated")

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
                addedAt = dto.addedAt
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

        return LibraryItem(
            mediaId = mediaId,
            title = title,
            posterUrl = posterUrl,
            rating = rating,
            mediaType = mediaType,
            listType = listType,
            addedAt = addedAt
        )
    }

    override suspend fun removeMediaFromList(mediaId: Int): Result<Unit> {
        return try {
            val userId = auth.currentUser?.uid ?: throw Exception("User is not authenticated")

            firestore.collection("users").document(userId)
                .collection("library").document(mediaId.toString())
                .delete()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
