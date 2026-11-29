package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RepositoryDao {
    @Query("SELECT * FROM repositories ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<RepositoryEntity>>

    @Query("SELECT * FROM repositories ORDER BY updatedAt DESC")
    suspend fun getAllOnce(): List<RepositoryEntity>

    @Query("SELECT * FROM repositories WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): RepositoryEntity?

    @Query("SELECT * FROM repositories WHERE owner = :owner AND name = :name LIMIT 1")
    suspend fun getByFullName(owner: String, name: String): RepositoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(repo: RepositoryEntity): Long

    @Update
    suspend fun update(repo: RepositoryEntity)

    @Query("DELETE FROM repositories WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface BuildRunDao {
    @Query("SELECT * FROM build_runs ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<BuildRunEntity>>

    @Query("SELECT * FROM build_runs WHERE repoId = :repoId ORDER BY createdAtMillis DESC")
    fun observeForRepo(repoId: Long): Flow<List<BuildRunEntity>>

    @Query("SELECT * FROM build_runs WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<BuildRunEntity?>

    @Query("SELECT * FROM build_runs WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): BuildRunEntity?

    @Query("SELECT * FROM build_runs WHERE githubRunId = :githubRunId LIMIT 1")
    suspend fun getByGithubRunId(githubRunId: Long): BuildRunEntity?

    @Query("SELECT * FROM build_runs WHERE repoId = :repoId AND commitSha = :commitSha ORDER BY createdAtMillis DESC LIMIT 1")
    suspend fun getByRepoAndCommit(repoId: Long, commitSha: String): BuildRunEntity?

    @Query("SELECT * FROM build_runs WHERE status IN ('QUEUED', 'RUNNING', 'UPLOADING_ARTIFACT')")
    suspend fun getActiveRuns(): List<BuildRunEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(run: BuildRunEntity): Long

    @Update
    suspend fun update(run: BuildRunEntity)

    @Query("DELETE FROM build_runs WHERE repoId = :repoId")
    suspend fun deleteForRepo(repoId: Long)
}

@Dao
interface ApkFileDao {
    @Query("SELECT * FROM apk_files ORDER BY downloadedAtMillis DESC")
    fun observeAll(): Flow<List<ApkFileEntity>>

    @Query("SELECT * FROM apk_files WHERE buildRunId = :buildRunId ORDER BY fileName ASC")
    fun observeForBuildRun(buildRunId: Long): Flow<List<ApkFileEntity>>

    @Query("SELECT * FROM apk_files WHERE repoId = :repoId ORDER BY downloadedAtMillis DESC")
    fun observeForRepo(repoId: Long): Flow<List<ApkFileEntity>>

    @Query("SELECT * FROM apk_files WHERE buildRunId = :buildRunId")
    suspend fun getForBuildRunOnce(buildRunId: Long): List<ApkFileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(apks: List<ApkFileEntity>)

    @Query("DELETE FROM apk_files WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM apk_files WHERE buildRunId = :buildRunId")
    suspend fun deleteForBuildRun(buildRunId: Long)
}
