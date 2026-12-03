package com.bossgym.app.utils

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.bossgym.app.R
import com.bossgym.app.data.model.Workout
import com.bossgym.app.data.model.WorkoutExercise
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Экспорт дневника тренировок в PDF.
 *
 * Использует стандартный [PdfDocument] из Android SDK — без сторонних
 * библиотек. Файл кладётся во внутренний кэш приложения и отдаётся наружу
 * через [FileProvider], поэтому разрешения на память не нужны.
 */
object PdfExporter {

    const val FILE_NAME = "bossgym_diary.pdf"

    private const val EXPORT_DIR = "exports"
    private const val PAGE_WIDTH = 595 // A4, 72 dpi
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40f
    private const val ACCENT = 0xFFFF7A1A.toInt()

    /**
     * Создаёт PDF со всеми завершёнными тренировками (новые — сверху)
     * и возвращает Uri для отправки через [android.content.Intent.ACTION_SEND].
     */
    suspend fun exportWorkouts(context: Context, workouts: List<Workout>): Uri =
        withContext(Dispatchers.IO) {
            val appContext = context.applicationContext
            val finished = workouts
                .filter { it.isFinished }
                .sortedWith(compareByDescending<Workout> { it.date }.thenByDescending { it.id })

            val dir = File(appContext.cacheDir, EXPORT_DIR).apply { mkdirs() }
            val file = File(dir, FILE_NAME)

            val document = PdfDocument()
            try {
                writeDiary(appContext, document, finished)
                file.outputStream().use { document.writeTo(it) }
            } finally {
                document.close()
            }

            FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
        }

    private fun writeDiary(context: Context, document: PdfDocument, workouts: List<Workout>) {
        val titlePaint = textPaint(size = 22f, bold = true, color = ACCENT)
        val headingPaint = textPaint(size = 14f, bold = true)
        val bodyPaint = textPaint(size = 11f)
        val mutedPaint = textPaint(size = 10f, color = Color.DKGRAY)

        val writer = PageWriter(document)
        writer.line("BOSSGYM — дневник тренировок", titlePaint, 30f)
        writer.line(
            "Завершённых тренировок: ${workouts.size} · Общий тоннаж: " +
                "${Formatters.formatWeight(workouts.sumOf { it.totalVolume })} кг",
            mutedPaint,
            18f
        )
        writer.gap(10f)

        for (workout in workouts) {
            // Заголовок тренировки не должен остаться один внизу страницы.
            writer.ensureSpace(18f + 16f + 16f)
            writer.line("${workout.title} — ${Formatters.formatFullDate(workout.date)}", headingPaint, 20f)
            val exercisesCount = workout.totalExercises
            val exercisesWord = Formatters.plural(exercisesCount, "упражнение", "упражнения", "упражнений")
            writer.line(
                "$exercisesCount $exercisesWord · тоннаж ${Formatters.formatWeight(workout.totalVolume)} кг",
                mutedPaint,
                16f
            )
            for (exercise in workout.exercises) {
                writer.line("• ${describe(context, exercise)}", bodyPaint, 16f, indent = 8f)
            }
            writer.gap(14f)
        }
        writer.finish()
    }

    private fun describe(context: Context, exercise: WorkoutExercise): String {
        val weight = if (exercise.isBodyweight) {
            context.getString(R.string.exercise_bodyweight)
        } else {
            context.getString(R.string.exercise_weight_kg, Formatters.formatWeight(exercise.workingWeight))
        }
        val scheme = Formatters.formatSetsScheme(exercise.totalSets, exercise.repsScheme)
        return "${exercise.name}: $scheme, $weight (выполнено ${exercise.doneSets} из ${exercise.totalSets})"
    }

    private fun textPaint(size: Float, bold: Boolean = false, color: Int = Color.BLACK) = TextPaint().apply {
        isAntiAlias = true
        textSize = size
        this.color = color
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    /** Выводит строки сверху вниз и сам переходит на новую страницу, когда место кончилось. */
    private class PageWriter(private val document: PdfDocument) {

        private var pageNumber = 0
        private var page: PdfDocument.Page? = null
        private var canvas: Canvas? = null
        private var y = MARGIN

        fun ensureSpace(height: Float) {
            if (page == null || y + height > PAGE_HEIGHT - MARGIN) startNewPage()
        }

        fun gap(height: Float) {
            y += height
        }

        fun line(text: String, paint: TextPaint, lineHeight: Float, indent: Float = 0f) {
            ensureSpace(lineHeight)
            val maxWidth = PAGE_WIDTH - 2 * MARGIN - indent
            val fitted = TextUtils.ellipsize(text, paint, maxWidth, TextUtils.TruncateAt.END).toString()
            canvas?.drawText(fitted, MARGIN + indent, y + paint.textSize, paint)
            y += lineHeight
        }

        fun finish() {
            page?.let { document.finishPage(it) }
            page = null
            canvas = null
        }

        private fun startNewPage() {
            finish()
            pageNumber++
            val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            val newPage = document.startPage(info)
            page = newPage
            canvas = newPage.canvas
            y = MARGIN
        }
    }
}
