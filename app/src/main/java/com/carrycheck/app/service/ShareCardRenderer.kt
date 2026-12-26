package com.carrycheck.app.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.carrycheck.app.data.db.BagEntity
import com.carrycheck.app.data.db.OutingEntity
import com.carrycheck.app.data.db.OutingItemEntity
import com.carrycheck.app.data.db.SafetyCheckEntity
import com.carrycheck.app.data.model.ItemCategory
import com.carrycheck.app.data.model.OutingStage
import com.carrycheck.app.data.model.ReturnStatus
import com.carrycheck.app.domain.BagWeightCalculator
import com.carrycheck.app.domain.OutingProgressCalculator
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

object PhotoStorageHelper {
    fun saveResizedPhotoFromUri(context: Context, uri: Uri): String? = runCatching {
        val dir = File(context.filesDir, "item_photos").apply { mkdirs() }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val maxDim = max(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (maxDim / sample > 1080) sample *= 2

        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return null

        val outFile = File(dir, "item_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 84, fos)
        }
        bmp.recycle()
        outFile.absolutePath
    }.getOrNull()

    fun createTempCameraUri(context: Context): Pair<File, Uri> {
        val dir = File(context.cacheDir, "camera_tmp").apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return file to uri
    }

    fun loadThumbnail(path: String?, targetPx: Int = 240): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val maxDim = max(bounds.outWidth, bounds.outHeight)
            var sample = 1
            while (maxDim / sample > targetPx * 2) sample *= 2
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
    }
}

object ShareCardRenderer {
    fun renderChecklistPngUri(
        context: Context,
        outing: OutingEntity,
        items: List<OutingItemEntity>,
        bags: List<BagEntity>,
        safetyChecks: List<SafetyCheckEntity>
    ): Uri {
        val width = 1080
        val pad = 56f
        val rowHeight = 68f
        val grouped = items.groupBy { ItemCategory.fromNameOrDefault(it.category) }
        val bagMap = bags.associateBy { it.id }
        val progress = OutingProgressCalculator.calculate(items)

        val headerHeight = 310f
        val bodyHeight = grouped.entries.sumOf { (_, list) -> 68 + list.size * rowHeight.toInt() + 24 }.toFloat()
        val safetyHeight = if (safetyChecks.isNotEmpty()) (84f + safetyChecks.size * 50f) else 0f
        val footerHeight = 110f
        val totalHeight = (headerHeight + bodyHeight + safetyHeight + footerHeight + 60f)
            .toInt().coerceIn(720, 6000)

        val bmp = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.parseColor("#F5F7FA"))

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 48f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 28f
        }
        val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E0E7FF") }
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2563EB")
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val catPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val itemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 30f
        }
        val greenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#059669")
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val amberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D97706")
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            strokeWidth = 2f
        }

        // Header Card
        val headerRect = RectF(pad, pad, width - pad, headerHeight - 16f)
        canvas.drawRoundRect(headerRect, 36f, 36f, cardPaint)
        canvas.drawText("点物 · CarryCheck", pad + 36f, pad + 56f, badgeTextPaint)
        canvas.drawText(outing.title.take(18), pad + 36f, pad + 124f, titlePaint)

        val stageLabel = runCatching { OutingStage.valueOf(outing.stage).label }.getOrDefault(outing.stage)
        val badgeRect = RectF(width - pad - 200f, pad + 30f, width - pad - 32f, pad + 82f)
        canvas.drawRoundRect(badgeRect, 20f, 20f, badgeBgPaint)
        canvas.drawText(stageLabel, badgeRect.left + 28f, badgeRect.top + 36f, badgeTextPaint)

        val metaText = buildString {
            if (outing.destination.isNotBlank()) append("${outing.destination} · ")
            append("${outing.days}天 · 带出 ${progress.packedOutCount}/${progress.totalCount} · 带回 ${progress.returnedCount}/${progress.returnableCount}")
            if (progress.totalPackedWeightGrams > 0) {
                append(" · ${BagWeightCalculator.formatWeight(progress.totalPackedWeightGrams)}")
            }
        }
        canvas.drawText(metaText, pad + 36f, pad + 186f, subPaint)

        // Table Header hint
        canvas.drawText("物品清单", pad + 36f, headerHeight + 16f, subPaint)
        canvas.drawText("带出", width - pad - 210f, headerHeight + 16f, subPaint)
        canvas.drawText("带回", width - pad - 104f, headerHeight + 16f, subPaint)

        var y = headerHeight + 44f
        grouped.forEach { (cat, catItems) ->
            val cardTop = y
            val cardBottom = y + 58f + catItems.size * rowHeight + 14f
            canvas.drawRoundRect(RectF(pad, cardTop, width - pad, cardBottom), 28f, 28f, cardPaint)
            canvas.drawText(cat.label, pad + 32f, cardTop + 44f, catPaint)

            var rowY = cardTop + 62f
            catItems.forEachIndexed { index, item ->
                if (index > 0) {
                    canvas.drawLine(pad + 32f, rowY, width - pad - 32f, rowY, dividerPaint)
                }
                val textY = rowY + 44f
                val bagStr = item.bagId?.let { bagMap[it]?.name }?.let { " · $it" } ?: ""
                val qtyStr = if (item.quantity > 1) " ×${item.quantity}" else ""
                canvas.drawText("${item.name}$qtyStr$bagStr".take(22), pad + 32f, textY, itemPaint)

                canvas.drawText(
                    if (item.packedOut) "✓" else "○",
                    width - pad - 196f,
                    textY,
                    if (item.packedOut) greenPaint else subPaint
                )

                val rStatus = runCatching { ReturnStatus.valueOf(item.returnStatus) }.getOrDefault(ReturnStatus.PENDING)
                val backLabel = when {
                    !item.packedOut -> "—"
                    item.isConsumable || rStatus == ReturnStatus.CONSUMED -> "消耗"
                    rStatus == ReturnStatus.RETURNED -> "✓"
                    rStatus.isIssue -> "异常"
                    else -> "○"
                }
                val backPaint = when {
                    rStatus == ReturnStatus.RETURNED -> greenPaint
                    rStatus.isIssue -> amberPaint
                    else -> subPaint
                }
                canvas.drawText(backLabel, width - pad - 100f, textY, backPaint)
                rowY += rowHeight
            }
            y = cardBottom + 20f
        }

        if (safetyChecks.isNotEmpty() && y + 100f < totalHeight) {
            val sTop = y
            val sBottom = (sTop + 64f + safetyChecks.size * 48f).coerceAtMost(totalHeight - 80f)
            canvas.drawRoundRect(RectF(pad, sTop, width - pad, sBottom), 28f, 28f, cardPaint)
            canvas.drawText("安检与自查 (${safetyChecks.count { it.checked }}/${safetyChecks.size})", pad + 32f, sTop + 44f, catPaint)
            var sy = sTop + 88f
            safetyChecks.forEach { check ->
                if (sy < sBottom - 10f) {
                    val prefix = if (check.checked) "✓ " else "○ "
                    canvas.drawText((prefix + check.title).take(30), pad + 32f, sy, if (check.checked) greenPaint else subPaint)
                    sy += 46f
                }
            }
        }

        canvas.drawText("由 点物 CarryCheck 生成 · 纯本地隐私守护", pad + 16f, totalHeight - 36f, subPaint)

        val outDir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val outFile = File(outDir, "carrycheck_${outing.id}_${System.currentTimeMillis()}.png")
        FileOutputStream(outFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        bmp.recycle()
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }
}
