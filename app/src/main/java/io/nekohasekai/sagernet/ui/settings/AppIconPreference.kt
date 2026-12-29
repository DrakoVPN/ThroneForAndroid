package io.nekohasekai.sagernet.ui.settings

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.google.android.material.card.MaterialCardView
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.utils.AppIcon
import kotlin.math.roundToInt

class AppIconPreference @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : Preference(context, attrs) {

    init {
        widgetLayoutResource = R.layout.preference_widget_app_icon
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val icon = AppIcon.fromValue(currentValue())
        (holder.findViewById(R.id.app_icon_preview) as ImageView).setImageResource(icon.preview)
    }

    override fun getSummary(): CharSequence = context.getString(AppIcon.fromValue(currentValue()).label)

    private fun currentValue(): String = getPersistedString(AppIcon.GRAPHITE.value)

    override fun onClick() {
        super.onClick()
        showPicker()
    }

    private fun showPicker() {
        val context = context
        val selected = AppIcon.fromValue(currentValue())
        lateinit var dialog: AlertDialog

        fun select(icon: AppIcon) {
            if (callChangeListener(icon.value)) {
                persistString(icon.value)
                notifyChanged()
            }
            dialog.dismiss()
        }

        val density = context.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).roundToInt()
        val selectedColor = MaterialColors.getColor(context, R.attr.primaryOrTextPrimary, 0xff6200ee.toInt())
        val secondaryColor = MaterialColors.getColor(context, android.R.attr.textColorSecondary, Color.DKGRAY)

        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), 0)
        }

        for (row in AppIcon.entries.chunked(3)) {
            val rowLayout = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            for (icon in row) {
                val isSelected = icon == selected
                val iconCard = MaterialCardView(context).apply {
                    radius = dp(18).toFloat()
                    cardElevation = 0f
                    isClickable = false
                    isFocusable = false
                    setCardBackgroundColor(Color.TRANSPARENT)
                    strokeWidth = if (isSelected) dp(2) else 0
                    if (isSelected) setStrokeColor(selectedColor)
                    layoutParams = FrameLayout.LayoutParams(dp(72), dp(72))
                    addView(ImageView(context).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(64), dp(64), Gravity.CENTER)
                        setImageResource(icon.preview)
                        contentDescription = context.getString(icon.label)
                    })
                }
                val label = TextView(context).apply {
                    text = context.getString(icon.label)
                    gravity = Gravity.CENTER
                    setTextColor(if (isSelected) selectedColor else secondaryColor)
                    textSize = 13f
                    typeface = Typeface.create(Typeface.DEFAULT, if (isSelected) Typeface.BOLD else Typeface.NORMAL)
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = dp(6)
                    }
                }
                val cell = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    setPadding(dp(4), dp(8), dp(4), dp(8))
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { select(icon) }
                }
                cell.addView(iconCard)
                cell.addView(label)
                rowLayout.addView(cell)
            }
            content.addView(rowLayout)
        }

        val scroll = ScrollView(context).apply {
            addView(content)
        }

        dialog = MaterialAlertDialogBuilder(context)
            .setTitle(R.string.app_icon)
            .setView(scroll)
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
