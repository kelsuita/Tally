package com.example.budgetapp.util

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** 分类预设 JSON 导入导出（兼容旧版 SettingsActivity 使用的 v1 格式）。 */
object CategoryPresetJson {
    data class ImportResult(
        val expenseCount: Int,
        val incomeCount: Int,
        val subCategoryCount: Int,
    )

    fun export(context: Context): String {
        val expense = CategoryManager.getExpenseCategories(context)
        val income = CategoryManager.getIncomeCategories(context)
        val subMap = JSONObject()
        (expense + income).distinct().forEach { parent ->
            val subs = CategoryManager.getSubCategories(context, parent)
            if (subs.isNotEmpty()) subMap.put(parent, JSONArray(subs))
        }
        val root = JSONObject()
        root.put("version", 1)
        root.put("backup_date", java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date()))
        root.put("expenseCategories", JSONArray(expense))
        root.put("incomeCategories", JSONArray(income))
        root.put("subCategoryMap", subMap)
        return root.toString(2)
    }

    fun import(context: Context, raw: String): ImportResult {
        val root = JSONObject(raw)
        val expenseArr = root.optJSONArray("expenseCategories")
        val incomeArr = root.optJSONArray("incomeCategories")
        require(expenseArr != null || incomeArr != null) { "JSON 中缺少分类数据" }
        val expense = jsonArrayToList(expenseArr)
        val income = jsonArrayToList(incomeArr)
        require(expense.isNotEmpty() || income.isNotEmpty()) { "分类列表为空" }
        if (expense.isNotEmpty()) CategoryManager.saveExpenseCategories(context, expense)
        if (income.isNotEmpty()) CategoryManager.saveIncomeCategories(context, income)
        var subCount = 0
        root.optJSONObject("subCategoryMap")?.let { map ->
            val keys = map.keys()
            while (keys.hasNext()) {
                val parent = keys.next()
                val subs = jsonArrayToList(map.optJSONArray(parent))
                CategoryManager.saveSubCategories(context, parent, subs)
                subCount += subs.size
            }
        }
        CategoryManager.triggerPostBatchSync(context)
        return ImportResult(expense.size, income.size, subCount)
    }

    private fun jsonArrayToList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        val out = ArrayList<String>(arr.length())
        for (i in 0 until arr.length()) {
            val s = arr.optString(i, "").trim()
            if (s.isNotEmpty() && s !in out) out.add(s)
        }
        return out
    }
}
