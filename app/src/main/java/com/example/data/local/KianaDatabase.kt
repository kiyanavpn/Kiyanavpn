package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.withTransaction
import com.example.data.model.ProxyProfileEntity
import com.example.data.model.RoutingRuleEntity
import com.example.data.model.SubscriptionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProxyProfileDao {
    @Query("SELECT * FROM proxy_profiles ORDER BY isFavorite DESC, createdAt DESC")
    fun observeAll(): Flow<List<ProxyProfileEntity>>

    @Query("SELECT * FROM proxy_profiles ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<ProxyProfileEntity>

    @Query("SELECT * FROM proxy_profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProxyProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: ProxyProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(profiles: List<ProxyProfileEntity>)

    @Update
    suspend fun update(profile: ProxyProfileEntity)

    @Query("UPDATE proxy_profiles SET latencyMs = :latencyMs, lastPingMethod = :method, lastTestedAt = :testedAt WHERE id = :id")
    suspend fun updateLatency(id: String, latencyMs: Int?, method: String, testedAt: Long)

    @Query("UPDATE proxy_profiles SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    @Query("DELETE FROM proxy_profiles WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM proxy_profiles WHERE subscriptionId = :subscriptionId")
    suspend fun deleteBySubscriptionId(subscriptionId: String)

    @Query("DELETE FROM proxy_profiles")
    suspend fun deleteAll()
}

@Dao
interface SubscriptionDao {
    @Query("SELECT * FROM subscriptions ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SubscriptionEntity>>

    @Query("SELECT * FROM subscriptions")
    suspend fun getAllOnce(): List<SubscriptionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(subscription: SubscriptionEntity)

    @Delete
    suspend fun delete(subscription: SubscriptionEntity)

    @Query("DELETE FROM subscriptions WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface RoutingRuleDao {
    @Query("SELECT * FROM routing_rules ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<RoutingRuleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: RoutingRuleEntity)

    @Query("UPDATE routing_rules SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean)

    @Query("DELETE FROM routing_rules WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(
    entities = [
        ProxyProfileEntity::class,
        SubscriptionEntity::class,
        RoutingRuleEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class KianaDatabase : RoomDatabase() {
    abstract fun profileDao(): ProxyProfileDao
    abstract fun subscriptionDao(): SubscriptionDao
    abstract fun routingRuleDao(): RoutingRuleDao

    suspend fun replaceSubscriptionData(
        subscriptionId: String,
        profiles: List<ProxyProfileEntity>,
        subscription: SubscriptionEntity
    ) = withTransaction {
        profileDao().deleteBySubscriptionId(subscriptionId)
        profileDao().upsertAll(profiles)
        subscriptionDao().upsert(subscription)
    }

    companion object {
        @Volatile
        private var INSTANCE: KianaDatabase? = null

        fun getInstance(context: Context): KianaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KianaDatabase::class.java,
                    "kiana_vpn.db"
                ).fallbackToDestructiveMigration(true).build().also { INSTANCE = it }
            }
        }
    }
}
