package com.carrycheck.app.data.repo

import android.content.Context
import com.carrycheck.app.data.db.BagEntity
import com.carrycheck.app.data.db.CarryCheckDao
import com.carrycheck.app.data.db.CarryCheckDatabase
import com.carrycheck.app.data.db.LibraryItemEntity
import com.carrycheck.app.data.db.OutingEntity
import com.carrycheck.app.data.db.OutingItemEntity
import com.carrycheck.app.data.db.SafetyCheckEntity
import com.carrycheck.app.data.db.SafetyPresetEntity
import com.carrycheck.app.data.db.SeedData
import com.carrycheck.app.data.db.TemplateEntity
import com.carrycheck.app.data.db.TemplateItemEntity
import com.carrycheck.app.data.model.ItemCategory
import com.carrycheck.app.data.model.OutingStage
import com.carrycheck.app.data.model.OutingType
import com.carrycheck.app.data.model.ReturnStatus
import com.carrycheck.app.data.model.SafetyCheckPhase
import com.carrycheck.app.domain.BatchInputParser
import com.carrycheck.app.domain.ItemNameNormalizer
import com.carrycheck.app.domain.SuggestedPackItem
import com.carrycheck.app.domain.TemplateMerger
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class FullBackupPayload(
    val schemaVersion: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val bags: List<BagEntity> = emptyList(),
    val libraryItems: List<LibraryItemEntity> = emptyList(),
    val outings: List<OutingEntity> = emptyList(),
    val outingItems: List<OutingItemEntity> = emptyList(),
    val safetyChecks: List<SafetyCheckEntity> = emptyList(),
    val templates: List<TemplateEntity> = emptyList(),
    val templateItems: List<TemplateItemEntity> = emptyList(),
    val safetyPresets: List<SafetyPresetEntity> = emptyList()
)

