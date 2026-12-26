package com.carrycheck.app.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.carrycheck.app.data.model.ItemCategory
import com.carrycheck.app.data.model.OutingStage
import com.carrycheck.app.data.model.OutingType
import com.carrycheck.app.data.model.ReturnStatus
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "library_items",
    indices = [Index(value = ["normalizedName"], unique = true)]
)
data class LibraryItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val normalizedName: String,
    val category: String = ItemCategory.OTHER.name,
    val defaultBagId: Long? = null,
    val defaultQuantity: Int = 1,
    val perDayQuantity: Double = 0.0,
    val weightGrams: Int = 0,
    val isConsumable: Boolean = false,
    val isEssential: Boolean = false,
    val isValuable: Boolean = false,
    val note: String = "",
    val photoPath: String? = null,
    val usageCount: Int = 0,
    val missCount: Int = 0,
    val lastUsedAt: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "bags")
data class BagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val iconKey: String = "backpack",
    val emptyWeightGrams: Int = 0,
    val maxWeightGrams: Int = 0,
    val sortOrder: Int = 0
)

@Serializable
@Entity(tableName = "outings")
data class OutingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val type: String = OutingType.DAILY.name,
    val stage: String = OutingStage.PACKING.name,
    val destination: String = "",
    val days: Int = 1,
    val isPrimary: Boolean = false,
    val departAtMillis: Long? = null,
    val returnAtMillis: Long? = null,
    val departedActualMillis: Long? = null,
    val returnedActualMillis: Long? = null,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "outing_items",
    foreignKeys = [
        ForeignKey(
            entity = OutingEntity::class,
            parentColumns = ["id"],
            childColumns = ["outingId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["outingId"]), Index(value = ["libraryItemId"])]
)
data class OutingItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val outingId: Long,
    val libraryItemId: Long? = null,
    val name: String,
    val category: String = ItemCategory.OTHER.name,
    val bagId: Long? = null,
    val quantity: Int = 1,
    val weightGrams: Int = 0,
    val isConsumable: Boolean = false,
    val isEssential: Boolean = false,
    val isValuable: Boolean = false,
    val packedOut: Boolean = false,
    val returnStatus: String = ReturnStatus.PENDING.name,
    val issueLocation: String = "",
    val issueResolved: Boolean = false,
    val note: String = "",
    val photoPath: String? = null,
    val sortOrder: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "safety_checks",
    foreignKeys = [
        ForeignKey(
            entity = OutingEntity::class,
            parentColumns = ["id"],
            childColumns = ["outingId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["outingId"])]
)
data class SafetyCheckEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val outingId: Long,
    val phase: String,
    val title: String,
    val checked: Boolean = false,
    val sortOrder: Int = 0
)

@Serializable
@Entity(tableName = "templates")
data class TemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val iconKey: String = "daily",
    val description: String = "",
    val outingType: String = OutingType.DAILY.name,
    val isBuiltIn: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "template_items",
    foreignKeys = [
        ForeignKey(
            entity = TemplateEntity::class,
            parentColumns = ["id"],
            childColumns = ["templateId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["templateId"])]
)
data class TemplateItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val templateId: Long,
    val itemName: String,
    val category: String = ItemCategory.OTHER.name,
    val defaultBagName: String? = null,
    val baseQuantity: Int = 1,
    val perDayQuantity: Double = 0.0,
    val weightGrams: Int = 0,
    val isConsumable: Boolean = false,
    val isEssential: Boolean = false,
    val isValuable: Boolean = false
)

@Serializable
@Entity(tableName = "safety_presets")
data class SafetyPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val phase: String,
    val title: String,
    val enabledByDefault: Boolean = true,
    val sortOrder: Int = 0
)
