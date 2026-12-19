package com.example.budgetapp.util

import android.content.Context
import android.content.SharedPreferences
import com.example.budgetapp.BackupData
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

object MonthlyBudget {
    const val KEY_RECORD_DATE_BACKGROUND = "budget_miuix_date_background"
    const val KEY_RECORD_CARD = "budget_miuix_record_card"

    const val KEY_ENABLED = "is_budget_enabled"
    const val KEY_DETAILED_ENABLED = "is_detailed_budget_enabled"
    const val KEY_MONTHLY_BUDGET = "monthly_budget"
    const val KEY_DAILY_ENABLED = "is_daily_budget_enabled"
    const val KEY_DAILY_BUDGET = "daily_budget"
    const val KEY_WEEKLY_ENABLED = "is_weekly_budget_enabled"
    const val KEY_WEEKLY_BUDGET = "weekly_budget"
    const val KEY_YEARLY_ENABLED = "is_yearly_budget_enabled"
    const val KEY_YEARLY_BUDGET = "yearly_budget"
    const val KEY_START_TIME = "budget_start_time"

    enum class Period(val tabLabel: String, val todayLabel: String) {
        DAY("每日", "今日"),
        WEEK("每周", "本周"),
        MONTH("每月", "本月"),
        YEAR("每年", "本年");

        companion object {
            fun fromOrdinal(index: Int): Period = values().getOrElse(index) { MONTH }
        }
    }

    @JvmStatic
    fun resolve(context: Context, month: YearMonth): Float = resolveMonthly(context, month)

    @JvmStatic
    fun resolve(context: Context, period: Period, date: LocalDate): Float = when (period) {
        Period.DAY -> resolveDaily(context, date)
        Period.WEEK -> resolveWeekly(context, date)
        Period.MONTH -> resolveMonthly(context, YearMonth.from(date))
        Period.YEAR -> resolveYearly(context, date.year)
    }

