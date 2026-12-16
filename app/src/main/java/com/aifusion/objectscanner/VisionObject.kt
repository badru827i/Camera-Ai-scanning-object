package com.aifusion.objectscanner
import android.graphics.Rect
data class VisionObject(val bounds: Rect, val title: String, val category: String, val confidence: Float)
