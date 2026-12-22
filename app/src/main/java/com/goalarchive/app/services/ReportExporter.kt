package com.goalarchive.app.services

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.goalarchive.app.BuildConfig
import com.goalarchive.app.domain.BrandIdentity
import com.goalarchive.app.domain.MonthlyReportSummary
import java.io.File

object ReportExporter {

    fun exportCsvAndShare(context: Context, report: MonthlyReportSummary) {
        val dir = File(context.filesDir, "exports").apply { mkdirs() }
        val file = File(dir, "GoalArchive_Report_${report.monthPrefix}.csv")
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine("${BrandIdentity.APP_NAME},${BrandIdentity.FOUNDER_NAME}")
        sb.appendLine("महीना,${report.monthPrefix}")
        sb.appendLine("नियम पूर्ण दिन,${report.rulesCompletedDays}")
        sb.appendLine("पाठ पूर्ण दिन,${report.scriptureCompletedDays}")
        sb.appendLine("कुल जाप,${report.totalJapCount}")
        sb.appendLine("OK कार्य,${report.okCount}")
        sb.appendLine("छूटे (Missed),${report.missedCount}")
        sb.appendLine("तय नहीं (Not Marked),${report.notMarkedCount}")
        sb.appendLine("कुल लॉग घंटे,${"%.2f".format(report.totalLoggedHours)}")
        sb.appendLine("अनलॉगेड घंटे,${"%.2f".format(report.totalUnloggedHours)}")
        sb.appendLine()
        sb.appendLine("श्रेणी,घंटे")
        report.categoryHours.forEach { (cat, hrs) ->
            sb.appendLine("\"$cat\",${"%.2f".format(hrs)}")
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        shareFile(context, file, "text/csv")
    }

    fun exportPdfAndShare(context: Context, report: MonthlyReportSummary) {
        val dir = File(context.filesDir, "exports").apply { mkdirs() }
        val file = File(dir, "GoalArchive_Report_${report.monthPrefix}.pdf")
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas
        val titlePaint = Paint().apply { textSize = 18f; isFakeBoldText = true }
        val subPaint = Paint().apply { textSize = 12f; isFakeBoldText = true }
        val bodyPaint = Paint().apply { textSize = 12f }

        var y = 50f
        canvas.drawText("${BrandIdentity.APP_NAME} — मासिक रिपोर्ट (${report.monthPrefix})", 40f, y, titlePaint)
        y += 22f
        canvas.drawText("${BrandIdentity.APP_SUBTITLE} | ${BrandIdentity.FOUNDER_NAME}", 40f, y, subPaint)
        y += 30f
        val lines = mutableListOf(
            "नियम पूर्ण दिन: ${report.rulesCompletedDays}",
            "पाठ पूर्ण दिन: ${report.scriptureCompletedDays}",
            "कुल जाप संख्या: ${report.totalJapCount}",
            "OK: ${report.okCount} | छूटा: ${report.missedCount} | तय नहीं: ${report.notMarkedCount}",
            "कुल लॉग समय: ${"%.1f".format(report.totalLoggedHours)} घंटे",
            "अनलॉगेड समय: ${"%.1f".format(report.totalUnloggedHours)} घंटे",
            "--- श्रेणीवार समय ---"
        )
        report.categoryHours.forEach { (cat, hrs) ->
            lines.add("$cat: ${"%.2f".format(hrs)} घंटे")
        }
        lines.forEach { line ->
            canvas.drawText(line, 40f, y, bodyPaint)
            y += 22f
        }
        doc.finishPage(page)
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        shareFile(context, file, "application/pdf")
    }

    private fun shareFile(context: Context, file: File, mime: String) {
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "रिपोर्ट साझा करें").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
