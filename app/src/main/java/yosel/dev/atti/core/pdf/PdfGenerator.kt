package yosel.dev.atti.core.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.annotation.FontRes
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import yosel.dev.atti.R
import yosel.dev.atti.core.models.model.PrescriptionWithDetailsModel
import yosel.dev.atti.core.models.model.ReceiptItemWithDetailsModel
import yosel.dev.atti.core.models.model.ReceiptWithDetailsModel

class PdfGenerator @Inject constructor(
    @param:ApplicationContext private val context: Context
) {

    // Configuración de página: Media Carta Vertical (5.5" x 8.5" a 72 DPI)
    private val HALF_LETTER_WIDTH = 396
    private val HALF_LETTER_HEIGHT = 612

    // Configuración de página: 1/4 de Carta Horizontal (5.5" x 4.25" a 72 DPI)
    private val QUARTER_LETTER_WIDTH = 396
    private val QUARTER_LETTER_HEIGHT = 306

    // Márgenes base para Media Carta
    private val MARGIN_H = 20f
    private val MARGIN_TOP = 16f
    private val MARGIN_BOTTOM = 16f

    // Márgenes y métricas del Recibo
    private val RECEIPT_QUARTER_MARGIN_H = 16f
    private val RECEIPT_QUARTER_MARGIN_V = 10f
    private val RECEIPT_ADDRESS = "San Lucas Tolimán"
    private val RECEIPT_CELL_PADDING_H = 5f
    private val RECEIPT_ROW_PADDING_V = 3.5f
    private val RECEIPT_INFO_ROW_MIN_HEIGHT = 16f
    private val RECEIPT_HEADER_ROW_HEIGHT = 16f
    private val RECEIPT_ITEM_ROW_MIN_HEIGHT = 14.5f
    private val RECEIPT_TOTAL_ROW_HEIGHT = 16.5f
    private val RECEIPT_TEXT_LINE_HEIGHT = 10.5f

    // Métricas tipográficas de la receta
    private val MED_NUMBER_INDENT = 22f
    private val MED_TITLE_TEXT_SIZE = 13.5f
    private val MED_TITLE_LINE_HEIGHT = 17f
    private val MED_INSTRUCTION_TEXT_SIZE = 12.5f
    private val MED_INSTRUCTION_LINE_HEIGHT = 16f
    private val MED_TITLE_TO_INSTRUCTION_GAP = 3.5f
    private val MED_BOTTOM_SPACING = 12f

    // Métricas de Notas Generales
    private val NOTES_TOP_MARGIN = 6f
    private val NOTES_PADDING_V = 8f
    private val NOTES_TITLE_HEIGHT = 17f
    private val NOTES_LINE_HEIGHT = 15f
    private val NOTES_BOTTOM_MARGIN = 6f

    // Paleta de colores Clínica Veterinaria Atti
    private val COLOR_TEAL = Color.rgb(0, 158, 142)              // #009E8E
    private val COLOR_TEXT_DARK = Color.rgb(45, 55, 60)          // Texto principal
    private val COLOR_TEXT_SECONDARY = Color.rgb(80, 90, 95)     // Instrucciones / subtítulos
    private val COLOR_DIVIDER = Color.rgb(220, 232, 230)         // Separadores sutiles
    private val COLOR_RECEIPT_NUMBER_RED = Color.rgb(225, 18, 18) // Rojo del correlativo
    private val COLOR_RECEIPT_HEADER_BG = Color.rgb(217, 234, 211) // Fondo verde suave cabecera tabla

    // Opacidad de la marca de agua (0-255). Cambia a 255 si tu PNG ya trae transparencia aplicada.
    private val WATERMARK_ALPHA = 50

    // Recursos gráficos en res/drawable
    @DrawableRes private val PRESCRIPTION_LOGO_RES_ID = R.drawable.logo_atti
    @DrawableRes private val RECEIPT_LOGO_RES_ID = R.drawable.logo_atti_horizontal
    @DrawableRes private val WATERMARK_RES_ID = R.drawable.logo_atti

    // Tipografía Poppins desde res/font (con respaldo seguro a SANS_SERIF)
    private val poppinsRegular: Typeface by lazy {
        loadFontOrFallback(
            fontResId = R.font.poppins_regular,
            fallback = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        )
    }

    private val poppinsBold: Typeface by lazy {
        loadFontOrFallback(
            fontResId = R.font.poppins_bold,
            fallback = Typeface.create(poppinsRegular, Typeface.BOLD)
        )
    }

    // Configuración de logo por tipo de documento
    private val prescriptionHeaderLogoConfig = HeaderLogoConfig(
        logoResId = PRESCRIPTION_LOGO_RES_ID,
        maxWidthFraction = 0.34f,
        maxWidthCap = 130f,
        maxHeight = 84f,
        minGapBetweenColumns = 12f
    )

    private val receiptHeaderLogoConfig = HeaderLogoConfig(
        logoResId = RECEIPT_LOGO_RES_ID,
        maxWidthFraction = 0.48f,
        maxWidthCap = 185f,
        maxHeight = 84f,
        minGapBetweenColumns = 10f
    )

    private val clinicContactItems = listOf(
        ClinicContactItem(
            iconResId = R.drawable.ic_phone,
            text = "+502 3206 3877"
        ),
        ClinicContactItem(
            iconResId = R.drawable.ic_facebook,
            text = "Clínica Veterinaria Atti"
        ),
        ClinicContactItem(
            iconResId = R.drawable.ic_instagram,
            text = "@atti_vet"
        ),
        ClinicContactItem(
            iconResId = R.drawable.ic_location,
            text = "Zona 1, Cantón La Cruz, Frente al\nCentro de Rehabilitación Tat Loy"
        )
    )

    fun generatePrescription(
        uri: Uri,
        prescription: PrescriptionWithDetailsModel
    ): Result<Unit> {
        val document = PdfDocument()

        // --- PREPARACIÓN DE PINCELES ---
        val paintBorder = Paint().apply {
            color = COLOR_TEAL
            strokeWidth = 1f
            style = Paint.Style.STROKE
            isAntiAlias = true
        }

        val paintRp = Paint().apply {
            color = COLOR_TEAL
            textSize = 13f
            typeface = poppinsBold
            isAntiAlias = true
        }

        val paintDate = Paint().apply {
            color = COLOR_TEXT_SECONDARY
            textSize = 9f
            typeface = poppinsRegular
            textAlign = Paint.Align.RIGHT
            isAntiAlias = true
        }

        val paintMedNumber = Paint().apply {
            color = COLOR_TEAL
            textSize = MED_TITLE_TEXT_SIZE
            typeface = poppinsBold
            isAntiAlias = true
        }

        val paintMedName = Paint().apply {
            color = COLOR_TEXT_DARK
            textSize = MED_TITLE_TEXT_SIZE
            typeface = poppinsBold
            isAntiAlias = true
        }

        val paintMedInstructions = Paint().apply {
            color = COLOR_TEXT_SECONDARY
            textSize = MED_INSTRUCTION_TEXT_SIZE
            typeface = poppinsRegular
            isAntiAlias = true
        }

        val paintNotesAccent = Paint().apply {
            color = COLOR_TEAL
            style = Paint.Style.FILL
            isAntiAlias = true
        }

        val paintNotesTitle = Paint().apply {
            color = COLOR_TEAL
            textSize = 12f
            typeface = poppinsBold
            isAntiAlias = true
        }

        val paintNotesBody = Paint().apply {
            color = COLOR_TEXT_DARK
            textSize = 11.5f
            typeface = poppinsRegular
            isAntiAlias = true
        }

        val paintDivider = Paint().apply {
            color = COLOR_DIVIDER
            strokeWidth = 0.6f
            style = Paint.Style.STROKE
        }

        val paintPageNumber = Paint().apply {
            color = COLOR_TEXT_SECONDARY
            textSize = 7.8f
            typeface = poppinsRegular
            textAlign = Paint.Align.LEFT
            isAntiAlias = true
        }

        return try {
            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                val headerLayout = measureClinicHeaderLayout(
                    pageWidth = HALF_LETTER_WIDTH,
                    marginHorizontal = MARGIN_H,
                    startY = MARGIN_TOP,
                    logoConfig = prescriptionHeaderLogoConfig
                )

                val bannerHeight = 22f
                val bannerTop = headerLayout.bottomY + 8f
                val boxTop = bannerTop + bannerHeight + 5f
                val boxBottom = HALF_LETTER_HEIGHT - MARGIN_BOTTOM
                val boxRect = RectF(MARGIN_H, boxTop, HALF_LETTER_WIDTH - MARGIN_H, boxBottom)

                val innerPaddingH = 14f
                val contentLeft = boxRect.left + innerPaddingH
                val contentRight = boxRect.right - innerPaddingH
                val contentWidth = contentRight - contentLeft

                val subHeaderHeight = 24f
                val contentStartY = boxTop + 12f + subHeaderHeight

                val signatureLineY = boxBottom - 26f
                val contentBottomLimit = signatureLineY - 18f
                val maxContentHeight = contentBottomLimit - contentStartY

                val pages = buildReceiptPages(
                    prescription = prescription,
                    contentWidth = contentWidth,
                    maxContentHeight = maxContentHeight,
                    paintMedName = paintMedName,
                    paintMedInstructions = paintMedInstructions,
                    paintNotesBody = paintNotesBody
                )

                val totalPages = pages.size

                pages.forEachIndexed { pageIndex, blocks ->
                    val pageInfo = PdfDocument.PageInfo.Builder(
                        HALF_LETTER_WIDTH,
                        HALF_LETTER_HEIGHT,
                        pageIndex + 1
                    ).create()
                    val page = document.startPage(pageInfo)
                    val canvas = page.canvas

                    val actualHeaderBottom = drawClinicHeader(
                        canvas = canvas,
                        pageWidth = HALF_LETTER_WIDTH,
                        marginHorizontal = MARGIN_H,
                        startY = MARGIN_TOP,
                        logoConfig = prescriptionHeaderLogoConfig
                    )

                    drawTitleBanner(
                        canvas = canvas,
                        title = "Clínica Veterinaria Atti",
                        pageWidth = HALF_LETTER_WIDTH,
                        marginHorizontal = MARGIN_H,
                        startY = actualHeaderBottom + 8f,
                        bannerHeight = bannerHeight
                    )

                    drawWatermark(canvas = canvas, clipRect = boxRect)
                    canvas.drawRect(boxRect, paintBorder)

                    val rpBaselineY = boxTop + 22f
                    canvas.drawText("Rp/", contentLeft, rpBaselineY, paintRp)

                    val dateText = prescription.prescription.formattedCreatedAt
                    if (dateText.isNotBlank()) {
                        canvas.drawText("Fecha: $dateText", contentRight, rpBaselineY, paintDate)
                    }

                    canvas.drawLine(
                        contentLeft,
                        rpBaselineY + 7f,
                        contentRight,
                        rpBaselineY + 7f,
                        paintDivider
                    )

                    var currentY = contentStartY

                    if (blocks.isEmpty()) {
                        canvas.drawText(
                            "Sin medicamentos registrados en esta receta.",
                            contentLeft,
                            currentY + 14f,
                            paintMedInstructions
                        )
                    } else {
                        blocks.forEachIndexed { blockIdx, block ->
                            when (block) {
                                is ReceiptBlock.Medication -> {
                                    currentY = drawMedicationBlock(
                                        canvas = canvas,
                                        block = block,
                                        startX = contentLeft,
                                        startY = currentY,
                                        paintNumber = paintMedNumber,
                                        paintName = paintMedName,
                                        paintInstructions = paintMedInstructions
                                    )

                                    val nextBlock = blocks.getOrNull(blockIdx + 1)
                                    if (nextBlock is ReceiptBlock.Medication) {
                                        val dividerY = currentY - (MED_BOTTOM_SPACING / 2f)
                                        canvas.drawLine(
                                            contentLeft,
                                            dividerY,
                                            contentRight,
                                            dividerY,
                                            paintDivider
                                        )
                                    }
                                }

                                is ReceiptBlock.GeneralNotes -> {
                                    currentY = drawGeneralNotesBlock(
                                        canvas = canvas,
                                        block = block,
                                        startX = contentLeft,
                                        endX = contentRight,
                                        startY = currentY,
                                        paintAccent = paintNotesAccent,
                                        paintTitle = paintNotesTitle,
                                        paintBody = paintNotesBody
                                    )
                                }
                            }
                        }
                    }

                    if (totalPages > 1) {
                        canvas.drawText(
                            "Página ${pageIndex + 1} de $totalPages",
                            contentLeft,
                            boxBottom - 12f,
                            paintPageNumber
                        )
                    }

                    drawSignatureFooter(
                        canvas = canvas,
                        rightLimitX = contentRight,
                        signatureLineY = signatureLineY,
                        signerLabel = "Clínica Veterinaria Atti"
                    )

                    document.finishPage(page)
                }

                document.writeTo(outputStream)
            } ?: return Result.failure(Exception("No se pudo abrir el stream de salida para el PDF"))

            Result.success(Unit)
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        } finally {
            try {
                document.close()
            } catch (_: Exception) {
            }
        }
    }

    fun generateReceipt(
        uri: Uri,
        receipt: ReceiptWithDetailsModel
    ): Result<Unit> {
        val document = PdfDocument()
        val paints = createReceiptPaints()

        return try {
            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                val summaryRows = buildReceiptSummaryRows(receipt)
                val totalSummaryHeight = summaryRows.sumOf { it.height.toDouble() }.toFloat()

                // 1. Evaluar primero si cabe en 1/4 de hoja carta (396 x 306)
                val quarterMetrics = computeReceiptPageMetrics(
                    pageWidth = QUARTER_LETTER_WIDTH,
                    pageHeight = QUARTER_LETTER_HEIGHT,
                    marginH = RECEIPT_QUARTER_MARGIN_H,
                    marginTop = RECEIPT_QUARTER_MARGIN_V,
                    marginBottom = RECEIPT_QUARTER_MARGIN_V,
                    headerScale = 0.82f,
                    receipt = receipt,
                    paints = paints
                )
                val quarterMeasuredRows = measureReceiptRows(
                    items = receipt.items,
                    descriptionMaxWidth = quarterMetrics.descriptionTextMaxWidth,
                    paintText = paints.cellText
                )
                val quarterItemsHeight = quarterMeasuredRows.sumOf { it.rowHeight.toDouble() }.toFloat()

                val useQuarterSheet =
                    (quarterItemsHeight + totalSummaryHeight) <= quarterMetrics.availableTableBodyHeight

                if (useQuarterSheet) {
                    val pageInfo = PdfDocument.PageInfo.Builder(
                        QUARTER_LETTER_WIDTH,
                        QUARTER_LETTER_HEIGHT,
                        1
                    ).create()
                    val page = document.startPage(pageInfo)

                    drawSalesReceiptPage(
                        canvas = page.canvas,
                        receipt = receipt,
                        metrics = quarterMetrics,
                        rows = quarterMeasuredRows,
                        summaryRows = summaryRows,
                        paints = paints,
                        pageNumber = 1,
                        totalPages = 1
                    )

                    document.finishPage(page)
                } else {
                    // 2. Excede 1/4 de carta -> cambiar a 1/2 de hoja carta en vertical (396 x 612)
                    val halfHeaderScale = 0.88f
                    val halfSingleMetrics = computeReceiptPageMetrics(
                        pageWidth = HALF_LETTER_WIDTH,
                        pageHeight = HALF_LETTER_HEIGHT,
                        marginH = MARGIN_H,
                        marginTop = MARGIN_TOP,
                        marginBottom = MARGIN_BOTTOM,
                        headerScale = halfHeaderScale,
                        receipt = receipt,
                        paints = paints
                    )
                    val halfMeasuredRows = measureReceiptRows(
                        items = receipt.items,
                        descriptionMaxWidth = halfSingleMetrics.descriptionTextMaxWidth,
                        paintText = paints.cellText
                    )
                    val halfItemsHeight = halfMeasuredRows.sumOf { it.rowHeight.toDouble() }.toFloat()

                    val needsMultiplePages =
                        (halfItemsHeight + totalSummaryHeight) > halfSingleMetrics.availableTableBodyHeight

                    val finalHalfMetrics = if (needsMultiplePages) {
                        // Reservamos 12 pts abajo para mostrar "Página X de Y"
                        computeReceiptPageMetrics(
                            pageWidth = HALF_LETTER_WIDTH,
                            pageHeight = HALF_LETTER_HEIGHT,
                            marginH = MARGIN_H,
                            marginTop = MARGIN_TOP,
                            marginBottom = MARGIN_BOTTOM + 12f,
                            headerScale = halfHeaderScale,
                            receipt = receipt,
                            paints = paints
                        )
                    } else {
                        halfSingleMetrics
                    }

                    val pages = paginateSalesReceiptRows(
                        rows = halfMeasuredRows,
                        maxBodyHeight = finalHalfMetrics.availableTableBodyHeight,
                        totalSummaryHeight = totalSummaryHeight
                    )

                    val totalPages = pages.size
                    pages.forEachIndexed { pageIndex, pageRows ->
                        val pageInfo = PdfDocument.PageInfo.Builder(
                            HALF_LETTER_WIDTH,
                            HALF_LETTER_HEIGHT,
                            pageIndex + 1
                        ).create()
                        val page = document.startPage(pageInfo)

                        drawSalesReceiptPage(
                            canvas = page.canvas,
                            receipt = receipt,
                            metrics = finalHalfMetrics,
                            rows = pageRows,
                            summaryRows = if (pageIndex == totalPages - 1) summaryRows else emptyList(),
                            paints = paints,
                            pageNumber = pageIndex + 1,
                            totalPages = totalPages
                        )

                        document.finishPage(page)
                    }
                }

                document.writeTo(outputStream)
            } ?: return Result.failure(Exception("No se pudo abrir el stream de salida para el PDF"))

            Result.success(Unit)
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        } finally {
            try {
                document.close()
            } catch (_: Exception) {
            }
        }
    }

    // =========================================================================
    // COMPONENTES REUTILIZABLES PARA PDFs DE ATTI
    // =========================================================================

    /**
     * Dibuja el encabezado de Clínica Veterinaria Atti como un Row(SpaceBetween):
     * Logo pegado al margen izquierdo e información de contacto pegada al margen derecho.
     */
    private fun drawClinicHeader(
        canvas: Canvas,
        pageWidth: Int,
        marginHorizontal: Float,
        startY: Float,
        scale: Float = 1f,
        logoConfig: HeaderLogoConfig = prescriptionHeaderLogoConfig
    ): Float {
        val layout = measureClinicHeaderLayout(
            pageWidth = pageWidth,
            marginHorizontal = marginHorizontal,
            startY = startY,
            scale = scale,
            logoConfig = logoConfig
        )

        // 1. Logo pegado al extremo izquierdo
        ContextCompat.getDrawable(context, logoConfig.logoResId)?.mutate()?.let { logo ->
            val logoLeft = marginHorizontal.toInt()
            val logoTop = (startY + (layout.headerHeight - layout.logoHeight) / 2f).toInt()
            logo.setBounds(
                logoLeft,
                logoTop,
                logoLeft + layout.logoWidth.toInt(),
                logoTop + layout.logoHeight.toInt()
            )
            logo.draw(canvas)
        }

        // 2. Bloque de información pegado al extremo derecho
        var currentY = startY + (layout.headerHeight - layout.totalInfoHeight) / 2f
        val iconSize = layout.iconSize
        val textStartX = layout.infoStartX + iconSize + layout.iconTextGap

        layout.measuredItems.forEach { itemLayout ->
            val iconRect = RectF(
                layout.infoStartX,
                currentY,
                layout.infoStartX + iconSize,
                currentY + iconSize
            )
            drawCrispDrawable(
                canvas = canvas,
                resId = itemLayout.item.iconResId,
                destRect = iconRect,
                renderScale = 8
            )

            var textY = currentY + (iconSize / 2f) + (layout.paintInfoText.textSize * 0.35f)
            itemLayout.lines.forEach { line ->
                canvas.drawText(line, textStartX, textY, layout.paintInfoText)
                textY += layout.lineHeight
            }

            currentY += itemLayout.blockHeight + layout.itemGap
        }

        return layout.bottomY
    }

    /**
     * Calcula las dimensiones exactas del encabezado para alinear el logo a la izquierda
     * y el bloque de contacto exactamente contra el margen derecho.
     */
    private fun measureClinicHeaderLayout(
        pageWidth: Int,
        marginHorizontal: Float,
        startY: Float,
        scale: Float = 1f,
        logoConfig: HeaderLogoConfig = prescriptionHeaderLogoConfig
    ): ClinicHeaderLayout {
        val contentWidth = pageWidth - (2 * marginHorizontal)
        val maxLogoWidth = (contentWidth * logoConfig.maxWidthFraction)
            .coerceAtMost(logoConfig.maxWidthCap)
        val maxLogoHeight = logoConfig.maxHeight * scale
        val minGapBetweenColumns = logoConfig.minGapBetweenColumns * scale

        val logoDrawable = ContextCompat.getDrawable(context, logoConfig.logoResId)
        val intrinsicW = logoDrawable?.intrinsicWidth?.takeIf { it > 0 }?.toFloat() ?: maxLogoWidth
        val intrinsicH = logoDrawable?.intrinsicHeight?.takeIf { it > 0 }?.toFloat() ?: maxLogoHeight
        val logoScale = minOf(maxLogoWidth / intrinsicW, maxLogoHeight / intrinsicH)
        val logoWidth = intrinsicW * logoScale
        val logoHeight = intrinsicH * logoScale

        val iconSize = 14.5f * scale
        val iconTextGap = 6f * scale
        val lineHeight = 11.5f * scale
        val itemGap = 6f * scale

        val paintInfoText = Paint().apply {
            color = COLOR_TEXT_DARK
            textSize = 9.0f * scale
            typeface = poppinsRegular
            isAntiAlias = true
        }

        val maxAvailableInfoWidth = (contentWidth - logoWidth - minGapBetweenColumns).coerceAtLeast(100f)
        val maxTextWidth = (maxAvailableInfoWidth - iconSize - iconTextGap).coerceAtLeast(80f)

        val measuredItems = clinicContactItems.map { item ->
            val lines = splitTextIntoLines(item.text, paintInfoText, maxTextWidth)
            val blockHeight = maxOf(iconSize, lines.size * lineHeight)
            MeasuredContactItem(
                item = item,
                lines = lines,
                blockHeight = blockHeight
            )
        }

        val maxMeasuredTextWidth = measuredItems
            .flatMap { it.lines }
            .maxOfOrNull { paintInfoText.measureText(it) }
            ?: 0f

        val actualInfoBlockWidth = iconSize + iconTextGap + maxMeasuredTextWidth
        val infoStartX = ((pageWidth - marginHorizontal) - actualInfoBlockWidth)
            .coerceAtLeast(marginHorizontal + logoWidth + minGapBetweenColumns)

        val totalInfoHeight = measuredItems.sumOf { it.blockHeight.toDouble() }.toFloat() +
                ((measuredItems.size - 1).coerceAtLeast(0) * itemGap)
        val headerHeight = maxOf(logoHeight, totalInfoHeight)

        return ClinicHeaderLayout(
            logoWidth = logoWidth,
            logoHeight = logoHeight,
            infoStartX = infoStartX,
            iconSize = iconSize,
            iconTextGap = iconTextGap,
            lineHeight = lineHeight,
            itemGap = itemGap,
            totalInfoHeight = totalInfoHeight,
            headerHeight = headerHeight,
            bottomY = startY + headerHeight,
            paintInfoText = paintInfoText,
            measuredItems = measuredItems
        )
    }

    /**
     * Renderiza un VectorDrawable en un Bitmap de alta resolución antes de dibujarlo en el PDF
     * para evitar pixelación o desenfoque al escalarlo en tamaños pequeños.
     */
    private fun drawCrispDrawable(
        canvas: Canvas,
        @DrawableRes resId: Int,
        destRect: RectF,
        renderScale: Int = 8
    ) {
        val drawable = ContextCompat.getDrawable(context, resId)?.mutate() ?: return
        val bitmapWidth = (destRect.width() * renderScale).toInt().coerceAtLeast(1)
        val bitmapHeight = (destRect.height() * renderScale).toInt().coerceAtLeast(1)

        val bitmap = createBitmap(bitmapWidth, bitmapHeight)
        try {
            val bitmapCanvas = Canvas(bitmap)
            drawable.setBounds(0, 0, bitmapWidth, bitmapHeight)
            drawable.draw(bitmapCanvas)

            val paintBitmap = Paint().apply {
                isAntiAlias = true
                isFilterBitmap = true
                isDither = true
            }
            canvas.drawBitmap(bitmap, null, destRect, paintBitmap)
        } finally {
            bitmap.recycle()
        }
    }

    /**
     * Dibuja la franja horizontal con título centrado (reutilizable en otros documentos).
     */
    private fun drawTitleBanner(
        canvas: Canvas,
        title: String,
        pageWidth: Int,
        marginHorizontal: Float,
        startY: Float,
        bannerHeight: Float = 22f
    ): Float {
        val paintBg = Paint().apply {
            color = COLOR_TEAL
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        val paintTitle = Paint().apply {
            color = Color.WHITE
            textSize = 11f
            typeface = poppinsRegular
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }

        canvas.drawRect(
            marginHorizontal,
            startY,
            pageWidth - marginHorizontal,
            startY + bannerHeight,
            paintBg
        )

        val textY = startY + (bannerHeight / 2f) + (paintTitle.textSize * 0.35f)
        canvas.drawText(title, pageWidth / 2f, textY, paintTitle)

        return startY + bannerHeight
    }

    /**
     * Dibuja la marca de agua PNG recortada dentro del rectángulo indicado.
     */
    private fun drawWatermark(canvas: Canvas, clipRect: RectF) {
        val watermark = ContextCompat.getDrawable(context, WATERMARK_RES_ID)?.mutate() ?: return

        canvas.save()
        canvas.clipRect(clipRect)

        val intrinsicW = watermark.intrinsicWidth.takeIf { it > 0 }?.toFloat() ?: 300f
        val intrinsicH = watermark.intrinsicHeight.takeIf { it > 0 }?.toFloat() ?: 300f
        val aspectRatio = intrinsicH / intrinsicW

        val targetWidth = clipRect.width() * 0.82f
        val targetHeight = targetWidth * aspectRatio

        val left = (clipRect.right - (targetWidth * 0.80f)).toInt()
        val top = (clipRect.bottom - targetHeight - 36f).toInt()

        watermark.alpha = WATERMARK_ALPHA
        watermark.setBounds(left, top, left + targetWidth.toInt(), top + targetHeight.toInt())
        watermark.draw(canvas)

        canvas.restore()
    }

    /**
     * Dibuja el bloque de firma en la esquina inferior derecha.
     */
    private fun drawSignatureFooter(
        canvas: Canvas,
        rightLimitX: Float,
        signatureLineY: Float,
        signerLabel: String
    ) {
        val lineWidth = 138f
        val lineStartX = rightLimitX - lineWidth

        val paintLine = Paint().apply {
            color = Color.BLACK
            strokeWidth = 0.9f
            style = Paint.Style.STROKE
            isAntiAlias = true
        }

        val paintLabelLeft = Paint().apply {
            color = Color.BLACK
            textSize = 9.2f
            typeface = poppinsRegular
            textAlign = Paint.Align.RIGHT
            isAntiAlias = true
        }

        val paintSigner = Paint().apply {
            color = Color.BLACK
            textSize = 8.8f
            typeface = poppinsRegular
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }

        canvas.drawText("Firma:", lineStartX - 8f, signatureLineY - 2f, paintLabelLeft)
        canvas.drawLine(lineStartX, signatureLineY, rightLimitX, signatureLineY, paintLine)
        canvas.drawText(
            signerLabel,
            lineStartX + (lineWidth / 2f),
            signatureLineY + 11.5f,
            paintSigner
        )
    }

    // =========================================================================
    // MAQUETACIÓN Y RENDERIZADO DE RECIBO DE VETERINARIA
    // =========================================================================

    private fun createReceiptPaints(): ReceiptPaints {
        return ReceiptPaints(
            titleBlack = Paint().apply {
                color = Color.BLACK
                textSize = 11.5f
                typeface = poppinsBold
                isAntiAlias = true
            },
            titleRed = Paint().apply {
                color = COLOR_RECEIPT_NUMBER_RED
                textSize = 11.5f
                typeface = poppinsBold
                isAntiAlias = true
            },
            tableBorder = Paint().apply {
                color = Color.BLACK
                strokeWidth = 0.75f
                style = Paint.Style.STROKE
                isAntiAlias = true
            },
            headerBg = Paint().apply {
                color = COLOR_RECEIPT_HEADER_BG
                style = Paint.Style.FILL
                isAntiAlias = true
            },
            infoLabelBold = Paint().apply {
                color = Color.BLACK
                textSize = 9.0f
                typeface = poppinsBold
                isAntiAlias = true
            },
            infoValue = Paint().apply {
                color = Color.BLACK
                textSize = 9.0f
                typeface = poppinsRegular
                isAntiAlias = true
            },
            dateBold = Paint().apply {
                color = Color.BLACK
                textSize = 9.0f
                typeface = poppinsBold
                textAlign = Paint.Align.RIGHT
                isAntiAlias = true
            },
            columnHeader = Paint().apply {
                color = Color.BLACK
                textSize = 8.8f
                typeface = poppinsRegular
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            },
            cellText = Paint().apply {
                color = Color.BLACK
                textSize = 8.4f
                typeface = poppinsRegular
                isAntiAlias = true
            },
            cellTextCenter = Paint().apply {
                color = Color.BLACK
                textSize = 8.4f
                typeface = poppinsRegular
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            },
            cellTextRight = Paint().apply {
                color = Color.BLACK
                textSize = 8.4f
                typeface = poppinsRegular
                textAlign = Paint.Align.RIGHT
                isAntiAlias = true
            },
            totalLabelBold = Paint().apply {
                color = Color.BLACK
                textSize = 9.0f
                typeface = poppinsBold
                textAlign = Paint.Align.RIGHT
                isAntiAlias = true
            },
            totalValueBold = Paint().apply {
                color = Color.BLACK
                textSize = 9.0f
                typeface = poppinsBold
                textAlign = Paint.Align.RIGHT
                isAntiAlias = true
            },
            pageNumber = Paint().apply {
                color = COLOR_TEXT_SECONDARY
                textSize = 7.5f
                typeface = poppinsRegular
                textAlign = Paint.Align.RIGHT
                isAntiAlias = true
            }
        )
    }

    private fun computeReceiptPageMetrics(
        pageWidth: Int,
        pageHeight: Int,
        marginH: Float,
        marginTop: Float,
        marginBottom: Float,
        headerScale: Float,
        receipt: ReceiptWithDetailsModel,
        paints: ReceiptPaints
    ): ReceiptPageMetrics {
        val headerLayout = measureClinicHeaderLayout(
            pageWidth = pageWidth,
            marginHorizontal = marginH,
            startY = marginTop,
            scale = headerScale,
            logoConfig = receiptHeaderLogoConfig
        )

        val titleBaselineY = headerLayout.bottomY + 14f
        val tableTop = titleBaselineY + 6f
        val tableBottom = pageHeight - marginBottom
        val tableLeft = marginH
        val tableRight = pageWidth - marginH
        val tableWidth = tableRight - tableLeft

        // Proporciones de la tabla: CANT. (~13%), DESCRIPCIÓN (~67%), VALOR (~20%)
        val col1Right = tableLeft + (tableWidth * 0.13f)
        val col2Right = tableRight - (tableWidth * 0.20f)
        val descriptionTextMaxWidth =
            ((col2Right - col1Right) - (RECEIPT_CELL_PADDING_H * 2f)).coerceAtLeast(80f)

        // Medición dinámica de la fila Nombre + Fecha (si el nombre es muy largo, hace wrap)
        val nameLabel = "Nombre: "
        val nameLabelWidth = paints.infoLabelBold.measureText(nameLabel)
        val dateText = receipt.receipt.formattedCreatedAt.trim()
        val dateWidth = if (dateText.isNotEmpty()) paints.dateBold.measureText(dateText) else 0f
        val gapBeforeDate = if (dateText.isNotEmpty()) 10f else 0f

        val nameValueStartX = tableLeft + RECEIPT_CELL_PADDING_H + nameLabelWidth
        val maxNameWidth =
            ((tableRight - RECEIPT_CELL_PADDING_H - dateWidth - gapBeforeDate) - nameValueStartX)
                .coerceAtLeast(60f)

        val wrappedNameLines = splitTextIntoLines(
            text = receipt.clientOrCustomerName.trim(),
            paint = paints.infoValue,
            maxWidth = maxNameWidth
        ).ifEmpty { listOf("") }

        val nameRowHeight = if (wrappedNameLines.size <= 1) {
            RECEIPT_INFO_ROW_MIN_HEIGHT
        } else {
            (wrappedNameLines.size * RECEIPT_TEXT_LINE_HEIGHT) + (RECEIPT_ROW_PADDING_V * 2f)
        }

        val addressRowTop = tableTop + nameRowHeight
        val columnHeaderTop = addressRowTop + RECEIPT_INFO_ROW_MIN_HEIGHT
        val bodyTop = columnHeaderTop + RECEIPT_HEADER_ROW_HEIGHT
        val availableTableBodyHeight = (tableBottom - bodyTop).coerceAtLeast(40f)

        return ReceiptPageMetrics(
            pageWidth = pageWidth,
            pageHeight = pageHeight,
            marginH = marginH,
            marginTop = marginTop,
            headerScale = headerScale,
            titleBaselineY = titleBaselineY,
            tableLeft = tableLeft,
            tableTop = tableTop,
            tableRight = tableRight,
            tableBottom = tableBottom,
            col1Right = col1Right,
            col2Right = col2Right,
            descriptionTextMaxWidth = descriptionTextMaxWidth,
            nameLabel = nameLabel,
            nameValueStartX = nameValueStartX,
            wrappedNameLines = wrappedNameLines,
            dateText = dateText,
            nameRowHeight = nameRowHeight,
            addressRowTop = addressRowTop,
            columnHeaderTop = columnHeaderTop,
            bodyTop = bodyTop,
            availableTableBodyHeight = availableTableBodyHeight
        )
    }

    private fun measureReceiptRows(
        items: List<ReceiptItemWithDetailsModel>,
        descriptionMaxWidth: Float,
        paintText: Paint
    ): List<MeasuredReceiptRow> {
        return items.map { itemWithDetails ->
            val description = buildReceiptItemDescription(itemWithDetails)
            val lines = splitTextIntoLines(description, paintText, descriptionMaxWidth)
                .ifEmpty { listOf("") }

            val rowHeight = if (lines.size <= 1) {
                RECEIPT_ITEM_ROW_MIN_HEIGHT
            } else {
                maxOf(
                    RECEIPT_ITEM_ROW_MIN_HEIGHT,
                    (lines.size * RECEIPT_TEXT_LINE_HEIGHT) + (RECEIPT_ROW_PADDING_V * 2f)
                )
            }

            MeasuredReceiptRow(
                quantityText = formatReceiptQuantity(itemWithDetails.item.quantity),
                descriptionLines = lines,
                valueText = formatReceiptAmount(
                    amount = itemWithDetails.item.subtotal,
                    includeCurrency = true
                ),
                rowHeight = rowHeight
            )
        }
    }

    private fun buildReceiptItemDescription(itemWithDetails: ReceiptItemWithDetailsModel): String {
        val baseName = itemWithDetails.itemName.trim()
        return if (itemWithDetails.item.isProduct) {
            val unitName = itemWithDetails.product?.unitType?.name?.trim().orEmpty()
            if (unitName.isNotEmpty()) "$baseName ($unitName)" else baseName
        } else {
            baseName
        }
    }

    private fun buildReceiptSummaryRows(receipt: ReceiptWithDetailsModel): List<ReceiptSummaryRow> {
        val rows = mutableListOf<ReceiptSummaryRow>()

        if (receipt.receipt.discount > 0.0) {
            rows.add(
                ReceiptSummaryRow(
                    label = "DESCUENTO Q.",
                    value = "-${formatReceiptAmount(receipt.receipt.discount, includeCurrency = false)}",
                    isBold = false,
                    height = RECEIPT_ITEM_ROW_MIN_HEIGHT
                )
            )
        }

        if (receipt.receipt.tax > 0.0) {
            rows.add(
                ReceiptSummaryRow(
                    label = "IMPUESTO Q.",
                    value = formatReceiptAmount(receipt.receipt.tax, includeCurrency = false),
                    isBold = false,
                    height = RECEIPT_ITEM_ROW_MIN_HEIGHT
                )
            )
        }

        rows.add(
            ReceiptSummaryRow(
                label = "TOTAL Q.",
                value = formatReceiptAmount(receipt.receipt.total, includeCurrency = false),
                isBold = true,
                height = RECEIPT_TOTAL_ROW_HEIGHT
            )
        )

        return rows
    }

    private fun paginateSalesReceiptRows(
        rows: List<MeasuredReceiptRow>,
        maxBodyHeight: Float,
        totalSummaryHeight: Float
    ): List<List<MeasuredReceiptRow>> {
        val pages = mutableListOf<List<MeasuredReceiptRow>>()
        var currentPage = mutableListOf<MeasuredReceiptRow>()
        var usedHeight = 0f

        for (row in rows) {
            if (currentPage.isNotEmpty() && usedHeight + row.rowHeight > maxBodyHeight) {
                pages.add(currentPage)
                currentPage = mutableListOf()
                usedHeight = 0f
            }
            currentPage.add(row)
            usedHeight += row.rowHeight
        }

        // Asegurar espacio suficiente para el bloque TOTAL Q. en la última página
        if (currentPage.isNotEmpty() && usedHeight + totalSummaryHeight > maxBodyHeight) {
            pages.add(currentPage)
            currentPage = mutableListOf()
        }

        if (currentPage.isNotEmpty() || pages.isEmpty()) {
            pages.add(currentPage)
        }

        return pages
    }

    private fun drawSalesReceiptPage(
        canvas: Canvas,
        receipt: ReceiptWithDetailsModel,
        metrics: ReceiptPageMetrics,
        rows: List<MeasuredReceiptRow>,
        summaryRows: List<ReceiptSummaryRow>,
        paints: ReceiptPaints,
        pageNumber: Int,
        totalPages: Int
    ) {
        // 1. Encabezado con logo horizontal a la izquierda y contacto a la derecha
        drawClinicHeader(
            canvas = canvas,
            pageWidth = metrics.pageWidth,
            marginHorizontal = metrics.marginH,
            startY = metrics.marginTop,
            scale = metrics.headerScale,
            logoConfig = receiptHeaderLogoConfig
        )

        // 2. Título centrado: "RECIBO " (negro) + "NO. 00000593" (rojo)
        val titlePrefix = "RECIBO "
        val receiptNumberText = "NO. ${receipt.receipt.receiptNumber.toString().padStart(8, '0')}"
        val prefixWidth = paints.titleBlack.measureText(titlePrefix)
        val totalTitleWidth = prefixWidth + paints.titleRed.measureText(receiptNumberText)
        val titleStartX = (metrics.pageWidth - totalTitleWidth) / 2f

        canvas.drawText(titlePrefix, titleStartX, metrics.titleBaselineY, paints.titleBlack)
        canvas.drawText(
            receiptNumberText,
            titleStartX + prefixWidth,
            metrics.titleBaselineY,
            paints.titleRed
        )

        // 3. Fila 1: Nombre (multilínea si es largo) + Fecha alineada a la derecha
        val nameRowBottom = metrics.tableTop + metrics.nameRowHeight
        val nameFirstBaselineY = if (metrics.wrappedNameLines.size <= 1) {
            getCenteredBaselineY(metrics.tableTop, nameRowBottom, paints.infoLabelBold)
        } else {
            metrics.tableTop + RECEIPT_ROW_PADDING_V - paints.infoLabelBold.fontMetrics.ascent
        }

        canvas.drawText(
            metrics.nameLabel,
            metrics.tableLeft + RECEIPT_CELL_PADDING_H,
            nameFirstBaselineY,
            paints.infoLabelBold
        )

        metrics.wrappedNameLines.forEachIndexed { idx, line ->
            canvas.drawText(
                line,
                metrics.nameValueStartX,
                nameFirstBaselineY + (idx * RECEIPT_TEXT_LINE_HEIGHT),
                paints.infoValue
            )
        }

        if (metrics.dateText.isNotEmpty()) {
            canvas.drawText(
                metrics.dateText,
                metrics.tableRight - RECEIPT_CELL_PADDING_H,
                nameFirstBaselineY,
                paints.dateBold
            )
        }

        canvas.drawLine(
            metrics.tableLeft,
            nameRowBottom,
            metrics.tableRight,
            nameRowBottom,
            paints.tableBorder
        )

        // 4. Fila 2: Dirección fija "San Lucas Tolimán"
        val addressRowBottom = metrics.addressRowTop + RECEIPT_INFO_ROW_MIN_HEIGHT
        val addressBaselineY = getCenteredBaselineY(
            metrics.addressRowTop,
            addressRowBottom,
            paints.infoLabelBold
        )
        canvas.drawText(
            "Dirección: $RECEIPT_ADDRESS",
            metrics.tableLeft + RECEIPT_CELL_PADDING_H,
            addressBaselineY,
            paints.infoLabelBold
        )
        canvas.drawLine(
            metrics.tableLeft,
            addressRowBottom,
            metrics.tableRight,
            addressRowBottom,
            paints.tableBorder
        )

        // 5. Fila 3: Cabecera de columnas con fondo verde suave
        val headerBottom = metrics.columnHeaderTop + RECEIPT_HEADER_ROW_HEIGHT
        canvas.drawRect(
            metrics.tableLeft,
            metrics.columnHeaderTop,
            metrics.tableRight,
            headerBottom,
            paints.headerBg
        )

        val headerBaselineY = getCenteredBaselineY(
            metrics.columnHeaderTop,
            headerBottom,
            paints.columnHeader
        )
        canvas.drawText(
            "CANT.",
            (metrics.tableLeft + metrics.col1Right) / 2f,
            headerBaselineY,
            paints.columnHeader
        )
        canvas.drawText(
            "DESCRIPCIÓN",
            (metrics.col1Right + metrics.col2Right) / 2f,
            headerBaselineY,
            paints.columnHeader
        )
        canvas.drawText(
            "VALOR",
            (metrics.col2Right + metrics.tableRight) / 2f,
            headerBaselineY,
            paints.columnHeader
        )
        canvas.drawLine(
            metrics.tableLeft,
            headerBottom,
            metrics.tableRight,
            headerBottom,
            paints.tableBorder
        )

        // 6. Filas de productos y servicios
        val summaryTotalHeight = summaryRows.sumOf { it.height.toDouble() }.toFloat()
        val summaryStartY = metrics.tableBottom - summaryTotalHeight
        var currentY = metrics.bodyTop

        rows.forEach { row ->
            val rowBottom = currentY + row.rowHeight
            val firstBaselineY = if (row.descriptionLines.size <= 1) {
                getCenteredBaselineY(currentY, rowBottom, paints.cellText)
            } else {
                currentY + RECEIPT_ROW_PADDING_V - paints.cellText.fontMetrics.ascent
            }

            // CANT.
            canvas.drawText(
                row.quantityText,
                (metrics.tableLeft + metrics.col1Right) / 2f,
                firstBaselineY,
                paints.cellTextCenter
            )

            // DESCRIPCIÓN (con soporte multilínea)
            row.descriptionLines.forEachIndexed { idx, line ->
                canvas.drawText(
                    line,
                    metrics.col1Right + RECEIPT_CELL_PADDING_H,
                    firstBaselineY + (idx * RECEIPT_TEXT_LINE_HEIGHT),
                    paints.cellText
                )
            }

            // VALOR
            canvas.drawText(
                row.valueText,
                metrics.tableRight - RECEIPT_CELL_PADDING_H,
                firstBaselineY,
                paints.cellTextRight
            )

            canvas.drawLine(
                metrics.tableLeft,
                rowBottom,
                metrics.tableRight,
                rowBottom,
                paints.tableBorder
            )
            currentY = rowBottom
        }

        // 7. Filas vacías de relleno para mantener el formato de talonario hasta el pie de tabla
        val remainingHeight = summaryStartY - currentY
        if (remainingHeight >= 10f) {
            val fillerCount = (remainingHeight / RECEIPT_ITEM_ROW_MIN_HEIGHT).toInt().coerceAtLeast(1)
            val fillerHeight = remainingHeight / fillerCount
            repeat(fillerCount) { index ->
                val lineY = if (index == fillerCount - 1) summaryStartY else currentY + fillerHeight
                canvas.drawLine(
                    metrics.tableLeft,
                    lineY,
                    metrics.tableRight,
                    lineY,
                    paints.tableBorder
                )
                currentY = lineY
            }
        } else if (summaryRows.isNotEmpty() && currentY < summaryStartY) {
            canvas.drawLine(
                metrics.tableLeft,
                summaryStartY,
                metrics.tableRight,
                summaryStartY,
                paints.tableBorder
            )
        }

        // 8. Bloque de totales (Descuento/Impuesto opcionales + TOTAL Q.)
        var summaryY = summaryStartY
        summaryRows.forEachIndexed { index, summary ->
            val rowBottom = if (index == summaryRows.lastIndex) {
                metrics.tableBottom
            } else {
                summaryY + summary.height
            }

            val labelPaint = if (summary.isBold) paints.totalLabelBold else paints.cellTextRight
            val valuePaint = if (summary.isBold) paints.totalValueBold else paints.cellTextRight
            val baselineY = getCenteredBaselineY(summaryY, rowBottom, labelPaint)

            canvas.drawText(
                summary.label,
                metrics.col2Right - RECEIPT_CELL_PADDING_H,
                baselineY,
                labelPaint
            )
            canvas.drawText(
                summary.value,
                metrics.tableRight - RECEIPT_CELL_PADDING_H,
                baselineY,
                valuePaint
            )

            if (index < summaryRows.lastIndex) {
                canvas.drawLine(
                    metrics.tableLeft,
                    rowBottom,
                    metrics.tableRight,
                    rowBottom,
                    paints.tableBorder
                )
            }
            summaryY = rowBottom
        }

        // 9. Líneas verticales de columnas (desde la cabecera verde hasta el borde inferior)
        canvas.drawLine(
            metrics.col1Right,
            metrics.columnHeaderTop,
            metrics.col1Right,
            metrics.tableBottom,
            paints.tableBorder
        )
        canvas.drawLine(
            metrics.col2Right,
            metrics.columnHeaderTop,
            metrics.col2Right,
            metrics.tableBottom,
            paints.tableBorder
        )

        // 10. Borde exterior completo del cuadro
        canvas.drawRect(
            metrics.tableLeft,
            metrics.tableTop,
            metrics.tableRight,
            metrics.tableBottom,
            paints.tableBorder
        )

        // 11. Indicador de paginación solo si supera 1 página de media carta
        if (totalPages > 1) {
            canvas.drawText(
                "Página $pageNumber de $totalPages",
                metrics.tableRight,
                metrics.tableBottom + 9.5f,
                paints.pageNumber
            )
        }
    }

    // =========================================================================
    // MAQUETACIÓN Y PAGINACIÓN DE RECETA
    // =========================================================================

    private fun buildReceiptPages(
        prescription: PrescriptionWithDetailsModel,
        contentWidth: Float,
        maxContentHeight: Float,
        paintMedName: Paint,
        paintMedInstructions: Paint,
        paintNotesBody: Paint
    ): List<List<ReceiptBlock>> {
        val pages = mutableListOf<MutableList<ReceiptBlock>>()
        var currentPage = mutableListOf<ReceiptBlock>()
        var usedHeight = 0f

        fun startNewPage() {
            if (currentPage.isNotEmpty()) {
                pages.add(currentPage)
                currentPage = mutableListOf()
                usedHeight = 0f
            }
        }

        val textMaxWidth = (contentWidth - MED_NUMBER_INDENT).coerceAtLeast(80f)

        prescription.items.forEachIndexed { index, itemWithDetails ->
            val number = index + 1
            val titleLines = splitTextIntoLines(itemWithDetails.displayName, paintMedName, textMaxWidth)

            val instructionsRaw = itemWithDetails.item.instructions.trim()
            val allInstructionLines = if (instructionsRaw.isNotEmpty()) {
                splitTextIntoLines(instructionsRaw, paintMedInstructions, textMaxWidth)
            } else {
                listOf("Según indicación médica.")
            }

            val headerHeight = (titleLines.size * MED_TITLE_LINE_HEIGHT) + MED_TITLE_TO_INSTRUCTION_GAP
            val totalBlockHeight = headerHeight +
                    (allInstructionLines.size * MED_INSTRUCTION_LINE_HEIGHT) +
                    MED_BOTTOM_SPACING

            if (usedHeight + totalBlockHeight <= maxContentHeight) {
                currentPage.add(
                    ReceiptBlock.Medication(
                        number = number,
                        titleLines = titleLines,
                        instructionLines = allInstructionLines,
                        isContinuation = false
                    )
                )
                usedHeight += totalBlockHeight
            } else if (totalBlockHeight <= maxContentHeight) {
                startNewPage()
                currentPage.add(
                    ReceiptBlock.Medication(
                        number = number,
                        titleLines = titleLines,
                        instructionLines = allInstructionLines,
                        isContinuation = false
                    )
                )
                usedHeight += totalBlockHeight
            } else {
                var lineCursor = 0
                var firstChunk = true

                while (lineCursor < allInstructionLines.size) {
                    val chunkHeaderHeight = if (firstChunk) headerHeight else 0f
                    val availableForLines = maxContentHeight - usedHeight - chunkHeaderHeight - MED_BOTTOM_SPACING
                    val linesThatFit = (availableForLines / MED_INSTRUCTION_LINE_HEIGHT).toInt()

                    if (linesThatFit <= 0) {
                        startNewPage()
                        continue
                    }

                    val nextCursor = minOf(lineCursor + linesThatFit, allInstructionLines.size)
                    val chunkLines = allInstructionLines.subList(lineCursor, nextCursor)

                    currentPage.add(
                        ReceiptBlock.Medication(
                            number = number,
                            titleLines = if (firstChunk) titleLines else emptyList(),
                            instructionLines = chunkLines,
                            isContinuation = !firstChunk
                        )
                    )
                    usedHeight += chunkHeaderHeight +
                            (chunkLines.size * MED_INSTRUCTION_LINE_HEIGHT) +
                            MED_BOTTOM_SPACING
                    lineCursor = nextCursor
                    firstChunk = false
                }
            }
        }

        val notesText = prescription.prescription.generalNotes.trim()
        if (notesText.isNotEmpty()) {
            val notesPaddingH = 10f
            val notesInnerWidth = (contentWidth - (notesPaddingH * 2) - 4f).coerceAtLeast(80f)
            val allNotesLines = splitTextIntoLines(notesText, paintNotesBody, notesInnerWidth)

            val fullNotesHeight = NOTES_TOP_MARGIN +
                    (NOTES_PADDING_V * 2f) +
                    NOTES_TITLE_HEIGHT +
                    (allNotesLines.size * NOTES_LINE_HEIGHT) +
                    NOTES_BOTTOM_MARGIN

            if (usedHeight + fullNotesHeight <= maxContentHeight) {
                currentPage.add(
                    ReceiptBlock.GeneralNotes(
                        lines = allNotesLines,
                        showHeader = true
                    )
                )
            } else if (fullNotesHeight <= maxContentHeight) {
                startNewPage()
                currentPage.add(
                    ReceiptBlock.GeneralNotes(
                        lines = allNotesLines,
                        showHeader = true
                    )
                )
            } else {
                var lineCursor = 0
                var firstChunk = true

                while (lineCursor < allNotesLines.size) {
                    val headerH = if (firstChunk) NOTES_TITLE_HEIGHT else 0f
                    val available = maxContentHeight -
                            usedHeight -
                            NOTES_TOP_MARGIN -
                            (NOTES_PADDING_V * 2f) -
                            headerH -
                            NOTES_BOTTOM_MARGIN
                    val linesFit = (available / NOTES_LINE_HEIGHT).toInt()

                    if (linesFit <= 0) {
                        startNewPage()
                        continue
                    }

                    val nextCursor = minOf(lineCursor + linesFit, allNotesLines.size)
                    val chunk = allNotesLines.subList(lineCursor, nextCursor)

                    currentPage.add(
                        ReceiptBlock.GeneralNotes(
                            lines = chunk,
                            showHeader = firstChunk
                        )
                    )
                    usedHeight += NOTES_TOP_MARGIN +
                            (NOTES_PADDING_V * 2f) +
                            headerH +
                            (chunk.size * NOTES_LINE_HEIGHT) +
                            NOTES_BOTTOM_MARGIN
                    lineCursor = nextCursor
                    firstChunk = false
                }
            }
        }

        if (currentPage.isNotEmpty() || pages.isEmpty()) {
            pages.add(currentPage)
        }

        return pages
    }

    private fun drawMedicationBlock(
        canvas: Canvas,
        block: ReceiptBlock.Medication,
        startX: Float,
        startY: Float,
        paintNumber: Paint,
        paintName: Paint,
        paintInstructions: Paint
    ): Float {
        var y = startY

        if (!block.isContinuation) {
            val firstBaselineY = y + paintName.textSize
            canvas.drawText("${block.number}.", startX, firstBaselineY, paintNumber)

            var titleY = firstBaselineY
            block.titleLines.forEach { line ->
                canvas.drawText(line, startX + MED_NUMBER_INDENT, titleY, paintName)
                titleY += MED_TITLE_LINE_HEIGHT
            }

            y += (block.titleLines.size * MED_TITLE_LINE_HEIGHT) + MED_TITLE_TO_INSTRUCTION_GAP
        }

        var instrY = y + paintInstructions.textSize
        block.instructionLines.forEach { line ->
            canvas.drawText(line, startX + MED_NUMBER_INDENT, instrY, paintInstructions)
            instrY += MED_INSTRUCTION_LINE_HEIGHT
        }

        return y + (block.instructionLines.size * MED_INSTRUCTION_LINE_HEIGHT) + MED_BOTTOM_SPACING
    }

    private fun drawGeneralNotesBlock(
        canvas: Canvas,
        block: ReceiptBlock.GeneralNotes,
        startX: Float,
        endX: Float,
        startY: Float,
        paintAccent: Paint,
        paintTitle: Paint,
        paintBody: Paint
    ): Float {
        val titleHeight = if (block.showHeader) NOTES_TITLE_HEIGHT else 0f
        val boxTop = startY + NOTES_TOP_MARGIN
        val boxHeight = (NOTES_PADDING_V * 2f) + titleHeight + (block.lines.size * NOTES_LINE_HEIGHT)
        val boxRect = RectF(startX, boxTop, endX, boxTop + boxHeight)

        val accentRect = RectF(boxRect.left, boxRect.top, boxRect.left + 3f, boxRect.bottom)
        canvas.drawRoundRect(accentRect, 2f, 2f, paintAccent)

        val textX = startX + 10f
        var textY = boxTop + NOTES_PADDING_V

        if (block.showHeader) {
            canvas.drawText("Notas Generales:", textX, textY + paintTitle.textSize, paintTitle)
            textY += titleHeight
        }

        var bodyY = textY + paintBody.textSize
        block.lines.forEach { line ->
            canvas.drawText(line, textX, bodyY, paintBody)
            bodyY += NOTES_LINE_HEIGHT
        }

        return boxTop + boxHeight + NOTES_BOTTOM_MARGIN
    }

    // =========================================================================
    // UTILIDADES
    // =========================================================================

    private fun loadFontOrFallback(@FontRes fontResId: Int, fallback: Typeface): Typeface {
        return runCatching { ResourcesCompat.getFont(context, fontResId) }.getOrNull() ?: fallback
    }

    private fun getCenteredBaselineY(top: Float, bottom: Float, paint: Paint): Float {
        val fm = paint.fontMetrics
        return ((top + bottom) / 2f) - ((fm.ascent + fm.descent) / 2f)
    }

    private fun formatReceiptQuantity(quantity: Double): String {
        return if (quantity % 1.0 == 0.0) {
            quantity.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", quantity).trimEnd('0').trimEnd('.')
        }
    }

    private fun formatReceiptAmount(amount: Double, includeCurrency: Boolean): String {
        val formatted = String.format(Locale.US, "%,.2f", amount)
        return if (includeCurrency) "Q $formatted" else formatted
    }

    /**
     * Divide texto en líneas respetando saltos manuales (\n) y palabras muy largas sin espacios.
     */
    private fun splitTextIntoLines(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (text.isEmpty() || maxWidth <= 0f) return emptyList()

        val result = mutableListOf<String>()
        val paragraphs = text.split("\n")

        for (paragraph in paragraphs) {
            if (paragraph.isBlank()) {
                result.add("")
                continue
            }

            val words = paragraph.trim().split(Regex("\\s+"))
            var currentLine = ""

            for (word in words) {
                val testLine = if (currentLine.isEmpty()) word else "$currentLine $word"
                if (paint.measureText(testLine) <= maxWidth) {
                    currentLine = testLine
                } else {
                    if (currentLine.isNotEmpty()) {
                        result.add(currentLine)
                    }
                    if (paint.measureText(word) > maxWidth) {
                        var remaining = word
                        while (remaining.isNotEmpty()) {
                            val count = paint.breakText(remaining, true, maxWidth, null).coerceAtLeast(1)
                            if (count < remaining.length) {
                                result.add(remaining.substring(0, count))
                                remaining = remaining.substring(count)
                            } else {
                                currentLine = remaining
                                remaining = ""
                            }
                        }
                    } else {
                        currentLine = word
                    }
                }
            }

            if (currentLine.isNotEmpty()) {
                result.add(currentLine)
            }
        }

        return result
    }

    private data class HeaderLogoConfig(
        @param:DrawableRes val logoResId: Int,
        val maxWidthFraction: Float,
        val maxWidthCap: Float,
        val maxHeight: Float,
        val minGapBetweenColumns: Float = 12f
    )

    private data class ClinicContactItem(
        @param:DrawableRes val iconResId: Int,
        val text: String
    )

    private data class MeasuredContactItem(
        val item: ClinicContactItem,
        val lines: List<String>,
        val blockHeight: Float
    )

    private data class ClinicHeaderLayout(
        val logoWidth: Float,
        val logoHeight: Float,
        val infoStartX: Float,
        val iconSize: Float,
        val iconTextGap: Float,
        val lineHeight: Float,
        val itemGap: Float,
        val totalInfoHeight: Float,
        val headerHeight: Float,
        val bottomY: Float,
        val paintInfoText: Paint,
        val measuredItems: List<MeasuredContactItem>
    )

    private data class ReceiptPaints(
        val titleBlack: Paint,
        val titleRed: Paint,
        val tableBorder: Paint,
        val headerBg: Paint,
        val infoLabelBold: Paint,
        val infoValue: Paint,
        val dateBold: Paint,
        val columnHeader: Paint,
        val cellText: Paint,
        val cellTextCenter: Paint,
        val cellTextRight: Paint,
        val totalLabelBold: Paint,
        val totalValueBold: Paint,
        val pageNumber: Paint
    )

    private data class ReceiptPageMetrics(
        val pageWidth: Int,
        val pageHeight: Int,
        val marginH: Float,
        val marginTop: Float,
        val headerScale: Float,
        val titleBaselineY: Float,
        val tableLeft: Float,
        val tableTop: Float,
        val tableRight: Float,
        val tableBottom: Float,
        val col1Right: Float,
        val col2Right: Float,
        val descriptionTextMaxWidth: Float,
        val nameLabel: String,
        val nameValueStartX: Float,
        val wrappedNameLines: List<String>,
        val dateText: String,
        val nameRowHeight: Float,
        val addressRowTop: Float,
        val columnHeaderTop: Float,
        val bodyTop: Float,
        val availableTableBodyHeight: Float
    )

    private data class MeasuredReceiptRow(
        val quantityText: String,
        val descriptionLines: List<String>,
        val valueText: String,
        val rowHeight: Float
    )

    private data class ReceiptSummaryRow(
        val label: String,
        val value: String,
        val isBold: Boolean,
        val height: Float
    )

    private sealed interface ReceiptBlock {
        data class Medication(
            val number: Int,
            val titleLines: List<String>,
            val instructionLines: List<String>,
            val isContinuation: Boolean
        ) : ReceiptBlock

        data class GeneralNotes(
            val lines: List<String>,
            val showHeader: Boolean
        ) : ReceiptBlock
    }
}