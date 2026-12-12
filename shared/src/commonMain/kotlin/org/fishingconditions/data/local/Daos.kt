package org.fishingconditions.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SpotDao {
    @Query("SELECT * FROM spots ORDER BY isFavorite DESC, sortOrder ASC, name ASC")
    fun observeAll(): Flow<List<SpotEntity>>

    @Query("SELECT * FROM spots WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<SpotEntity?>

    @Query("SELECT * FROM spots ORDER BY isFavorite DESC, sortOrder ASC, name ASC")
    suspend fun getAll(): List<SpotEntity>

    @Query("SELECT * FROM spots WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SpotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(spot: SpotEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(spots: List<SpotEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissing(spots: List<SpotEntity>)

    @Query("UPDATE spots SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: String, isFavorite: Boolean)

    @Query("DELETE FROM spots WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT COUNT(*) FROM spots")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM spots WHERE isFavorite = 1")
    suspend fun favoriteCount(): Int
}

@Dao
interface ConditionCacheDao {
    @Query("SELECT * FROM cached_conditions")
    fun observeAll(): Flow<List<CachedConditionEntity>>

    @Query("SELECT * FROM cached_conditions WHERE spotId = :spotId LIMIT 1")
    fun observeBySpotId(spotId: String): Flow<CachedConditionEntity?>

    @Query("SELECT * FROM cached_conditions WHERE spotId = :spotId LIMIT 1")
    suspend fun getBySpotId(spotId: String): CachedConditionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(cache: CachedConditionEntity)

    @Query("DELETE FROM cached_conditions WHERE spotId = :spotId")
    suspend fun deleteBySpotId(spotId: String)
}

@Dao
interface PreferencesDao {
    @Query("SELECT * FROM user_preferences WHERE id = 1 LIMIT 1")
    fun observe(): Flow<UserPreferencesEntity?>

    @Query("SELECT * FROM user_preferences WHERE id = 1 LIMIT 1")
    suspend fun get(): UserPreferencesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(prefs: UserPreferencesEntity)
}

@Dao
interface AlertDispatchDao {
    @Query("SELECT alertKey FROM alert_dispatch_log WHERE dispatchedAtEpochMs >= :sinceEpochMs")
    suspend fun getDispatchedKeysSince(sinceEpochMs: Long): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<AlertDispatchEntity>)

    @Query("DELETE FROM alert_dispatch_log WHERE dispatchedAtEpochMs < :cutoffEpochMs")
    suspend fun pruneOlderThan(cutoffEpochMs: Long)
}