    @JvmStatic
    fun resolveMonthly(context: Context, month: YearMonth): Float {
        val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_ENABLED, false)) return 0f
        val startMonth = startMonth(prefs)
        if (startMonth != null && month.isBefore(startMonth)) return 0f

        if (!prefs.getBoolean(KEY_DETAILED_ENABLED, false)) {
            return prefs.getFloat(
                "budget_${month.year}_${month.monthValue}",
                prefs.getFloat(KEY_MONTHLY_BUDGET, 0f)
            )
        }
        var total = 0f
        for (category in CategoryManager.getExpenseCategories(context)) {
            total += prefs.getFloat("budget_cat_$category", 0f)
        }
        return total
    }

    @JvmStatic
    fun resolveDaily(context: Context, date: LocalDate): Float {
        val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_DAILY_ENABLED, false)) return 0f
        val start = startLocalDate(prefs) ?: return prefs.getFloat(KEY_DAILY_BUDGET, 0f)
        if (date.isBefore(start)) return 0f
        return prefs.getFloat(KEY_DAILY_BUDGET, 0f)
    }

    @JvmStatic
    fun resolveWeekly(context: Context, date: LocalDate): Float {
        val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_WEEKLY_ENABLED, false)) return 0f
        val start = startLocalDate(prefs) ?: return prefs.getFloat(KEY_WEEKLY_BUDGET, 0f)
        if (weekStart(date).isBefore(weekStart(start))) return 0f
        return prefs.getFloat(KEY_WEEKLY_BUDGET, 0f)
    }

    @JvmStatic
    fun resolveYearly(context: Context, year: Int): Float {
        val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_YEARLY_ENABLED, false)) return 0f
        val start = startLocalDate(prefs) ?: return prefs.getFloat(KEY_YEARLY_BUDGET, 0f)
        if (year < start.year) return 0f
        return prefs.getFloat(KEY_YEARLY_BUDGET, 0f)
    }

    @JvmStatic
    fun resolveYearly(context: Context, date: LocalDate): Float = resolveYearly(context, date.year)

    @JvmStatic
    fun isEnabled(context: Context, period: Period): Boolean {
        val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        return when (period) {
            Period.DAY -> prefs.getBoolean(KEY_DAILY_ENABLED, false)
            Period.WEEK -> prefs.getBoolean(KEY_WEEKLY_ENABLED, false)
            Period.MONTH -> prefs.getBoolean(KEY_ENABLED, false)
            Period.YEAR -> prefs.getBoolean(KEY_YEARLY_ENABLED, false)
        }
    }

    @JvmStatic
    fun isAnyEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_ENABLED, false) ||
            prefs.getBoolean(KEY_DAILY_ENABLED, false) ||
            prefs.getBoolean(KEY_WEEKLY_ENABLED, false) ||
            prefs.getBoolean(KEY_YEARLY_ENABLED, false)
    }

    /** 周预算固定按周一为一周起点，与 Tally 日历一致。 */
    @JvmStatic
    fun weekStart(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    @JvmStatic
    fun weekEnd(date: LocalDate): LocalDate = weekStart(date).plusDays(6)

    @JvmStatic
    fun periodStart(period: Period, anchor: LocalDate): LocalDate = when (period) {
        Period.DAY -> anchor
        Period.WEEK -> weekStart(anchor)
        Period.MONTH -> anchor.withDayOfMonth(1)
        Period.YEAR -> anchor.withDayOfYear(1)
    }

    @JvmStatic
    fun periodEnd(period: Period, anchor: LocalDate): LocalDate = when (period) {
        Period.DAY -> anchor
        Period.WEEK -> weekStart(anchor).plusDays(6)
        Period.MONTH -> YearMonth.from(anchor).atEndOfMonth()
        Period.YEAR -> anchor.withDayOfYear(anchor.lengthOfYear())
    }

    @JvmStatic
    fun isInPeriod(date: LocalDate, period: Period, anchor: LocalDate): Boolean =
        !date.isBefore(periodStart(period, anchor)) && !date.isAfter(periodEnd(period, anchor))

    private fun startLocalDate(prefs: SharedPreferences): LocalDate? {
        val startTime = prefs.getLong(KEY_START_TIME, 0L)
        if (startTime <= 0L) return null
        return Instant.ofEpochMilli(startTime).atZone(ZoneId.systemDefault()).toLocalDate()
    }

    private fun startMonth(prefs: SharedPreferences): YearMonth? {
        val startTime = prefs.getLong(KEY_START_TIME, 0L)
        if (startTime <= 0L) return null
        return YearMonth.from(Instant.ofEpochMilli(startTime).atZone(ZoneId.systemDefault()))
    }

    /**
     * 将小星备份中的预算写入 Tally 设置。
     * 仅覆盖小星实际提供的周期（日/周/月/年），保留其他周期现有配置。
     */
    @JvmStatic
    fun applyImportedBudget(context: Context, imported: BackupData.ImportedBudget?): Boolean {
        if (imported == null) return false
        val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        val editor = prefs.edit()
        var changed = false
        val nowMonth = YearMonth.now()

        if (imported.hasMonthly && imported.monthly > 0.0) {
            val amount = imported.monthly.toFloat()
            editor.putBoolean(KEY_ENABLED, true)
            editor.putBoolean(KEY_DETAILED_ENABLED, false)
            editor.putFloat(KEY_MONTHLY_BUDGET, amount)
            editor.putFloat("budget_${nowMonth.year}_${nowMonth.monthValue}", amount)
            // 移除未来月份的历史覆盖值，避免旧自定义月预算盖过导入的月度预算
            val monthKey = Regex("""^budget_(\d{4})_(\d{1,2})$""")
            for (key in prefs.all.keys) {
                val match = monthKey.matchEntire(key) ?: continue
                val year = match.groupValues[1].toIntOrNull() ?: continue
                val month = match.groupValues[2].toIntOrNull() ?: continue
                if (month !in 1..12) continue
                if (YearMonth.of(year, month).isAfter(nowMonth)) {
                    editor.remove(key)
                }
            }
            changed = true
        }
        if (imported.hasWeekly && imported.weekly > 0.0) {
            editor.putBoolean(KEY_WEEKLY_ENABLED, true)
            editor.putFloat(KEY_WEEKLY_BUDGET, imported.weekly.toFloat())
            changed = true
        }
        if (imported.hasDaily && imported.daily > 0.0) {
            editor.putBoolean(KEY_DAILY_ENABLED, true)
            editor.putFloat(KEY_DAILY_BUDGET, imported.daily.toFloat())
            changed = true
        }
        if (imported.hasYearly && imported.yearly > 0.0) {
            editor.putBoolean(KEY_YEARLY_ENABLED, true)
            editor.putFloat(KEY_YEARLY_BUDGET, imported.yearly.toFloat())
            changed = true
        }
        if (imported.startTime > 0L) {
            val existing = prefs.getLong(KEY_START_TIME, 0L)
            if (existing == 0L || imported.startTime < existing) {
                editor.putLong(KEY_START_TIME, imported.startTime)
            }
        }
        if (changed) editor.apply()
        return changed
    }
}
