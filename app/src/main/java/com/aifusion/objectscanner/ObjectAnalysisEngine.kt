package com.aifusion.objectscanner

object ObjectAnalysisEngine {
    fun describe(item: VisionObject): String {
        val width=item.bounds.width().coerceAtLeast(1); val height=item.bounds.height().coerceAtLeast(1)
        val ratio=width.toFloat()/height
        val shape=when { ratio>1.35f -> "Wide / horizontal form"; ratio<0.72f -> "Tall / vertical form"; else -> "Compact / near-square form" }
        val area=item.bounds.width().toLong()*item.bounds.height()
        val size=when { area>220_000 -> "Large image region"; area>55_000 -> "Medium image region"; else -> "Small image region" }
        val confidence=(item.confidence*100).toInt().coerceIn(0,100)
        return """
            IDENTITY: ${item.title}
            CATEGORY: ${item.category.ifBlank { "Unclassified object" }}
            CONFIDENCE: ${confidence}%
            SHAPE: ${shape}
            FRAME SIZE: ${size}
            MATERIAL: Not reliably inferred from this frame
            NOTE: Shape and size describe the camera image, not real-world dimensions.
        """.trimIndent()
    }
    fun answer(item: VisionObject?, question: String): String {
        if(item==null) return "Select an object in the camera view first."
        val q=question.lowercase()
        return when {
            q.contains("material") -> "The camera cannot verify material from appearance alone. Current label: ${item.title}."
            q.contains("function") || q.contains("use") -> "Detected as ${item.title} (${item.category}). Its exact purpose needs more visual context."
            q.contains("shape") -> describe(item).lineSequence().firstOrNull { it.startsWith("SHAPE:") } ?: "Shape unavailable."
            else -> "I identify this as ${item.title}, category ${item.category}, with ${(item.confidence*100).toInt()}% model confidence. Ask about its shape, material or likely use."
        }
    }
}
