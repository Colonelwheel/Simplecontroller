package com.example.simplecontroller.ui

import android.content.Context
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Editor presentation only. Fields remain alive, with their original values and save paths. */
internal class TouchAimEditorSections(
    private val context: Context,
    private val style: PropertySheetStyle
) {
    private val sections = mutableListOf<Section>()
    private val dependencies = mutableListOf<Pair<View, () -> Boolean>>()
    var showInactive: Boolean = false
        private set

    inner class Section(parent: LinearLayout, private val title: String, expanded: Boolean) {
        private var expanded = expanded
        val root = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        private val button = Button(context).apply { isAllCaps = false }
        private val summaryView = TextView(context)
        val body = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        var describe: () -> String = { "" }

        init {
            parent.addView(root)
            root.addView(button)
            root.addView(summaryView)
            root.addView(body)
            style.button(button)
            button.setOnClickListener { setExpanded(!this.expanded); refresh() }
            setExpanded(expanded)
        }

        fun setExpanded(value: Boolean) {
            expanded = value
            body.visibility = if (value) View.VISIBLE else View.GONE
            button.text = "${if (value) "Hide" else "Show"} $title"
            button.contentDescription = "${if (value) "Collapse" else "Expand"} $title"
        }

        fun refresh() {
            val text = describe()
            if (summaryView.text.toString() != text) summaryView.text = text
            summaryView.visibility = if (text.isBlank()) View.GONE else View.VISIBLE
        }
    }

    fun section(parent: LinearLayout, title: String, expanded: Boolean = false): Section =
        Section(parent, title, expanded).also { sections += it }

    fun addExpandButton(parent: LinearLayout) {
        val button = Button(context).apply {
            text = "Expand all settings"
            isAllCaps = false
            parent.addView(this)
            style.button(this)
        }
        button.setOnClickListener {
            showInactive = !showInactive
            sections.forEach { it.setExpanded(showInactive) }
            button.text = if (showInactive) "Use compact view" else "Expand all settings"
            refresh()
        }
    }

    /** Expanding all also exposes dormant settings so they can be prepared without enabling them. */
    fun relevant(view: View, whenActive: () -> Boolean) {
        dependencies += view to whenActive
    }

    fun refresh() {
        dependencies.forEach { (view, active) ->
            view.visibility = if (showInactive || active()) View.VISIBLE else View.GONE
        }
        sections.forEach(Section::refresh)
    }
}
