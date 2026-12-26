package com.carrycheck.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CarryCheckDao {
    // --- Library Items ---
    @Query("SELECT * FROM library_items ORDER BY usageCount DESC, lastUsedAt DESC, name ASC")
    fun observeLibraryItems(): Flow<List<LibraryItemEntity>>

    @Query("SELECT * FROM library_items ORDER BY usageCount DESC, lastUsedAt DESC, name ASC")
    suspend fun getAllLibraryItems(): List<LibraryItemEntity>

    @Query("SELECT * FROM library_items WHERE normalizedName = :normalizedName LIMIT 1")
    suspend fun findLibraryItemByNormalizedName(normalizedName: String): LibraryItemEntity?

    @Query("SELECT * FROM library_items WHERE id = :id LIMIT 1")
    suspend fun getLibraryItemById(id: Long): LibraryItemEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLibraryItem(item: LibraryItemEntity): Long

    @Update
    suspend fun updateLibraryItem(item: LibraryItemEntity)

    @Delete
    suspend fun deleteLibraryItem(item: LibraryItemEntity)

    // --- Bags ---
    @Query("SELECT * FROM bags ORDER BY sortOrder ASC, id ASC")
    fun observeBags(): Flow<List<BagEntity>>

    @Query("SELECT * FROM bags ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllBags(): List<BagEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBag(bag: BagEntity): Long

    @Update
    suspend fun updateBag(bag: BagEntity)

    @Delete
    suspend fun deleteBag(bag: BagEntity)

    // --- Outings (NEVER use REPLACE due to CASCADE!) ---
    @Query("SELECT * FROM outings ORDER BY isPrimary DESC, updatedAt DESC")
    fun observeOutings(): Flow<List<OutingEntity>>

    @Query("SELECT * FROM outings ORDER BY isPrimary DESC, updatedAt DESC")
    suspend fun getAllOutings(): List<OutingEntity>

    @Query("SELECT * FROM outings WHERE id = :id LIMIT 1")
    suspend fun getOutingById(id: Long): OutingEntity?

    @Query("SELECT * FROM outings WHERE isPrimary = 1 AND stage != 'ARCHIVED' LIMIT 1")
    suspend fun getPrimaryActiveOuting(): OutingEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOuting(outing: OutingEntity): Long

    @Upsert
    suspend fun upsertOuting(outing: OutingEntity): Long

    @Update
    suspend fun updateOuting(outing: OutingEntity)

    @Query("UPDATE outings SET isPrimary = 0")
    suspend fun clearAllPrimaryOutings()

    @Query("UPDATE outings SET isPrimary = 1, updatedAt = :now WHERE id = :outingId")
    suspend fun markOutingPrimary(outingId: Long, now: Long)

    @Transaction
    suspend fun setPrimaryOuting(outingId: Long, now: Long = System.currentTimeMillis()) {
        clearAllPrimaryOutings()
        markOutingPrimary(outingId, now)
    }

    @Delete
    suspend fun deleteOuting(outing: OutingEntity)

    // --- Outing Items ---
    @Query("SELECT * FROM outing_items WHERE outingId = :outingId ORDER BY sortOrder ASC, id ASC")
    fun observeOutingItems(outingId: Long): Flow<List<OutingItemEntity>>

    @Query("SELECT * FROM outing_items ORDER BY outingId DESC, sortOrder ASC, id ASC")
    fun observeAllOutingItems(): Flow<List<OutingItemEntity>>

    @Query("SELECT * FROM outing_items WHERE outingId = :outingId ORDER BY sortOrder ASC, id ASC")
    suspend fun getOutingItems(outingId: Long): List<OutingItemEntity>

    @Query("SELECT * FROM outing_items ORDER BY id ASC")
    suspend fun getAllOutingItems(): List<OutingItemEntity>

    @Query("SELECT * FROM outing_items WHERE id = :id LIMIT 1")
    suspend fun getOutingItemById(id: Long): OutingItemEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOutingItem(item: OutingItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOutingItems(items: List<OutingItemEntity>): List<Long>

    @Update
    suspend fun updateOutingItem(item: OutingItemEntity)

    @Delete
    suspend fun deleteOutingItem(item: OutingItemEntity)

    // --- Safety Checks ---
    @Query("SELECT * FROM safety_checks WHERE outingId = :outingId ORDER BY phase ASC, sortOrder ASC, id ASC")
    fun observeSafetyChecks(outingId: Long): Flow<List<SafetyCheckEntity>>

    @Query("SELECT * FROM safety_checks ORDER BY id ASC")
    suspend fun getAllSafetyChecks(): List<SafetyCheckEntity>

    @Query("SELECT * FROM safety_checks WHERE outingId = :outingId ORDER BY phase ASC, sortOrder ASC, id ASC")
    suspend fun getSafetyChecks(outingId: Long): List<SafetyCheckEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSafetyChecks(checks: List<SafetyCheckEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSafetyCheck(check: SafetyCheckEntity): Long

    @Update
    suspend fun updateSafetyCheck(check: SafetyCheckEntity)

    @Delete
    suspend fun deleteSafetyCheck(check: SafetyCheckEntity)

    // --- Templates ---
    @Query("SELECT * FROM templates ORDER BY isBuiltIn DESC, createdAt ASC")
    fun observeTemplates(): Flow<List<TemplateEntity>>

    @Query("SELECT * FROM templates ORDER BY id ASC")
    suspend fun getAllTemplates(): List<TemplateEntity>

    @Query("SELECT * FROM template_items ORDER BY id ASC")
    fun observeAllTemplateItems(): Flow<List<TemplateItemEntity>>

    @Query("SELECT * FROM template_items ORDER BY id ASC")
    suspend fun getAllTemplateItems(): List<TemplateItemEntity>

    @Query("SELECT * FROM template_items WHERE templateId = :templateId ORDER BY id ASC")
    suspend fun getTemplateItems(templateId: Long): List<TemplateItemEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTemplate(template: TemplateEntity): Long

    @Update
    suspend fun updateTemplate(template: TemplateEntity)

    @Delete
    suspend fun deleteTemplate(template: TemplateEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTemplateItems(items: List<TemplateItemEntity>)

    @Query("DELETE FROM template_items WHERE templateId = :templateId")
    suspend fun deleteTemplateItemsByTemplate(templateId: Long)

    // --- Safety Presets ---
    @Query("SELECT * FROM safety_presets ORDER BY phase ASC, sortOrder ASC, id ASC")
    fun observeSafetyPresets(): Flow<List<SafetyPresetEntity>>

    @Query("SELECT * FROM safety_presets ORDER BY phase ASC, sortOrder ASC, id ASC")
    suspend fun getAllSafetyPresets(): List<SafetyPresetEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSafetyPreset(preset: SafetyPresetEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSafetyPresets(presets: List<SafetyPresetEntity>)

    @Update
    suspend fun updateSafetyPreset(preset: SafetyPresetEntity)

    @Delete
    suspend fun deleteSafetyPreset(preset: SafetyPresetEntity)

    // --- Full Restore ---
    @Query("DELETE FROM safety_checks")
    suspend fun clearSafetyChecks()

    @Query("DELETE FROM outing_items")
    suspend fun clearOutingItems()

    @Query("DELETE FROM outings")
    suspend fun clearOutings()

    @Query("DELETE FROM template_items")
    suspend fun clearTemplateItems()

    @Query("DELETE FROM templates")
    suspend fun clearTemplates()

    @Query("DELETE FROM library_items")
    suspend fun clearLibraryItems()

    @Query("DELETE FROM bags")
    suspend fun clearBags()

    @Query("DELETE FROM safety_presets")
    suspend fun clearSafetyPresets()
}