class CarryCheckRepository(
    private val context: Context,
    private val db: CarryCheckDatabase
) {
    private val dao: CarryCheckDao = db.dao()
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val outingsFlow: Flow<List<OutingEntity>> = dao.observeOutings()
    val allOutingItemsFlow: Flow<List<OutingItemEntity>> = dao.observeAllOutingItems()
    val libraryItemsFlow: Flow<List<LibraryItemEntity>> = dao.observeLibraryItems()
    val bagsFlow: Flow<List<BagEntity>> = dao.observeBags()
    val templatesFlow: Flow<List<TemplateEntity>> = dao.observeTemplates()
    val templateItemsFlow: Flow<List<TemplateItemEntity>> = dao.observeAllTemplateItems()
    val safetyPresetsFlow: Flow<List<SafetyPresetEntity>> = dao.observeSafetyPresets()

    fun observeOutingItems(outingId: Long): Flow<List<OutingItemEntity>> = dao.observeOutingItems(outingId)
    fun observeSafetyChecks(outingId: Long): Flow<List<SafetyCheckEntity>> = dao.observeSafetyChecks(outingId)

    suspend fun ensureInitialized() {
        SeedData.ensureSeeded(dao)
        if (dao.getAllOutings().isEmpty()) {
            // Create a welcoming ready-to-use first daily outing
            val templates = dao.getAllTemplates()
            val dailyTpl = templates.firstOrNull { it.name == "日常极简出门" }
            createOuting(
                title = "今日日常出门",
                type = OutingType.DAILY,
                destination = "",
                days = 1,
                templateIds = listOfNotNull(dailyTpl?.id),
                setAsPrimary = true,
                departAtMillis = null,
                returnAtMillis = null
            )
        }
    }

    suspend fun getPrimaryActiveOuting(): OutingEntity? = dao.getPrimaryActiveOuting()
    suspend fun getOutingById(id: Long): OutingEntity? = dao.getOutingById(id)
    suspend fun getOutingItems(outingId: Long): List<OutingItemEntity> = dao.getOutingItems(outingId)
    suspend fun getSafetyChecks(outingId: Long): List<SafetyCheckEntity> = dao.getSafetyChecks(outingId)
    suspend fun getAllBags(): List<BagEntity> = dao.getAllBags()

    suspend fun createOuting(
        title: String,
        type: OutingType,
        destination: String,
        days: Int,
        templateIds: List<Long>,
        setAsPrimary: Boolean,
        departAtMillis: Long?,
        returnAtMillis: Long?,
        note: String = ""
    ): Long {
        val now = System.currentTimeMillis()
        val existingPrimary = dao.getPrimaryActiveOuting()
        val shouldPin = setAsPrimary || existingPrimary == null

        if (shouldPin) {
            dao.clearAllPrimaryOutings()
        }

        val outingId = dao.insertOuting(
            OutingEntity(
                title = title.trim().ifBlank { if (type == OutingType.TRIP) "新旅行出行" else "新日常出门" },
                type = type.name,
                stage = OutingStage.PACKING.name,
                destination = destination.trim(),
                days = days.coerceIn(1, 365),
                isPrimary = shouldPin,
                departAtMillis = departAtMillis,
                returnAtMillis = returnAtMillis,
                note = note.trim(),
                createdAt = now,
                updatedAt = now
            )
        )

        // Attach default safety checks
        val presets = dao.getAllSafetyPresets().filter { it.enabledByDefault }
        if (presets.isNotEmpty()) {
            dao.insertSafetyChecks(
                presets.mapIndexed { idx, preset ->
                    SafetyCheckEntity(
                        outingId = outingId,
                        phase = preset.phase,
                        title = preset.title,
                        checked = false,
                        sortOrder = idx
                    )
                }
            )
        }

        // Merge templates into outing items
        if (templateIds.isNotEmpty()) {
            applyTemplatesToOuting(outingId, templateIds, days)
        }
        return outingId
    }

    suspend fun applyTemplatesToOuting(outingId: Long, templateIds: List<Long>, days: Int) {
        val bagsByName = dao.getAllBags().associateBy { it.name }
        val existingItems = dao.getOutingItems(outingId)
        val existingByNorm = existingItems.associateBy { ItemNameNormalizer.normalize(it.name) }
        val lists = templateIds.map { dao.getTemplateItems(it) }
        val merged = TemplateMerger.merge(lists, days)
        val now = System.currentTimeMillis()
        var nextOrder = (existingItems.maxOfOrNull { it.sortOrder } ?: -1) + 1

        merged.forEach { m ->
            val norm = ItemNameNormalizer.normalize(m.name)
            val lib = upsertOrTouchLibraryItem(
                name = m.name,
                category = m.category,
                defaultBagId = m.defaultBagName?.let { bagsByName[it]?.id },
                weightGrams = m.weightGrams,
                isConsumable = m.isConsumable,
                isEssential = m.isEssential,
                isValuable = m.isValuable
            )
            val exist = existingByNorm[norm]
            if (exist == null) {
                dao.insertOutingItem(
                    OutingItemEntity(
                        outingId = outingId,
                        libraryItemId = lib.id,
                        name = lib.name,
                        category = lib.category,
                        bagId = lib.defaultBagId ?: m.defaultBagName?.let { bagsByName[it]?.id },
                        quantity = m.quantity,
                        weightGrams = if (lib.weightGrams > 0) lib.weightGrams else m.weightGrams,
                        isConsumable = lib.isConsumable || m.isConsumable,
                        isEssential = lib.isEssential || m.isEssential,
                        isValuable = lib.isValuable || m.isValuable,
                        returnStatus = if (lib.isConsumable || m.isConsumable) ReturnStatus.CONSUMED.name else ReturnStatus.PENDING.name,
                        note = lib.note,
                        photoPath = lib.photoPath,
                        sortOrder = nextOrder++,
                        updatedAt = now
                    )
                )
            } else if (m.quantity > exist.quantity) {
                dao.updateOutingItem(exist.copy(quantity = m.quantity, updatedAt = now))
            }
        }
        touchOuting(outingId)
    }

    suspend fun addBatchQuickItems(
        outingId: Long,
        rawInput: String,
        defaultCategory: ItemCategory = ItemCategory.OTHER,
        defaultBagId: Long? = null
    ): Int {
        val parsed = BatchInputParser.parse(rawInput)
        if (parsed.isEmpty()) return 0
        val existingItems = dao.getOutingItems(outingId)
        val existingByNorm = existingItems.associateBy { ItemNameNormalizer.normalize(it.name) }.toMutableMap()
        val now = System.currentTimeMillis()
        var nextOrder = (existingItems.maxOfOrNull { it.sortOrder } ?: -1) + 1
        var addedOrUpdated = 0

        parsed.forEach { p ->
            val norm = ItemNameNormalizer.normalize(p.name)
            val lib = upsertOrTouchLibraryItem(
                name = p.name,
                category = defaultCategory.name,
                defaultBagId = defaultBagId
            )
            val exist = existingByNorm[norm]
            if (exist == null) {
                val entity = OutingItemEntity(
                    outingId = outingId,
                    libraryItemId = lib.id,
                    name = lib.name,
                    category = lib.category,
                    bagId = lib.defaultBagId ?: defaultBagId,
                    quantity = p.quantity.coerceAtLeast(lib.defaultQuantity),
                    weightGrams = lib.weightGrams,
                    isConsumable = lib.isConsumable,
                    isEssential = lib.isEssential,
                    isValuable = lib.isValuable,
                    packedOut = false,
                    returnStatus = if (lib.isConsumable) ReturnStatus.CONSUMED.name else ReturnStatus.PENDING.name,
                    note = lib.note,
                    photoPath = lib.photoPath,
                    sortOrder = nextOrder++,
                    updatedAt = now
                )
                val newId = dao.insertOutingItem(entity)
                existingByNorm[norm] = entity.copy(id = newId)
            } else {
                val updated = exist.copy(
                    quantity = (exist.quantity + p.quantity).coerceIn(1, 99),
                    updatedAt = now
                )
                dao.updateOutingItem(updated)
                existingByNorm[norm] = updated
            }
            addedOrUpdated++
        }
        touchOuting(outingId)
        return addedOrUpdated
    }

    suspend fun addFromLibraryItem(outingId: Long, libItem: LibraryItemEntity): Boolean {
        val existingItems = dao.getOutingItems(outingId)
        val norm = ItemNameNormalizer.normalize(libItem.name)
        val exist = existingItems.firstOrNull { ItemNameNormalizer.normalize(it.name) == norm }
        val now = System.currentTimeMillis()
        dao.updateLibraryItem(libItem.copy(usageCount = libItem.usageCount + 1, lastUsedAt = now))

        if (exist != null) {
            dao.updateOutingItem(exist.copy(quantity = (exist.quantity + 1).coerceIn(1, 99), updatedAt = now))
            touchOuting(outingId)
            return false
        }

        val nextOrder = (existingItems.maxOfOrNull { it.sortOrder } ?: -1) + 1
        dao.insertOutingItem(
            OutingItemEntity(
                outingId = outingId,
                libraryItemId = libItem.id,
                name = libItem.name,
                category = libItem.category,
                bagId = libItem.defaultBagId,
                quantity = libItem.defaultQuantity.coerceAtLeast(1),
                weightGrams = libItem.weightGrams,
                isConsumable = libItem.isConsumable,
                isEssential = libItem.isEssential,
                isValuable = libItem.isValuable,
                packedOut = false,
                returnStatus = if (libItem.isConsumable) ReturnStatus.CONSUMED.name else ReturnStatus.PENDING.name,
                note = libItem.note,
                photoPath = libItem.photoPath,
                sortOrder = nextOrder,
                updatedAt = now
            )
        )
        touchOuting(outingId)
        return true
    }

    suspend fun addSuggestedItems(outingId: Long, suggestions: List<SuggestedPackItem>): Int {
        val existingItems = dao.getOutingItems(outingId)
        val existingByNorm = existingItems.associateBy { ItemNameNormalizer.normalize(it.name) }.toMutableMap()
        val now = System.currentTimeMillis()
        var nextOrder = (existingItems.maxOfOrNull { it.sortOrder } ?: -1) + 1
        var count = 0

        suggestions.forEach { s ->
            val norm = ItemNameNormalizer.normalize(s.name)
            val lib = upsertOrTouchLibraryItem(
                name = s.name,
                category = s.category.name,
                isConsumable = s.isConsumable
            )
            if (existingByNorm[norm] == null) {
                val entity = OutingItemEntity(
                    outingId = outingId,
                    libraryItemId = lib.id,
                    name = lib.name,
                    category = lib.category,
                    bagId = lib.defaultBagId,
                    quantity = s.quantity.coerceIn(1, 99),
                    weightGrams = lib.weightGrams,
                    isConsumable = lib.isConsumable || s.isConsumable,
                    isEssential = lib.isEssential,
                    isValuable = lib.isValuable,
                    returnStatus = if (lib.isConsumable || s.isConsumable) ReturnStatus.CONSUMED.name else ReturnStatus.PENDING.name,
                    note = s.reason,
                    photoPath = lib.photoPath,
                    sortOrder = nextOrder++,
                    updatedAt = now
                )
                val id = dao.insertOutingItem(entity)
                existingByNorm[norm] = entity.copy(id = id)
                count++
            }
        }
        touchOuting(outingId)
        return count
    }

    suspend fun upsertOrTouchLibraryItem(
        name: String,
        category: String = ItemCategory.OTHER.name,
        defaultBagId: Long? = null,
        weightGrams: Int = 0,
        isConsumable: Boolean = false,
        isEssential: Boolean = false,
        isValuable: Boolean = false,
        note: String = "",
        photoPath: String? = null
    ): LibraryItemEntity {
        val cleanName = name.trim()
        val norm = ItemNameNormalizer.normalize(cleanName)
        val now = System.currentTimeMillis()
        val existing = dao.findLibraryItemByNormalizedName(norm)
        if (existing != null) {
            val updated = existing.copy(
                usageCount = existing.usageCount + 1,
                lastUsedAt = now
            )
            dao.updateLibraryItem(updated)
            return updated
        }
        val entity = LibraryItemEntity(
            name = cleanName,
            normalizedName = norm,
            category = category,
            defaultBagId = defaultBagId,
            weightGrams = weightGrams,
            isConsumable = isConsumable,
            isEssential = isEssential,
            isValuable = isValuable,
            note = note,
            photoPath = photoPath,
            usageCount = 1,
            lastUsedAt = now,
            createdAt = now
        )
        val id = dao.insertLibraryItem(entity)
        return if (id > 0) entity.copy(id = id) else dao.findLibraryItemByNormalizedName(norm)!!
    }

    suspend fun togglePackedOut(item: OutingItemEntity) {
        val now = System.currentTimeMillis()
        val nextPacked = !item.packedOut
        val nextReturnStatus = when {
            !nextPacked -> if (item.isConsumable) ReturnStatus.CONSUMED.name else ReturnStatus.PENDING.name
            item.isConsumable -> ReturnStatus.CONSUMED.name
            else -> item.returnStatus
        }
        dao.updateOutingItem(
            item.copy(
                packedOut = nextPacked,
                returnStatus = nextReturnStatus,
                updatedAt = now
            )
        )
        touchOuting(item.outingId)
    }

    suspend fun toggleReturned(item: OutingItemEntity) {
        val now = System.currentTimeMillis()
        val currentStatus = runCatching { ReturnStatus.valueOf(item.returnStatus) }.getOrDefault(ReturnStatus.PENDING)
        val nextPacked = true
        val nextStatus = when {
            item.isConsumable -> {
                if (currentStatus == ReturnStatus.CONSUMED) ReturnStatus.RETURNED else ReturnStatus.CONSUMED
            }
            currentStatus == ReturnStatus.RETURNED -> ReturnStatus.PENDING
            else -> ReturnStatus.RETURNED
        }
        dao.updateOutingItem(
            item.copy(
                packedOut = nextPacked,
                returnStatus = nextStatus.name,
                issueResolved = if (nextStatus == ReturnStatus.RETURNED) true else item.issueResolved,
                updatedAt = now
            )
        )
        touchOuting(item.outingId)
    }

    suspend fun markItemIssue(
        item: OutingItemEntity,
        status: ReturnStatus,
        locationNote: String
    ) {
        val now = System.currentTimeMillis()
        val wasIssue = runCatching { ReturnStatus.valueOf(item.returnStatus).isIssue }.getOrDefault(false)
        dao.updateOutingItem(
            item.copy(
                packedOut = true,
                returnStatus = status.name,
                issueLocation = locationNote.trim(),
                issueResolved = false,
                updatedAt = now
            )
        )
        if (!wasIssue && status.isIssue && item.libraryItemId != null) {
            dao.getLibraryItemById(item.libraryItemId)?.let { lib ->
                dao.updateLibraryItem(lib.copy(missCount = lib.missCount + 1))
            }
        }
        touchOuting(item.outingId)
    }

    suspend fun resolveItemIssue(item: OutingItemEntity, markAsReturned: Boolean = true) {
        val now = System.currentTimeMillis()
        dao.updateOutingItem(
            item.copy(
                returnStatus = if (markAsReturned) ReturnStatus.RETURNED.name else item.returnStatus,
                issueResolved = true,
                updatedAt = now
            )
        )
        touchOuting(item.outingId)
    }

    suspend fun updateOutingItemDetails(item: OutingItemEntity, syncToLibrary: Boolean = true) {
        val now = System.currentTimeMillis()
        val adjustedReturn = if (item.isConsumable && item.returnStatus == ReturnStatus.PENDING.name) {
            ReturnStatus.CONSUMED.name
        } else if (!item.isConsumable && item.returnStatus == ReturnStatus.CONSUMED.name) {
            ReturnStatus.PENDING.name
        } else {
            item.returnStatus
        }
        val finalItem = item.copy(returnStatus = adjustedReturn, updatedAt = now)
        dao.updateOutingItem(finalItem)

        if (syncToLibrary && finalItem.libraryItemId != null) {
            dao.getLibraryItemById(finalItem.libraryItemId)?.let { lib ->
                dao.updateLibraryItem(
                    lib.copy(
                        name = finalItem.name,
                        normalizedName = ItemNameNormalizer.normalize(finalItem.name),
                        category = finalItem.category,
                        defaultBagId = finalItem.bagId,
                        weightGrams = finalItem.weightGrams,
                        isConsumable = finalItem.isConsumable,
                        isEssential = finalItem.isEssential,
                        isValuable = finalItem.isValuable,
                        note = finalItem.note,
                        photoPath = finalItem.photoPath
                    )
                )
            }
        }
        touchOuting(finalItem.outingId)
    }

    suspend fun deleteOutingItem(item: OutingItemEntity) {
        dao.deleteOutingItem(item)
        touchOuting(item.outingId)
    }

    suspend fun markAllPackedOut(outingId: Long, packed: Boolean) {
        val now = System.currentTimeMillis()
        dao.getOutingItems(outingId).forEach { item ->
            val rStatus = if (item.isConsumable) ReturnStatus.CONSUMED.name else item.returnStatus
            dao.updateOutingItem(item.copy(packedOut = packed, returnStatus = rStatus, updatedAt = now))
        }
        touchOuting(outingId)
    }

    suspend fun markAllReturned(outingId: Long) {
        val now = System.currentTimeMillis()
        dao.getOutingItems(outingId).forEach { item ->
            if (item.packedOut && !item.isConsumable && item.returnStatus == ReturnStatus.PENDING.name) {
                dao.updateOutingItem(item.copy(returnStatus = ReturnStatus.RETURNED.name, updatedAt = now))
            }
        }
        touchOuting(outingId)
    }

    suspend fun updateOutingStage(outingId: Long, stage: OutingStage) {
        val outing = dao.getOutingById(outingId) ?: return
        val now = System.currentTimeMillis()
        val updated = outing.copy(
            stage = stage.name,
            departedActualMillis = if (stage == OutingStage.OUTING && outing.departedActualMillis == null) now else outing.departedActualMillis,
            returnedActualMillis = if (stage == OutingStage.ARCHIVED) now else outing.returnedActualMillis,
            isPrimary = if (stage == OutingStage.ARCHIVED) false else outing.isPrimary,
            updatedAt = now
        )
        dao.updateOuting(updated)

        if (stage == OutingStage.ARCHIVED) {
            // Increment missCount for any packed, returnable item left PENDING when archiving
            dao.getOutingItems(outingId).forEach { item ->
                if (item.packedOut && !item.isConsumable && item.returnStatus == ReturnStatus.PENDING.name && item.libraryItemId != null) {
                    dao.getLibraryItemById(item.libraryItemId)?.let { lib ->
                        dao.updateLibraryItem(lib.copy(missCount = lib.missCount + 1))
                    }
                }
            }
            // Promote another active outing to primary if available
            val nextActive = dao.getAllOutings().firstOrNull { it.id != outingId && it.stage != OutingStage.ARCHIVED.name }
            if (nextActive != null && outing.isPrimary) {
                dao.setPrimaryOuting(nextActive.id, now)
            }
        }
    }

    suspend fun updateOutingMetadata(outing: OutingEntity) {
        dao.updateOuting(outing.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun setPrimaryOuting(outingId: Long) {
        dao.setPrimaryOuting(outingId, System.currentTimeMillis())
    }

    suspend fun deleteOuting(outing: OutingEntity) {
        val wasPrimary = outing.isPrimary
        dao.deleteOuting(outing)
        if (wasPrimary) {
            val next = dao.getAllOutings().firstOrNull { it.stage != OutingStage.ARCHIVED.name }
            if (next != null) dao.setPrimaryOuting(next.id, System.currentTimeMillis())
        }
    }

    suspend fun duplicateOuting(sourceOuting: OutingEntity, newTitle: String? = null): Long {
        val now = System.currentTimeMillis()
        dao.clearAllPrimaryOutings()
        val newOutingId = dao.insertOuting(
            OutingEntity(
                title = newTitle?.trim()?.takeIf { it.isNotEmpty() } ?: "${sourceOuting.title}（复刻）",
                type = sourceOuting.type,
                stage = OutingStage.PACKING.name,
                destination = sourceOuting.destination,
                days = sourceOuting.days,
                isPrimary = true,
                note = sourceOuting.note,
                createdAt = now,
                updatedAt = now
            )
        )
        val sourceItems = dao.getOutingItems(sourceOuting.id)
        dao.insertOutingItems(
            sourceItems.mapIndexed { idx, item ->
                item.copy(
                    id = 0L,
                    outingId = newOutingId,
                    packedOut = false,
                    returnStatus = if (item.isConsumable) ReturnStatus.CONSUMED.name else ReturnStatus.PENDING.name,
                    issueLocation = "",
                    issueResolved = false,
                    sortOrder = idx,
                    updatedAt = now
                )
            }
        )
        val sourceChecks = dao.getSafetyChecks(sourceOuting.id)
        dao.insertSafetyChecks(
            sourceChecks.mapIndexed { idx, check ->
                check.copy(id = 0L, outingId = newOutingId, checked = false, sortOrder = idx)
            }
        )
        return newOutingId
    }

    suspend fun saveOutingAsTemplate(outing: OutingEntity, templateName: String, description: String): Long {
        val bagsById = dao.getAllBags().associateBy { it.id }
        val items = dao.getOutingItems(outing.id)
        val templateId = dao.insertTemplate(
            TemplateEntity(
                name = templateName.trim().ifBlank { "${outing.title}模板" },
                iconKey = if (outing.type == OutingType.TRIP.name) "travel" else "daily",
                description = description.trim().ifBlank { "由「${outing.title}」保存，含 ${items.size} 件物品" },
                outingType = outing.type,
                isBuiltIn = false
            )
        )
        dao.insertTemplateItems(
            items.map { item ->
                TemplateItemEntity(
                    templateId = templateId,
                    itemName = item.name,
                    category = item.category,
                    defaultBagName = item.bagId?.let { bagsById[it]?.name },
                    baseQuantity = item.quantity,
                    perDayQuantity = 0.0,
                    weightGrams = item.weightGrams,
                    isConsumable = item.isConsumable,
                    isEssential = item.isEssential,
                    isValuable = item.isValuable
                )
            }
        )
        return templateId
    }

    // --- Safety Checks ---
    suspend fun toggleSafetyCheck(check: SafetyCheckEntity) {
        dao.updateSafetyCheck(check.copy(checked = !check.checked))
    }

    suspend fun addSafetyCheck(outingId: Long, phase: SafetyCheckPhase, title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val existing = dao.getSafetyChecks(outingId).filter { it.phase == phase.name }
        dao.insertSafetyCheck(
            SafetyCheckEntity(
                outingId = outingId,
                phase = phase.name,
                title = clean,
                checked = false,
                sortOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
            )
        )
    }

    suspend fun deleteSafetyCheck(check: SafetyCheckEntity) {
        dao.deleteSafetyCheck(check)
    }

    // --- Library & Bags & Templates CRUD ---
    suspend fun saveLibraryItem(item: LibraryItemEntity) {
        val clean = item.copy(
            name = item.name.trim(),
            normalizedName = ItemNameNormalizer.normalize(item.name)
        )
        if (clean.id == 0L) {
            dao.insertLibraryItem(clean)
        } else {
            dao.updateLibraryItem(clean)
        }
    }

    suspend fun deleteLibraryItem(item: LibraryItemEntity) = dao.deleteLibraryItem(item)

    suspend fun saveBag(bag: BagEntity) {
        if (bag.id == 0L) dao.insertBag(bag) else dao.updateBag(bag)
    }

    suspend fun deleteBag(bag: BagEntity) = dao.deleteBag(bag)

    suspend fun createCustomTemplate(name: String, description: String, type: OutingType, itemNames: List<String>) {
        val templateId = dao.insertTemplate(
            TemplateEntity(
                name = name.trim(),
                iconKey = if (type == OutingType.TRIP) "travel" else "daily",
                description = description.trim(),
                outingType = type.name,
                isBuiltIn = false
            )
        )
        val libs = dao.getAllLibraryItems().associateBy { it.normalizedName }
        val bagsById = dao.getAllBags().associateBy { it.id }
        dao.insertTemplateItems(
            itemNames.map { raw ->
                val norm = ItemNameNormalizer.normalize(raw)
                val lib = libs[norm]
                TemplateItemEntity(
                    templateId = templateId,
                    itemName = lib?.name ?: raw.trim(),
                    category = lib?.category ?: ItemCategory.OTHER.name,
                    defaultBagName = lib?.defaultBagId?.let { bagsById[it]?.name },
                    baseQuantity = lib?.defaultQuantity ?: 1,
                    perDayQuantity = lib?.perDayQuantity ?: 0.0,
                    weightGrams = lib?.weightGrams ?: 0,
                    isConsumable = lib?.isConsumable ?: false,
                    isEssential = lib?.isEssential ?: false,
                    isValuable = lib?.isValuable ?: false
                )
            }
        )
    }

    suspend fun deleteTemplate(template: TemplateEntity) = dao.deleteTemplate(template)

    suspend fun addSafetyPreset(phase: SafetyCheckPhase, title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val existing = dao.getAllSafetyPresets().filter { it.phase == phase.name }
        dao.insertSafetyPreset(
            SafetyPresetEntity(
                phase = phase.name,
                title = clean,
                enabledByDefault = true,
                sortOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
            )
        )
    }

    suspend fun deleteSafetyPreset(preset: SafetyPresetEntity) = dao.deleteSafetyPreset(preset)

    // --- Backup & Restore ---
    suspend fun exportBackupJson(): String {
        val payload = FullBackupPayload(
            bags = dao.getAllBags(),
            libraryItems = dao.getAllLibraryItems(),
            outings = dao.getAllOutings(),
            outingItems = dao.getAllOutingItems(),
            safetyChecks = dao.getAllSafetyChecks(),
            templates = dao.getAllTemplates(),
            templateItems = dao.getAllTemplateItems(),
            safetyPresets = dao.getAllSafetyPresets()
        )
        return json.encodeToString(payload)
    }

    suspend fun importBackupJson(rawJson: String): Result<FullBackupPayload> = runCatching {
        val payload = json.decodeFromString<FullBackupPayload>(rawJson)
        dao.clearSafetyChecks()
        dao.clearOutingItems()
        dao.clearOutings()
        dao.clearTemplateItems()
        dao.clearTemplates()
        dao.clearLibraryItems()
        dao.clearBags()
        dao.clearSafetyPresets()

        payload.bags.forEach { dao.insertBag(it) }
        payload.libraryItems.forEach { dao.insertLibraryItem(it) }
        payload.outings.forEach { dao.insertOuting(it) }
        if (payload.outingItems.isNotEmpty()) dao.insertOutingItems(payload.outingItems)
        if (payload.safetyChecks.isNotEmpty()) dao.insertSafetyChecks(payload.safetyChecks)
        payload.templates.forEach { dao.insertTemplate(it) }
        if (payload.templateItems.isNotEmpty()) dao.insertTemplateItems(payload.templateItems)
        if (payload.safetyPresets.isNotEmpty()) dao.insertSafetyPresets(payload.safetyPresets)
        payload
    }

    private suspend fun touchOuting(outingId: Long) {
        dao.getOutingById(outingId)?.let {
            dao.updateOuting(it.copy(updatedAt = System.currentTimeMillis()))
        }
    }
}
