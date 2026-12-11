package dev.sander212.omnimedia.features.library.domain.repository

import dev.sander212.omnimedia.features.library.domain.model.LibraryItem
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import kotlinx.coroutines.flow.Flow

interface LibraryRepository {
    suspend fun addMediaToList(item: MediaPreview, listType: LibraryListType): Result<Unit>
    suspend fun addMediaBatchToList(items: List<Pair<MediaPreview, LibraryListType>>): Result<Int>
    suspend fun getMediaListType(mediaId: Int, isMovie: Boolean): Result<LibraryListType?>
    suspend fun getLibraryItemsSnapshot(): List<LibraryItem>
    fun getLibraryItemsFlow(): Flow<List<LibraryItem>>
    fun getUserLibraryItemsFlow(userId: String): Flow<List<LibraryItem>>
    suspend fun removeMediaFromList(mediaId: Int, isMovie: Boolean): Result<Unit>
    fun clearLocalCacheForUser(userId: String)
}
