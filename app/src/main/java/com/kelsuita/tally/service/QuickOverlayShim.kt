package com.kelsuita.tally.service

import android.annotation.SuppressLint
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.transition.AutoTransition
import android.transition.TransitionManager
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.RelativeLayout
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.kelsuita.tally.R
import com.kelsuita.tally.ui.CategoryAdapter
import com.kelsuita.tally.util.CategoryManager
import com.kelsuita.tally.util.HapticUtils
import com.kelsuita.tally.util.TagManager
import com.kelsuita.tally.util.ThemeConfig
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun interface OnOverlayTimestampChangedListener {
    fun onTimestampChanged(timestampMillis: Long)
}

fun interface OnOverlaySubCategoryPickedListener {
    fun onSubCategoryPicked(subCategory: String?)
}

/**
 * 悬浮窗布局兼容层，供 QuickAddTileService / FloatingConfirmWindowHelper / SelectToSpeakService 共用。
 * 负责安全区适配、时间选择、二级分类内联选择、标签快选与下滑关闭等交互。
 */
object QuickOverlayShim {
    @JvmStatic
    fun formatNoteTimestamp(millis: Long): String {
        val ts = if (millis > 0L) millis else System.currentTimeMillis()
        return SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(ts))
    }

    @JvmStatic
    fun configureLayoutParams(context: Context, params: WindowManager.LayoutParams) {
        params.gravity = Gravity.BOTTOM
        params.y = 0
        @Suppress("DEPRECATION")
        params.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
    }

    @JvmStatic
    @JvmOverloads
    fun attach(
        context: Context,
        floatView: View,
        isAutoDetected: Boolean,
        initialTimestampMillis: Long = System.currentTimeMillis(),
        onTimestampChanged: OnOverlayTimestampChangedListener? = null,
        initialSubCategory: String? = null,
        onSubCategoryPicked: OnOverlaySubCategoryPickedListener? = null,
    ) {
        val density = context.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density + 0.5f).toInt()

        var selectedTimestamp = if (initialTimestampMillis > 0L) initialTimestampMillis else System.currentTimeMillis()

        val rootView: FrameLayout? = floatView.findViewById(R.id.window_root)
        val cardContent: View? = floatView.findViewById(R.id.window_card_content)
        val dragArea: View? = floatView.findViewById(R.id.layout_window_drag_area)
        val dragHandle: View? = floatView.findViewById(R.id.view_window_drag_handle)
        val btnCancel: View? = floatView.findViewById(R.id.btn_window_cancel)
        val cardHero: View? = floatView.findViewById(R.id.card_window_hero)
        val cardCategory: ViewGroup? = floatView.findViewById(R.id.card_window_category)
        val heroDivider: View? = floatView.findViewById(R.id.view_window_hero_divider)
        val subCatDivider: View? = floatView.findViewById(R.id.view_window_subcat_divider)
        val hsvSubCategories: HorizontalScrollView? = floatView.findViewById(R.id.hsv_window_subcategories)
        val layoutSubCategories: LinearLayout? = floatView.findViewById(R.id.layout_window_subcategories)
        val tvCurrencyPrefix: TextView? = floatView.findViewById(R.id.tv_window_currency_prefix)
        val btnCurrency: Button? = floatView.findViewById(R.id.btn_window_currency)
        val tvRemarkLabel: TextView? = floatView.findViewById(R.id.tv_window_remark_label)
        val tvCategoryLabel: TextView? = floatView.findViewById(R.id.tv_window_category_label)
        val tvCategoryHint: TextView? = floatView.findViewById(R.id.tv_window_category_hint)
        val tvTimePicker: TextView? = floatView.findViewById(R.id.tv_window_time_picker)
        val rvCategory: RecyclerView? = floatView.findViewById(R.id.rv_window_category)
        val etAmount: EditText? = floatView.findViewById(R.id.et_window_amount)
        val etRemark: EditText? = floatView.findViewById(R.id.et_window_remark)
        val tvTagToggle: TextView? = floatView.findViewById(R.id.tv_window_tag_toggle)
        val hsvTags: HorizontalScrollView? = floatView.findViewById(R.id.hsv_window_tags)
        val llTags: LinearLayout? = floatView.findViewById(R.id.ll_window_tags)
        val ledgerAssetRow: LinearLayout? = floatView.findViewById(R.id.layout_ledger_asset_row)

        // 1. 系统导航栏与软键盘底部安全边距
        if (rootView != null) {
            val baseStart = rootView.paddingStart
            val baseTop = rootView.paddingTop
            val baseEnd = rootView.paddingEnd
            val baseBottom = rootView.paddingBottom
            ViewCompat.setOnApplyWindowInsetsListener(rootView) { v, insets ->
                val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
                v.setPaddingRelative(baseStart, baseTop + bars.top, baseEnd, baseBottom + bars.bottom)
                insets
            }
            rootView.requestApplyInsets()
        }

        // 2. 与纯 Compose Miuix 界面呼应的基础色板
        val isDark = runCatching { ThemeConfig.isMiuixEffectiveDark(context) }.getOrDefault(false)
        val primaryColor = ContextCompat.getColor(context, R.color.app_blue)
        val onPrimaryColor = Color.WHITE
        val surfaceCard = ContextCompat.getColor(context, R.color.app_background)
        val surfaceSecondary = ContextCompat.getColor(context, R.color.input_bg)
        val textPrimary = ContextCompat.getColor(context, R.color.text_primary)
        val textSecondary = ContextCompat.getColor(context, R.color.text_secondary)
        val dividerColor = ContextCompat.getColor(context, R.color.divider_color)

        fun makeSubCardBg(): GradientDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(18).toFloat()
            setColor(surfaceSecondary)
        }

        // 无痕「#场景标签」快选条（默认收起，点击 # 展开）
        if (tvTagToggle != null && hsvTags != null && llTags != null && etRemark != null) {
            val recentTags = TagManager.getRecentTags(context)
            fun styleTagToggle(active: Boolean) {
                tvTagToggle.background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(9).toFloat()
                    setColor(
                        if (active) ColorUtils.setAlphaComponent(primaryColor, 36)
                        else ColorUtils.setAlphaComponent(textPrimary, if (isDark) 22 else 14)
                    )
                }
                tvTagToggle.setTextColor(if (active) primaryColor else textSecondary)
            }

            fun refreshTagChips() {
                llTags.removeAllViews()
                val curText = etRemark.text?.toString().orEmpty()
                val usedInText = TagManager.extractTagsFromText(curText)
                val chipsToShow = if (recentTags.isEmpty()) listOf("日常", "聚餐", "出行", "网购") else recentTags.take(10)
                chipsToShow.forEach { tag ->
                    val active = usedInText.any { it.equals(tag, ignoreCase = true) }
                    val chip = TextView(context).apply {
                        text = "#$tag"
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                        setTextColor(if (active) primaryColor else textSecondary)
                        setPadding(dp(9), dp(4), dp(9), dp(4))
                        gravity = Gravity.CENTER
                        maxLines = 1
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.RECTANGLE
                            cornerRadius = dp(8).toFloat()
                            setColor(
                                if (active) ColorUtils.setAlphaComponent(primaryColor, 36)
                                else ColorUtils.setAlphaComponent(textPrimary, if (isDark) 22 else 14)
                            )
                        }
                        setOnClickListener { v ->
                            HapticUtils.tap(v)
                            val current = etRemark.text?.toString().orEmpty()
                            val token = "#$tag"
                            val updated = if (current.contains(token)) {
                                current.replace(token, "").replace(Regex("\\s{2,}"), " ").trim()
                            } else {
                                if (current.isBlank()) "$token " else "$current $token"
                            }
                            etRemark.setText(updated)
                            etRemark.setSelection(updated.length)
                            refreshTagChips()
                        }
                    }
                    val lp = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = dp(6) }
                    llTags.addView(chip, lp)
                }
            }

            styleTagToggle(false)
            tvTagToggle.setOnClickListener { v ->
                HapticUtils.tap(v)
                val show = hsvTags.visibility != View.VISIBLE
                hsvTags.visibility = if (show) View.VISIBLE else View.GONE
                styleTagToggle(show)
                if (show) refreshTagChips()
            }
        }

        dragHandle?.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(2).toFloat()
            setColor(ColorUtils.setAlphaComponent(textSecondary, 75))
        }
        cardHero?.background = makeSubCardBg()
        cardCategory?.background = makeSubCardBg()
        heroDivider?.setBackgroundColor(ColorUtils.setAlphaComponent(dividerColor, 130))
        subCatDivider?.setBackgroundColor(ColorUtils.setAlphaComponent(dividerColor, 120))

        etAmount?.background = null
        etAmount?.setTextColor(textPrimary)
        etAmount?.setHintTextColor(ColorUtils.setAlphaComponent(textSecondary, 110))
        etRemark?.background = null
        etRemark?.setTextColor(textPrimary)
        etRemark?.setHintTextColor(ColorUtils.setAlphaComponent(textSecondary, 135))

        tvCurrencyPrefix?.visibility = View.GONE
        if (btnCurrency != null && btnCurrency.visibility == View.VISIBLE) {
            btnCurrency.setTextColor(primaryColor)
        }
        tvRemarkLabel?.setTextColor(textSecondary)
        tvCategoryLabel?.setTextColor(textSecondary)
        tvCategoryLabel?.text = "分类"
        tvCategoryHint?.setTextColor(primaryColor)
        tvCategoryHint?.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(8).toFloat()
            setColor(ColorUtils.setAlphaComponent(primaryColor, 30))
        }
        tvTimePicker?.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(10).toFloat()
            setColor(ColorUtils.setAlphaComponent(textPrimary, if (isDark) 22 else 14))
        }
        tvTimePicker?.setTextColor(textSecondary)

        fun updateTimePillText() {
            tvTimePicker?.text = formatNoteTimestamp(selectedTimestamp)
        }
        updateTimePillText()

        // 3. 分类网格：5 列紧凑胶囊 + 点击一级分类内联展开二级分类
        val subCatEnabled = runCatching { CategoryManager.isSubCategoryEnabled(context) }.getOrDefault(false)
        var lastRenderedParentCat: String? = null
        var activeSubCat: String? = initialSubCategory?.takeIf { it.isNotBlank() }

        fun renderInlineSubCategories(animate: Boolean) {
            if (!subCatEnabled || layoutSubCategories == null || hsvSubCategories == null) {
                subCatDivider?.visibility = View.GONE
                hsvSubCategories?.visibility = View.GONE
                return
            }
            val adapter = rvCategory?.adapter as? CategoryAdapter
            val parentCat = adapter?.selectedCategory
            if (lastRenderedParentCat != null && lastRenderedParentCat != parentCat) {
                activeSubCat = null
            }
            val showCategoryGrid = rvCategory?.visibility == View.VISIBLE
            if (!showCategoryGrid || parentCat.isNullOrBlank() || parentCat == "自定义") {
                if (hsvSubCategories.visibility == View.VISIBLE) {
                    if (animate && cardCategory != null) {
                        TransitionManager.beginDelayedTransition(cardCategory, AutoTransition().apply { duration = 150L })
                    }
                    subCatDivider?.visibility = View.GONE
                    hsvSubCategories.visibility = View.GONE
                }
                lastRenderedParentCat = parentCat
                return
            }

            val subs = runCatching { CategoryManager.getSubCategories(context, parentCat) }.getOrDefault(emptyList())
            lastRenderedParentCat = parentCat

            if (subs.isEmpty()) {
                if (hsvSubCategories.visibility == View.VISIBLE) {
                    if (animate && cardCategory != null) {
                        TransitionManager.beginDelayedTransition(cardCategory, AutoTransition().apply { duration = 150L })
                    }
                    subCatDivider?.visibility = View.GONE
                    hsvSubCategories.visibility = View.GONE
                }
                return
            }

            if (animate && cardCategory != null) {
                TransitionManager.beginDelayedTransition(cardCategory, AutoTransition().apply { duration = 160L })
            }
            subCatDivider?.visibility = View.VISIBLE
            hsvSubCategories.visibility = View.VISIBLE
            layoutSubCategories.removeAllViews()

            subs.forEachIndexed { index, sub ->
                val isSelected = sub == activeSubCat
                val chip = TextView(context).apply {
                    text = sub
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                    setTypeface(null, if (isSelected) Typeface.BOLD else Typeface.NORMAL)
                    setTextColor(if (isSelected) primaryColor else textSecondary)
                    gravity = Gravity.CENTER
                    maxLines = 1
                    setPadding(dp(10), 0, dp(10), 0)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dp(9).toFloat()
                        if (isSelected) {
                            setColor(ColorUtils.setAlphaComponent(primaryColor, if (isDark) 54 else 34))
                            setStroke(dp(1), ColorUtils.setAlphaComponent(primaryColor, 170))
                        } else {
                            setColor(ColorUtils.setAlphaComponent(textPrimary, if (isDark) 20 else 12))
                        }
                    }
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        dp(26)
                    ).apply {
                        if (index > 0) marginStart = dp(6)
                    }
                    setOnClickListener { v ->
                        HapticUtils.tap(v, HapticUtils.Scope.TAB_FILTER)
                        activeSubCat = if (activeSubCat == sub) null else sub
                        onSubCategoryPicked?.onSubCategoryPicked(activeSubCat)
                        renderInlineSubCategories(animate = false)
                    }
                }
                layoutSubCategories.addView(chip)
            }
        }

        if (rvCategory != null) {
            rvCategory.layoutManager = GridLayoutManager(context, 5)
            (rvCategory.adapter as? CategoryAdapter)?.setCompactPillMode(true)
            val maxCatHeight = dp(196)
            fun clampCategoryHeight() {
                val count = rvCategory.adapter?.itemCount ?: 0
                val targetH = if (count > 25) maxCatHeight else ViewGroup.LayoutParams.WRAP_CONTENT
                val lp = rvCategory.layoutParams
                if (lp != null && lp.height != targetH) {
                    lp.height = targetH
                    rvCategory.layoutParams = lp
                }
            }
            rvCategory.adapter?.registerAdapterDataObserver(object : RecyclerView.AdapterDataObserver() {
                override fun onChanged() {
                    rvCategory.post {
                        clampCategoryHeight()
                        renderInlineSubCategories(animate = true)
                    }
                }
            })
            rvCategory.post {
                clampCategoryHeight()
                renderInlineSubCategories(animate = false)
            }
            cardCategory?.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                if (rvCategory.visibility != View.VISIBLE && hsvSubCategories?.visibility == View.VISIBLE) {
                    subCatDivider?.visibility = View.GONE
                    hsvSubCategories.visibility = View.GONE
                }
            }
            rvCategory.setOnTouchListener { v, event ->
                if (event.action == MotionEvent.ACTION_DOWN || event.action == MotionEvent.ACTION_MOVE) {
                    if (v.canScrollVertically(1) || v.canScrollVertically(-1)) {
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                    }
                }
                false
            }
        }

        // 4. 若账本与资产都未显示，自动隐藏合并行避免空白
        fun syncLedgerAssetRowVisibility() {
            if (ledgerAssetRow == null) return
            var anyVisible = false
            for (i in 0 until ledgerAssetRow.childCount) {
                if (ledgerAssetRow.getChildAt(i).visibility == View.VISIBLE) {
                    anyVisible = true
                    break
                }
            }
            ledgerAssetRow.visibility = if (anyVisible) View.VISIBLE else View.GONE
        }

        // 5. 自动记账场景已识别金额，默认不弹软键盘
        if (isAutoDetected) {
            etAmount?.clearFocus()
        }

        // 6. 点击时间胶囊弹出日期时间滚轮选择浮层
        tvTimePicker?.setOnClickListener { v ->
            HapticUtils.tap(v)
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(floatView.windowToken, 0)
            try {
                showOverlayDateTimePicker(
                    context = context,
                    initialMillis = selectedTimestamp,
                    primaryColor = primaryColor,
                    onPrimaryColor = onPrimaryColor,
                    surfaceCard = surfaceCard,
                    surfaceSecondary = surfaceSecondary,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                ) { pickedMillis ->
                    selectedTimestamp = pickedMillis
                    updateTimePillText()
                    onTimestampChanged?.onTimestampChanged(pickedMillis)
                }
            } catch (_: Throwable) {
            }
        }

        // 7. 顶部区域下滑关闭
        if (cardContent != null && dragArea != null) {
            attachSwipeToDismiss(cardContent, dragArea) {
                btnCancel?.performClick()
            }
        }

        // 8. 入场动画 + 延迟同步账本/资产行
        cardContent?.let { card ->
            card.post {
                card.translationY = dp(24).toFloat()
                card.alpha = 0f
                card.animate()
                    .translationY(0f)
                    .alpha(1f)
                    .setDuration(180L)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
        }
        floatView.post { syncLedgerAssetRowVisibility() }
        floatView.postDelayed({ syncLedgerAssetRowVisibility() }, 260L)
    }

    private fun showOverlayDateTimePicker(
        context: Context,
        initialMillis: Long,
        primaryColor: Int,
        onPrimaryColor: Int,
        surfaceCard: Int,
        surfaceSecondary: Int,
        textPrimary: Int,
        textSecondary: Int,
        onPicked: (Long) -> Unit,
    ) {
        val density = context.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density + 0.5f).toInt()
        val isDark = runCatching { ThemeConfig.isMiuixEffectiveDark(context) }.getOrDefault(false)

        val cal = Calendar.getInstance().apply {
            timeInMillis = if (initialMillis > 0L) initialMillis else System.currentTimeMillis()
        }
        var year = cal.get(Calendar.YEAR).coerceIn(2000, 2050)
        var month = cal.get(Calendar.MONTH) + 1
        var day = cal.get(Calendar.DAY_OF_MONTH)
        var hour = cal.get(Calendar.HOUR_OF_DAY)
        var minute = cal.get(Calendar.MINUTE)
        var showingDateTab = true

        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCancelable(true)
        dialog.setCanceledOnTouchOutside(true)

        val outer = FrameLayout(context).apply {
            setPadding(dp(12), dp(12), dp(12), dp(14))
            setOnClickListener { dialog.dismiss() }
        }

        val radiusPx = dp(28).toFloat()
        val card = CardView(context).apply {
            radius = radiusPx
            cardElevation = dp(if (isDark) 12 else 8).toFloat()
            setCardBackgroundColor(surfaceCard)
            isClickable = true
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            )
        }

        val sheet = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(20))
        }

        val dragHeader = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val handle = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(2).toFloat()
                setColor(ColorUtils.setAlphaComponent(textSecondary, 75))
            }
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(10)
            }
        }
        dragHeader.addView(handle)

        val header = RelativeLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val tvTitle = TextView(context).apply {
            text = "选择日期与时间"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setTypeface(null, Typeface.BOLD)
            setTextColor(textPrimary)
            layoutParams = RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                addRule(RelativeLayout.CENTER_IN_PARENT)
            }
        }
        val tvNow = TextView(context).apply {
            text = "此刻"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTypeface(null, Typeface.BOLD)
            setTextColor(primaryColor)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(10).toFloat()
                setColor(ColorUtils.setAlphaComponent(primaryColor, 30))
            }
            layoutParams = RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                addRule(RelativeLayout.ALIGN_PARENT_END)
                addRule(RelativeLayout.CENTER_VERTICAL)
            }
        }
        header.addView(tvTitle)
        header.addView(tvNow)
        dragHeader.addView(header)

        val tvPreview = TextView(context).apply {
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(textSecondary)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(5)
                bottomMargin = dp(12)
            }
        }
        dragHeader.addView(tvPreview)
        sheet.addView(dragHeader)
        attachSwipeToDismiss(card, dragHeader) { dialog.dismiss() }

        val tabContainer = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(4), dp(4), dp(4), dp(4))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(14).toFloat()
                setColor(surfaceSecondary)
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(12)
            }
        }
        val tabDate = TextView(context).apply {
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setPadding(0, dp(8), 0, dp(8))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tabTime = TextView(context).apply {
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setPadding(0, dp(8), 0, dp(8))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        tabContainer.addView(tabDate)
        tabContainer.addView(tabTime)
        sheet.addView(tabContainer)

        fun styleNumberPicker(np: NumberPicker) {
            np.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
            np.wrapSelectorWheel = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                np.textColor = textPrimary
                np.textSize = dp(18).toFloat()
                np.selectionDividerHeight = 0
            }
        }

        val dateWheelRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(168))
        }
        val npYear = NumberPicker(context).apply {
            minValue = 2000
            maxValue = 2050
            value = year
            wrapSelectorWheel = false
            setFormatter { "${it}年" }
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.3f)
        }
        val npMonth = NumberPicker(context).apply {
            minValue = 1
            maxValue = 12
            value = month
            setFormatter { String.format(Locale.CHINA, "%02d月", it) }
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        }
        val npDay = NumberPicker(context).apply {
            minValue = 1
            maxValue = maxDaysInMonth(year, month)
            value = day.coerceIn(1, maxValue)
            setFormatter { String.format(Locale.CHINA, "%02d日", it) }
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        }
        styleNumberPicker(npYear)
        styleNumberPicker(npMonth)
        styleNumberPicker(npDay)
        dateWheelRow.addView(npYear)
        dateWheelRow.addView(npMonth)
        dateWheelRow.addView(npDay)
        sheet.addView(dateWheelRow)

        val timeWheelRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(168))
        }
        val npHour = NumberPicker(context).apply {
            minValue = 0
            maxValue = 23
            value = hour
            setFormatter { String.format(Locale.CHINA, "%02d时", it) }
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        }
        val npMinute = NumberPicker(context).apply {
            minValue = 0
            maxValue = 59
            value = minute
            setFormatter { String.format(Locale.CHINA, "%02d分", it) }
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        }
        styleNumberPicker(npHour)
        styleNumberPicker(npMinute)
        timeWheelRow.addView(npHour)
        timeWheelRow.addView(npMinute)
        sheet.addView(timeWheelRow)

        val weekdayLabels = arrayOf("周日", "周一", "周二", "周三", "周四", "周五", "周六")

        fun refreshTabs() {
            val previewCal = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month - 1)
                set(Calendar.DAY_OF_MONTH, day.coerceIn(1, maxDaysInMonth(year, month)))
            }
            val wk = weekdayLabels[(previewCal.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)]
            tvPreview.text = String.format(
                Locale.CHINA, "%d年%02d月%02d日 %s · %02d:%02d",
                year, month, day, wk, hour, minute
            )
            tabDate.text = String.format(Locale.CHINA, "%d-%02d-%02d", year, month, day)
            tabTime.text = String.format(Locale.CHINA, "%02d:%02d", hour, minute)

            val activeBg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(11).toFloat()
                setColor(primaryColor)
            }
            if (showingDateTab) {
                tabDate.background = activeBg
                tabDate.setTextColor(onPrimaryColor)
                tabDate.setTypeface(null, Typeface.BOLD)
                tabTime.background = null
                tabTime.setTextColor(textSecondary)
                tabTime.setTypeface(null, Typeface.NORMAL)
                dateWheelRow.visibility = View.VISIBLE
                timeWheelRow.visibility = View.GONE
            } else {
                tabTime.background = activeBg
                tabTime.setTextColor(onPrimaryColor)
                tabTime.setTypeface(null, Typeface.BOLD)
                tabDate.background = null
                tabDate.setTextColor(textSecondary)
                tabDate.setTypeface(null, Typeface.NORMAL)
                dateWheelRow.visibility = View.GONE
                timeWheelRow.visibility = View.VISIBLE
            }
        }

        npYear.setOnValueChangedListener { picker, _, newVal ->
            HapticUtils.tick(picker)
            year = newVal
            val maxD = maxDaysInMonth(year, month)
            npDay.maxValue = maxD
            if (day > maxD) {
                day = maxD
                npDay.value = day
            }
            refreshTabs()
        }
        npMonth.setOnValueChangedListener { picker, _, newVal ->
            HapticUtils.tick(picker)
            month = newVal
            val maxD = maxDaysInMonth(year, month)
            npDay.maxValue = maxD
            if (day > maxD) {
                day = maxD
                npDay.value = day
            }
            refreshTabs()
        }
        npDay.setOnValueChangedListener { picker, _, newVal ->
            HapticUtils.tick(picker)
            day = newVal
            refreshTabs()
        }
        npHour.setOnValueChangedListener { picker, _, newVal ->
            HapticUtils.tick(picker)
            hour = newVal
            refreshTabs()
        }
        npMinute.setOnValueChangedListener { picker, _, newVal ->
            HapticUtils.tick(picker)
            minute = newVal
            refreshTabs()
        }

        tabDate.setOnClickListener { v ->
            HapticUtils.tap(v, HapticUtils.Scope.TAB_FILTER)
            showingDateTab = true
            refreshTabs()
        }
        tabTime.setOnClickListener { v ->
            HapticUtils.tap(v, HapticUtils.Scope.TAB_FILTER)
            showingDateTab = false
            refreshTabs()
        }
        tvNow.setOnClickListener { v ->
            HapticUtils.tap(v)
            val now = Calendar.getInstance()
            year = now.get(Calendar.YEAR).coerceIn(2000, 2050)
            month = now.get(Calendar.MONTH) + 1
            day = now.get(Calendar.DAY_OF_MONTH)
            hour = now.get(Calendar.HOUR_OF_DAY)
            minute = now.get(Calendar.MINUTE)
            npYear.value = year
            npMonth.value = month
            npDay.maxValue = maxDaysInMonth(year, month)
            npDay.value = day
            npHour.value = hour
            npMinute.value = minute
            refreshTabs()
        }

        refreshTabs()

        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(16) }
        }
        val btnCancel = TextView(context).apply {
            text = "取消"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(textPrimary)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(16).toFloat()
                setColor(surfaceSecondary)
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginEnd = dp(10) }
            setOnClickListener { v ->
                HapticUtils.tap(v)
                dialog.dismiss()
            }
        }
        val btnConfirm = TextView(context).apply {
            text = "确定"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTypeface(null, Typeface.BOLD)
            setTextColor(onPrimaryColor)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(16).toFloat()
                setColor(primaryColor)
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f)
            setOnClickListener { v ->
                HapticUtils.confirm(v)
                val outCal = Calendar.getInstance().apply {
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month - 1)
                    set(Calendar.DAY_OF_MONTH, day)
                    set(Calendar.HOUR_OF_DAY, hour)
                    set(Calendar.MINUTE, minute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                dialog.dismiss()
                onPicked(outCal.timeInMillis)
            }
        }
        btnRow.addView(btnCancel)
        btnRow.addView(btnConfirm)
        sheet.addView(btnRow)

        card.addView(sheet)
        outer.addView(card)
        dialog.setContentView(outer)

        dialog.window?.let { win ->
            win.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            @Suppress("DEPRECATION")
            win.setType(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    WindowManager.LayoutParams.TYPE_PHONE
                }
            )
            win.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
            win.setGravity(Gravity.BOTTOM)
            win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            win.attributes = win.attributes.apply { dimAmount = 0.45f }
        }

        ViewCompat.setOnApplyWindowInsetsListener(outer) { v, insets ->
            val nav = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(dp(12), dp(12), dp(12), dp(14) + nav.bottom)
            insets
        }
        dialog.show()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachSwipeToDismiss(
        cardView: View,
        dragTarget: View,
        onDismiss: () -> Unit,
    ) {
        val density = cardView.resources.displayMetrics.density
        val dismissDistancePx = 72f * density
        val dismissVelocityPx = 900f * density
        val touchSlop = ViewConfiguration.get(cardView.context).scaledTouchSlop

        var downRawY = 0f
        var dragging = false
        var velocityTracker: VelocityTracker? = null

        dragTarget.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    cardView.animate().cancel()
                    downRawY = event.rawY
                    dragging = false
                    velocityTracker?.recycle()
                    velocityTracker = VelocityTracker.obtain().apply { addMovement(event) }
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    velocityTracker?.addMovement(event)
                    val dy = event.rawY - downRawY
                    if (!dragging && dy > touchSlop) {
                        dragging = true
                        val imm = v.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                        imm?.hideSoftInputFromWindow(v.windowToken, 0)
                    }
                    if (dragging) {
                        val clampedDy = dy.coerceAtLeast(0f)
                        cardView.translationY = clampedDy
                        val progress = (clampedDy / (cardView.height.coerceAtLeast(1) * 0.9f)).coerceIn(0f, 1f)
                        cardView.alpha = 1f - 0.35f * progress
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    velocityTracker?.addMovement(event)
                    velocityTracker?.computeCurrentVelocity(1000)
                    val yVel = velocityTracker?.yVelocity ?: 0f
                    velocityTracker?.recycle()
                    velocityTracker = null

                    val dy = (event.rawY - downRawY).coerceAtLeast(0f)
                    if (dragging && event.actionMasked == MotionEvent.ACTION_UP &&
                        (dy >= dismissDistancePx || yVel >= dismissVelocityPx)
                    ) {
                        HapticUtils.tap(v)
                        val exitY = (cardView.height.takeIf { it > 0 }?.toFloat() ?: (360f * density)) + 40f * density
                        cardView.animate()
                            .translationY(exitY)
                            .alpha(0f)
                            .setDuration(180L)
                            .setInterpolator(DecelerateInterpolator())
                            .withEndAction { onDismiss() }
                            .start()
                    } else if (cardView.translationY != 0f || cardView.alpha != 1f) {
                        cardView.animate()
                            .translationY(0f)
                            .alpha(1f)
                            .setDuration(200L)
                            .setInterpolator(DecelerateInterpolator())
                            .start()
                    }
                    dragging = false
                    true
                }

                else -> false
            }
        }
    }

    private fun maxDaysInMonth(year: Int, month: Int): Int {
        val c = Calendar.getInstance()
        c.set(Calendar.YEAR, year)
        c.set(Calendar.MONTH, month - 1)
        c.set(Calendar.DAY_OF_MONTH, 1)
        return c.getActualMaximum(Calendar.DAY_OF_MONTH)
    }
}
