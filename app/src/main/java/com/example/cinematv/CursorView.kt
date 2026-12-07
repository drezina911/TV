package com.example.cinematv

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View

/** Курсор-кружечок, яким керують стрілками пульта. */
class CursorView(context: Context) : View(context) {
    var px = 0f
    var py = 0f

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }

    init {
        isFocusable = false
        isClickable = false
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawCircle(px, py, 14f, fill)
        canvas.drawCircle(px, py, 14f, stroke)
    }
}
