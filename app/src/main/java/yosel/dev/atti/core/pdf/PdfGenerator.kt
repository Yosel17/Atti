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
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import yosel.dev.atti.R
import yosel.dev.atti.core.models.model.PrescriptionItemWithDetailsModel
import yosel.dev.atti.core.models.model.PrescriptionWithDetailsModel
import javax.inject.Inject
import kotlin.math.ceil

class PdfGenerator @Inject constructor(
    @param:ApplicationContext private val context: Context
) {

    // Configuración de página: Media Carta Vertical (5.5" x 8.5" a 72 DPI)
    private val HALF_LETTER_WIDTH = 396
    private val HALF_LETTER_HEIGHT = 612

    // Márgenes base para Media Carta
    private val MARGIN_H = 20f
    private val MARGIN_TOP = 16f
    private val MARGIN_BOTTOM = 16f

    // Paleta de colores Clínica Veterinaria Atti
    private val COLOR_TEAL = Color.rgb(0, 158, 142)          // #009E8E
    private val COLOR_LIME = Color.rgb(142, 214, 0)          // #8ED600
    private val COLOR_TEXT_DARK = Color.rgb(45, 55, 60)      // Texto principal
    private val COLOR_TEXT_SECONDARY = Color.rgb(85, 95, 100)// Instrucciones / subtítulos
    private val COLOR_DIVIDER = Color.rgb(220, 232, 230)     // Separadores sutiles
    private val COLOR_NOTES_BG = Color.rgb(240, 249, 248)    // Fondo suave Notas Generales
    private val COLOR_BADGE_BG = Color.rgb(230, 245, 243)    // Fondo etiqueta cantidad

    // Opacidad de la marca de agua (0-255). Cambia a 255 si tu PNG ya trae transparencia aplicada.
    private val WATERMARK_ALPHA = 50

    // Recursos gráficos en res/drawable (reemplaza por los nombres exactos que agregues)
    @DrawableRes private val LOGO_RES_ID = R.drawable.logo_atti
    @DrawableRes private val WATERMARK_RES_ID = R.drawable.logo_atti

    private val clinicContactItems = listOf(
        ClinicContactItem(
            iconResId = R.drawable.ic_phone,
            circleColor = COLOR_TEAL,
            text = "+502 3206 3877"
        ),
        ClinicContactItem(
            iconResId = R.drawable.ic_facebook,
            circleColor = COLOR_LIME,
            text = "Clínica Veterinaria Atti"
        ),
        ClinicContactItem(
            iconResId = R.drawable.ic_instagram,
            circleColor = COLOR_TEAL,
            text = "@atti_vet"
        ),
        ClinicContactItem(
            iconResId = R.drawable.ic_location,
            circleColor = COLOR_LIME,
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
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }

        val paintDate = Paint().apply {
            color = COLOR_TEXT_SECONDARY
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
            isAntiAlias = true
        }

        val paintMedNumber = Paint().apply {
            color = COLOR_TEAL
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }

        val paintMedName = Paint().apply {
            color = COLOR_TEXT_DARK
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }

        val paintMedInstructions = Paint().apply {
            color = COLOR_TEXT_SECONDARY
            textSize = 8.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            isAntiAlias = true
        }

        val paintQuantityBadgeText = Paint().apply {
            color = COLOR_TEAL
            textSize = 7.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }

        val paintQuantityBadgeBg = Paint().apply {
            color = COLOR_BADGE_BG
            style = Paint.Style.FILL
            isAntiAlias = true
        }

        val paintNotesBg = Paint().apply {
            color = COLOR_NOTES_BG
            style = Paint.Style.FILL
            isAntiAlias = true
        }

        val paintNotesAccent = Paint().apply {
            color = COLOR_TEAL
            style = Paint.Style.FILL
            isAntiAlias = true
        }

        val paintNotesTitle = Paint().apply {
            color = COLOR_TEAL
            textSize = 8.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }

        val paintNotesBody = Paint().apply {
            color = COLOR_TEXT_DARK
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            isAntiAlias = true
        }

        val paintDivider = Paint().apply {
            color = COLOR_DIVIDER
            strokeWidth = 0.6f
            style = Paint.Style.STROKE
        }

        val paintPageNumber = Paint().apply {
            color = COLOR_TEXT_SECONDARY
            textSize = 7.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.LEFT
            isAntiAlias = true
        }

        return try {
            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                // Medidas geométricas del cuerpo en Media Carta
                val headerBottomY = measureClinicHeaderBottom(
                    pageWidth = HALF_LETTER_WIDTH,
                    marginHorizontal = MARGIN_H,
                    startY = MARGIN_TOP
                )
                val bannerHeight = 22f
                val bannerTop = headerBottomY + 8f
                val boxTop = bannerTop + bannerHeight + 5f
                val boxBottom = HALF_LETTER_HEIGHT - MARGIN_BOTTOM
                val boxRect = RectF(MARGIN_H, boxTop, HALF_LETTER_WIDTH - MARGIN_H, boxBottom)

                val innerPaddingH = 14f
                val contentLeft = boxRect.left + innerPaddingH
                val contentRight = boxRect.right - innerPaddingH
                val contentWidth = contentRight - contentLeft

                // Zona superior dentro del cuadro (Rp/ + Fecha)
                val subHeaderHeight = 22f
                val contentStartY = boxTop + 12f + subHeaderHeight

                // Zona inferior reservada para firma dentro del cuadro
                val signatureLineY = boxBottom - 26f
                val contentBottomLimit = signatureLineY - 18f
                val maxContentHeight = contentBottomLimit - contentStartY

                // Pre-cálculo y paginación de medicamentos y notas generales
                val pages = buildReceiptPages(
                    prescription = prescription,
                    contentWidth = contentWidth,
                    maxContentHeight = maxContentHeight,
                    paintMedName = paintMedName,
                    paintMedInstructions = paintMedInstructions,
                    paintQuantityBadgeText = paintQuantityBadgeText,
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

                    // 1. Encabezado reutilizable (Logo + Información de la clínica)
                    val actualHeaderBottom = drawClinicHeader(
                        canvas = canvas,
                        pageWidth = HALF_LETTER_WIDTH,
                        marginHorizontal = MARGIN_H,
                        startY = MARGIN_TOP
                    )

                    // 2. Barra de título verde azulado
                    drawTitleBanner(
                        canvas = canvas,
                        title = "Clínica Veterinaria Atti",
                        pageWidth = HALF_LETTER_WIDTH,
                        marginHorizontal = MARGIN_H,
                        startY = actualHeaderBottom + 8f,
                        bannerHeight = bannerHeight
                    )

                    // 3. Marca de agua (dibujada antes del texto y recortada al cuadro)
                    drawWatermark(canvas = canvas, clipRect = boxRect)

                    // 4. Borde principal del cuerpo
                    canvas.drawRect(boxRect, paintBorder)

                    // 5. Cabecera interna de la receta (Rp/ y Fecha)
                    val rpBaselineY = boxTop + 21f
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

                    // 6. Contenido paginado (Medicamentos y Notas Generales)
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
                                        endX = contentRight,
                                        startY = currentY,
                                        paintNumber = paintMedNumber,
                                        paintName = paintMedName,
                                        paintInstructions = paintMedInstructions,
                                        paintBadgeBg = paintQuantityBadgeBg,
                                        paintBadgeText = paintQuantityBadgeText
                                    )

                                    // Separador sutil entre medicamentos
                                    val nextBlock = blocks.getOrNull(blockIdx + 1)
                                    if (nextBlock is ReceiptBlock.Medication) {
                                        canvas.drawLine(
                                            contentLeft,
                                            currentY - 5f,
                                            contentRight,
                                            currentY - 5f,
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
                                        paintBg = paintNotesBg,
                                        paintAccent = paintNotesAccent,
                                        paintTitle = paintNotesTitle,
                                        paintBody = paintNotesBody
                                    )
                                }
                            }
                        }
                    }

                    // 7. Pie de página (Número de página si hay más de 1 + Firma)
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

    // =========================================================================
    // COMPONENTES REUTILIZABLES PARA FUTUROS PDFs DE ATTI
    // =========================================================================

    /**
     * Dibuja el encabezado estándar de Clínica Veterinaria Atti (Logo izquierda + Datos derecha).
     * Funciona en cualquier tamaño de página (Media Carta, Carta, etc.) y retorna la coordenada Y final.
     */
    private fun drawClinicHeader(
        canvas: Canvas,
        pageWidth: Int,
        marginHorizontal: Float,
        startY: Float
    ): Float {
        val contentWidth = pageWidth - (2 * marginHorizontal)
        val logoSlotWidth = (contentWidth * 0.36f).coerceAtMost(140f)
        val logoSlotHeight = 86f
        val gapBetweenColumns = 14f

        val infoStartX = marginHorizontal + logoSlotWidth + gapBetweenColumns
        val circleRadius = 7.2f
        val circleDiameter = circleRadius * 2f
        val textStartX = infoStartX + circleDiameter + 6f
        val maxInfoTextWidth = (pageWidth - marginHorizontal) - textStartX

        val paintInfoText = Paint().apply {
            color = COLOR_TEXT_DARK
            textSize = 9.0f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            isAntiAlias = true
        }

        val paintCircle = Paint().apply {
            style = Paint.Style.FILL
            isAntiAlias = true
        }

        val lineHeight = 11.5f
        val itemGap = 6.5f

        // Medimos los renglones de información para centrar verticalmente respecto al logo
        val measuredItems = clinicContactItems.map { item ->
            val lines = splitTextIntoLines(item.text, paintInfoText, maxInfoTextWidth)
            val blockHeight = maxOf(circleDiameter, lines.size * lineHeight)
            Triple(item, lines, blockHeight)
        }

        val totalInfoHeight = measuredItems.sumOf { it.third.toDouble() }.toFloat() +
                ((measuredItems.size - 1).coerceAtLeast(0) * itemGap)
        val headerHeight = maxOf(logoSlotHeight, totalInfoHeight)

        // 1. Logo PNG a la izquierda (manteniendo relación de aspecto)
        ContextCompat.getDrawable(context, LOGO_RES_ID)?.mutate()?.let { logo ->
            val intrinsicW = logo.intrinsicWidth.takeIf { it > 0 }?.toFloat() ?: logoSlotWidth
            val intrinsicH = logo.intrinsicHeight.takeIf { it > 0 }?.toFloat() ?: logoSlotHeight
            val scale = minOf(logoSlotWidth / intrinsicW, logoSlotHeight / intrinsicH)

            val drawW = (intrinsicW * scale).toInt()
            val drawH = (intrinsicH * scale).toInt()
            val logoLeft = (marginHorizontal + (logoSlotWidth - drawW) / 2f).toInt()
            val logoTop = (startY + (headerHeight - drawH) / 2f).toInt()

            logo.setBounds(logoLeft, logoTop, logoLeft + drawW, logoTop + drawH)
            logo.draw(canvas)
        }

        // 2. Información de contacto a la derecha
        var currentY = startY + (headerHeight - totalInfoHeight) / 2f
        val iconSize = (circleRadius * 1.25f).toInt()

        measuredItems.forEach { (item, lines, blockHeight) ->
            val circleCenterX = infoStartX + circleRadius
            val circleCenterY = currentY + circleRadius

            // Círculo de color (Verde azulado / Verde lima)
            paintCircle.color = item.circleColor
            canvas.drawCircle(circleCenterX, circleCenterY, circleRadius, paintCircle)

            // Vector del ícono centrado y pintado de blanco dentro del círculo
            ContextCompat.getDrawable(context, item.iconResId)?.mutate()?.let { icon ->
                icon.setTint(Color.WHITE)
                val halfIcon = iconSize / 2
                icon.setBounds(
                    (circleCenterX - halfIcon).toInt(),
                    (circleCenterY - halfIcon).toInt(),
                    (circleCenterX + halfIcon).toInt(),
                    (circleCenterY + halfIcon).toInt()
                )
                icon.draw(canvas)
            }

            // Texto alineado verticalmente con la primera línea del círculo
            var textY = currentY + circleRadius + (paintInfoText.textSize * 0.35f)
            lines.forEach { line ->
                canvas.drawText(line, textStartX, textY, paintInfoText)
                textY += lineHeight
            }

            currentY += blockHeight + itemGap
        }

        return startY + headerHeight
    }

    /**
     * Calcula la altura final del encabezado para planificar la paginación antes de dibujar.
     */
    private fun measureClinicHeaderBottom(
        pageWidth: Int,
        marginHorizontal: Float,
        startY: Float
    ): Float {
        val contentWidth = pageWidth - (2 * marginHorizontal)
        val logoSlotWidth = (contentWidth * 0.36f).coerceAtMost(140f)
        val logoSlotHeight = 86f
        val infoStartX = marginHorizontal + logoSlotWidth + 14f
        val circleDiameter = 14.4f
        val maxInfoTextWidth = (pageWidth - marginHorizontal) - (infoStartX + circleDiameter + 6f)

        val paintInfoText = Paint().apply {
            textSize = 9.0f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        val lineHeight = 11.5f
        val itemGap = 6.5f
        val totalInfoHeight = clinicContactItems.sumOf { item ->
            val lines = splitTextIntoLines(item.text, paintInfoText, maxInfoTextWidth)
            maxOf(circleDiameter, lines.size * lineHeight).toDouble()
        }.toFloat() + ((clinicContactItems.size - 1).coerceAtLeast(0) * itemGap)

        return startY + maxOf(logoSlotHeight, totalInfoHeight)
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
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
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

        // Ubicada en la zona inferior derecha, sobresaliendo levemente a la derecha como en el diseño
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
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
            isAntiAlias = true
        }

        val paintSigner = Paint().apply {
            color = Color.BLACK
            textSize = 8.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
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
    // MAQUETACIÓN Y PAGINACIÓN DE RECETA
    // =========================================================================

    private fun buildReceiptPages(
        prescription: PrescriptionWithDetailsModel,
        contentWidth: Float,
        maxContentHeight: Float,
        paintMedName: Paint,
        paintMedInstructions: Paint,
        paintQuantityBadgeText: Paint,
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

        val numberIndent = 18f
        val titleLineHeight = 12.5f
        val instructionLineHeight = 11.5f
        val medBottomSpacing = 11f

        // 1. Medir y distribuir medicamentos
        prescription.items.forEachIndexed { index, itemWithDetails ->
            val number = index + 1
            val quantityLabel = buildQuantityLabel(itemWithDetails)
            val badgeReservedWidth = if (quantityLabel != null) {
                paintQuantityBadgeText.measureText(quantityLabel) + 18f
            } else {
                0f
            }

            val titleMaxWidth = (contentWidth - numberIndent - badgeReservedWidth).coerceAtLeast(80f)
            val instructionMaxWidth = (contentWidth - numberIndent).coerceAtLeast(80f)

            val titleLines = splitTextIntoLines(itemWithDetails.displayName, paintMedName, titleMaxWidth)
            val instructionsRaw = itemWithDetails.item.instructions.trim()
            val allInstructionLines = if (instructionsRaw.isNotEmpty()) {
                splitTextIntoLines(instructionsRaw, paintMedInstructions, instructionMaxWidth)
            } else {
                listOf("Según indicación médica.")
            }

            val headerHeight = titleLines.size * titleLineHeight + 3f
            val totalBlockHeight = headerHeight + (allInstructionLines.size * instructionLineHeight) + medBottomSpacing

            if (usedHeight + totalBlockHeight <= maxContentHeight) {
                currentPage.add(
                    ReceiptBlock.Medication(
                        number = number,
                        titleLines = titleLines,
                        quantityLabel = quantityLabel,
                        instructionLines = allInstructionLines,
                        isContinuation = false
                    )
                )
                usedHeight += totalBlockHeight
            } else if (totalBlockHeight <= maxContentHeight) {
                // Cabe completo en una página nueva sin partir el medicamento
                startNewPage()
                currentPage.add(
                    ReceiptBlock.Medication(
                        number = number,
                        titleLines = titleLines,
                        quantityLabel = quantityLabel,
                        instructionLines = allInstructionLines,
                        isContinuation = false
                    )
                )
                usedHeight += totalBlockHeight
            } else {
                // Caso extremo: instrucciones más largas que una hoja completa -> dividir por líneas
                var lineCursor = 0
                var firstChunk = true

                while (lineCursor < allInstructionLines.size) {
                    val chunkHeaderHeight = if (firstChunk) headerHeight else 0f
                    val availableForLines = maxContentHeight - usedHeight - chunkHeaderHeight - medBottomSpacing
                    val linesThatFit = (availableForLines / instructionLineHeight).toInt()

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
                            quantityLabel = if (firstChunk) quantityLabel else null,
                            instructionLines = chunkLines,
                            isContinuation = !firstChunk
                        )
                    )
                    usedHeight += chunkHeaderHeight + (chunkLines.size * instructionLineHeight) + medBottomSpacing
                    lineCursor = nextCursor
                    firstChunk = false
                }
            }
        }

        // 2. Medir y distribuir Notas Generales (si existen)
        val notesText = prescription.prescription.generalNotes.trim()
        if (notesText.isNotEmpty()) {
            val notesPaddingH = 10f
            val notesInnerWidth = (contentWidth - (notesPaddingH * 2) - 4f).coerceAtLeast(80f)
            val allNotesLines = splitTextIntoLines(notesText, paintNotesBody, notesInnerWidth)

            val notesTopMargin = 6f
            val notesTitleHeight = 14f
            val notesLineHeight = 11.2f
            val notesVerticalPadding = 14f

            val fullNotesHeight = notesTopMargin + notesVerticalPadding + notesTitleHeight +
                    (allNotesLines.size * notesLineHeight)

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
                // Notas muy extensas: dividirlas en varias páginas
                var lineCursor = 0
                var firstChunk = true

                while (lineCursor < allNotesLines.size) {
                    val headerH = if (firstChunk) notesTitleHeight else 0f
                    val available = maxContentHeight - usedHeight - notesTopMargin - notesVerticalPadding - headerH
                    val linesFit = (available / notesLineHeight).toInt()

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
                    usedHeight += notesTopMargin + notesVerticalPadding + headerH + (chunk.size * notesLineHeight)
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
        endX: Float,
        startY: Float,
        paintNumber: Paint,
        paintName: Paint,
        paintInstructions: Paint,
        paintBadgeBg: Paint,
        paintBadgeText: Paint
    ): Float {
        val numberIndent = 18f
        val titleLineHeight = 12.5f
        val instructionLineHeight = 11.5f
        var y = startY

        if (!block.isContinuation) {
            // Numeral autoincrementable en negrita
            val firstBaselineY = y + paintName.textSize
            canvas.drawText("${block.number}.", startX, firstBaselineY, paintNumber)

            // Etiqueta de cantidad a la derecha (si aplica)
            block.quantityLabel?.let { label ->
                val textW = paintBadgeText.measureText(label)
                val badgeW = textW + 12f
                val badgeH = 13f
                val badgeLeft = endX - badgeW
                val badgeTop = y + 0.5f
                val badgeRect = RectF(badgeLeft, badgeTop, endX, badgeTop + badgeH)

                canvas.drawRoundRect(badgeRect, 4f, 4f, paintBadgeBg)
                canvas.drawText(
                    label,
                    badgeRect.centerX(),
                    badgeRect.centerY() + (paintBadgeText.textSize * 0.35f),
                    paintBadgeText
                )
            }

            // Nombre del medicamento (multilínea si es extenso)
            var titleY = firstBaselineY
            block.titleLines.forEach { line ->
                canvas.drawText(line, startX + numberIndent, titleY, paintName)
                titleY += titleLineHeight
            }

            y += (block.titleLines.size * titleLineHeight) + 3f
        }

        // Instrucciones del medicamento
        var instrY = y + paintInstructions.textSize
        block.instructionLines.forEach { line ->
            canvas.drawText(line, startX + numberIndent, instrY, paintInstructions)
            instrY += instructionLineHeight
        }

        return y + (block.instructionLines.size * instructionLineHeight) + 11f
    }

    private fun drawGeneralNotesBlock(
        canvas: Canvas,
        block: ReceiptBlock.GeneralNotes,
        startX: Float,
        endX: Float,
        startY: Float,
        paintBg: Paint,
        paintAccent: Paint,
        paintTitle: Paint,
        paintBody: Paint
    ): Float {
        val topMargin = 6f
        val paddingTop = 7f
        val paddingBottom = 7f
        val titleHeight = if (block.showHeader) 14f else 0f
        val lineHeight = 11.2f

        val boxTop = startY + topMargin
        val boxHeight = paddingTop + titleHeight + (block.lines.size * lineHeight) + paddingBottom
        val boxRect = RectF(startX, boxTop, endX, boxTop + boxHeight)

        // Fondo suave con esquinas redondeadas
        canvas.drawRoundRect(boxRect, 4f, 4f, paintBg)

        // Barra vertical de acento izquierda
        val accentRect = RectF(boxRect.left, boxRect.top, boxRect.left + 3f, boxRect.bottom)
        canvas.drawRoundRect(accentRect, 2f, 2f, paintAccent)

        val textX = startX + 10f
        var textY = boxTop + paddingTop

        if (block.showHeader) {
            canvas.drawText("Notas Generales:", textX, textY + paintTitle.textSize, paintTitle)
            textY += titleHeight
        }

        var bodyY = textY + paintBody.textSize
        block.lines.forEach { line ->
            canvas.drawText(line, textX, bodyY, paintBody)
            bodyY += lineHeight
        }

        return boxTop + boxHeight + 6f
    }

    // =========================================================================
    // UTILIDADES
    // =========================================================================

    private fun buildQuantityLabel(itemWithDetails: PrescriptionItemWithDetailsModel): String? {
        val qty = itemWithDetails.item.quantity
        if (qty <= 0.0) return null

        val formattedQty = if (qty % 1.0 == 0.0) {
            qty.toInt().toString()
        } else {
            qty.toString()
        }

        val unit = itemWithDetails.product?.unitType?.name?.trim().orEmpty()
        return if (unit.isNotEmpty()) "Cant: $formattedQty $unit" else "Cant: $formattedQty"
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
                    // Si una sola palabra supera el ancho máximo, la partimos de forma segura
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

    private data class ClinicContactItem(
        @param:DrawableRes val iconResId: Int,
        val circleColor: Int,
        val text: String
    )

    private sealed interface ReceiptBlock {
        data class Medication(
            val number: Int,
            val titleLines: List<String>,
            val quantityLabel: String?,
            val instructionLines: List<String>,
            val isContinuation: Boolean
        ) : ReceiptBlock

        data class GeneralNotes(
            val lines: List<String>,
            val showHeader: Boolean
        ) : ReceiptBlock
    }
}