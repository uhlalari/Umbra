package dev.uhlalari.umbra.core.hardware

import android.view.MotionEvent

class StylusPoseTracker {
    var tilt: Float = 0f
        private set
    var orientation: Float = 0f
        private set

    fun update(event: MotionEvent) {
        val index = (0 until event.pointerCount)
            .firstOrNull { event.getToolType(it) == MotionEvent.TOOL_TYPE_STYLUS } ?: return
        tilt = event.getAxisValue(MotionEvent.AXIS_TILT, index)
        orientation = event.getOrientation(index)
    }
}
