package com.bettertick.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import com.bettertick.ui.theme.ThemeState
import com.bettertick.widget.theme.WidgetPalette
import com.bettertick.QuickAddActivity
import com.bettertick.QuickMemoActivity
import com.bettertick.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class QuickAddWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { update(context, appWidgetManager, it) }
    }

    companion object {
        fun update(context: Context, appWidgetManager: AppWidgetManager, widgetId: Int) {
            appWidgetManager.updateAppWidget(widgetId, buildViews(context, widgetId))
        }

        internal fun buildViews(context: Context, widgetId: Int): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_quickadd)
            val pal = WidgetPalette.current()
            val cozy = ThemeState.styleSkin.isCozy
            views.setViewVisibility(R.id.widget_quickadd_letter, if (cozy) View.VISIBLE else View.GONE)
            views.setTextViewText(R.id.btn_add_task, if (cozy) "＋ 할 일 추가" else "+ 할일 추가")
            views.setTextViewText(R.id.btn_add_memo, if (cozy) "메모 쓰기" else "✏ 메모")
            // Set both states explicitly. Launchers may reuse the previous RemoteViews.
            fun tint(id: Int, color: Int, original: Int) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    views.setColorStateList(id, "setBackgroundTintList", if (cozy) ColorStateList.valueOf(color) else null)
                } else if (cozy) {
                    views.setInt(id, "setBackgroundColor", color)
                } else {
                    views.setInt(id, "setBackgroundResource", original)
                }
            }
            tint(R.id.widget_quickadd_root, pal.background.toArgb(), R.drawable.widget_card_bg)
            tint(R.id.btn_add_task, ThemeState.palette.surfaceVariant.toArgb(), R.drawable.widget_button_orange_bg)
            tint(R.id.btn_add_memo, android.graphics.Color.TRANSPARENT, R.drawable.widget_card_bg)
            views.setTextColor(R.id.widget_quickadd_title, pal.text.toArgb())
            views.setTextColor(R.id.widget_quickadd_date, pal.text2.toArgb())
            views.setTextColor(R.id.btn_add_task, pal.text.toArgb())
            views.setTextColor(R.id.btn_add_memo, pal.text2.toArgb())

            val dateLabel = LocalDate.now().format(
                DateTimeFormatter.ofPattern("M월 d일 (E)", Locale.KOREAN)
            )
            views.setTextViewText(R.id.widget_quickadd_date, dateLabel)

            val taskIntent = PendingIntent.getActivity(
                context, widgetId * 10,
                Intent(context, QuickAddActivity::class.java).apply {
                    action = "com.bettertick.QUICK_ADD"
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val memoIntent = PendingIntent.getActivity(
                context, widgetId * 10 + 1,
                Intent(context, QuickMemoActivity::class.java).apply {
                    action = "com.bettertick.QUICK_MEMO"
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            views.setOnClickPendingIntent(R.id.btn_add_task, taskIntent)
            views.setOnClickPendingIntent(R.id.btn_add_memo, memoIntent)

            return views
        }
    }
}
