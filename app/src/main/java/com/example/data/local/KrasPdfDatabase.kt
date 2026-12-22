package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val displayName: String,
    val localPath: String,
    val folderName: String = "General",
    val pageCount: Int = 0,
    val fileSizeBytes: Long = 0L,
    val lastModified: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long = 0L,
    val lastReadPage: Int = 0,
    val isFavorite: Boolean = false,
    val isPasswordProtected: Boolean = false,
    val thumbnailPath: String? = null
)

@Entity(
    tableName = "bookmarks",
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["documentId"])]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val documentId: Long,
    val documentName: String,
    val pageIndex: Int,
    val label: String,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "folders",
    indices = [Index(value = ["name"], unique = true)]
)
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents ORDER BY CASE WHEN lastOpenedAt > 0 THEN lastOpenedAt ELSE lastModified END DESC")
    fun observeAllDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE isFavorite = 1 ORDER BY lastModified DESC")
    fun observeFavoriteDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DocumentEntity?

    @Query("SELECT * FROM documents WHERE localPath = :path LIMIT 1")
    suspend fun getByPath(path: String): DocumentEntity?

    @Query("SELECT * FROM documents WHERE displayName = :displayName AND fileSizeBytes = :sizeBytes LIMIT 1")
    suspend fun getByNameAndSize(displayName: String, sizeBytes: Long): DocumentEntity?

    @Query("SELECT COUNT(*) FROM documents")
    suspend fun getCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(document: DocumentEntity): Long

    @Update
    suspend fun update(document: DocumentEntity)

    @Query("UPDATE documents SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun updateFavorite(id: Long, isFavorite: Boolean)

    @Query("UPDATE documents SET lastReadPage = :pageIndex, lastOpenedAt = :openedAt WHERE id = :id")
    suspend fun updateReadingProgress(id: Long, pageIndex: Int, openedAt: Long)

    @Query("UPDATE documents SET displayName = :newName, localPath = :newPath, lastModified = :modified WHERE id = :id")
    suspend fun updateRename(id: Long, newName: String, newPath: String, modified: Long)

    @Query("UPDATE documents SET folderName = :folderName WHERE id = :id")
    suspend fun updateFolder(id: Long, folderName: String)

    @Query("UPDATE documents SET thumbnailPath = :thumbnailPath WHERE id = :id")
    suspend fun updateThumbnail(id: Long, thumbnailPath: String?)

    @Query("UPDATE documents SET thumbnailPath = NULL")
    suspend fun clearAllThumbnails()

    @Query("UPDATE documents SET folderName = :targetFolder WHERE folderName = :sourceFolder")
    suspend fun moveDocumentsBetweenFolders(sourceFolder: String, targetFolder: String)

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun observeAllBookmarks(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE documentId = :documentId ORDER BY pageIndex ASC")
    fun observeBookmarksForDocument(documentId: Long): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bookmark: BookmarkEntity): Long

    @Query("UPDATE bookmarks SET documentName = :newName WHERE documentId = :documentId")
    suspend fun updateDocumentName(documentId: Long, newName: String)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY name ASC")
    fun observeAllFolders(): Flow<List<FolderEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(folder: FolderEntity): Long

    @Query("DELETE FROM folders WHERE name = :name")
    suspend fun deleteByName(name: String)
}

@Database(
    entities = [DocumentEntity::class, BookmarkEntity::class, FolderEntity::class],
    version = 1,
    exportSchema = false
)
abstract class KrasPdfDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun folderDao(): FolderDao

    companion object {
        fun create(context: Context): KrasPdfDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                KrasPdfDatabase::class.java,
                "kras_pdf.db"
            ).build()
        }
    }
}
