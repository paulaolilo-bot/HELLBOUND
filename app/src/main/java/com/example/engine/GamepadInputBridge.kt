package com.example.engine

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import kotlin.math.abs

/**
 * Bridges Android Bluetooth / USB Gamepad hardware inputs directly to the active GameEngine.
 */
object GamepadInputBridge {

    @Volatile
    var activeEngine: GameEngine? = null

    fun onGenericMotionEvent(event: MotionEvent): Boolean {
        val engine = activeEngine ?: return false
        val isJoystick = (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
            (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        if (!isJoystick || event.action != MotionEvent.ACTION_MOVE) return false

        val lx = deadzone(event.getAxisValue(MotionEvent.AXIS_X))
        val ly = deadzone(-event.getAxisValue(MotionEvent.AXIS_Y))
        engine.input.moveX = lx
        engine.input.moveY = ly

        val rx = deadzone(event.getAxisValue(MotionEvent.AXIS_Z))
        val ry = deadzone(event.getAxisValue(MotionEvent.AXIS_RZ))
        if (rx != 0f || ry != 0f) {
            engine.input.addLookDelta(rx * 3.8f, -ry * 2.8f)
        }

        val rTrigger = maxOf(
            event.getAxisValue(MotionEvent.AXIS_RTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_GAS)
        )
        val lTrigger = maxOf(
            event.getAxisValue(MotionEvent.AXIS_LTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_BRAKE)
        )
        engine.input.firing = rTrigger > 0.35f
        engine.input.aiming = lTrigger > 0.35f
        return true
    }

    fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val engine = activeEngine ?: return false
        if ((event.source and InputDevice.SOURCE_GAMEPAD) != InputDevice.SOURCE_GAMEPAD &&
            (event.source and InputDevice.SOURCE_JOYSTICK) != InputDevice.SOURCE_JOYSTICK
        ) {
            return false
        }
        return when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_A -> {
                if (engine.cutscene.active) engine.skipCutscene() else engine.input.coverPressed = true
                true
            }
            KeyEvent.KEYCODE_BUTTON_B -> { engine.input.crouchPressed = true; true }
            KeyEvent.KEYCODE_BUTTON_X -> { engine.input.reloadPressed = true; true }
            KeyEvent.KEYCODE_BUTTON_Y -> { engine.input.switchWeaponPressed = true; true }
            KeyEvent.KEYCODE_BUTTON_R1 -> { engine.input.grenadePressed = true; true }
            KeyEvent.KEYCODE_BUTTON_L1 -> { engine.input.sprinting = true; true }
            KeyEvent.KEYCODE_BUTTON_R2 -> { engine.input.firing = true; true }
            KeyEvent.KEYCODE_BUTTON_L2 -> { engine.input.aiming = true; true }
            KeyEvent.KEYCODE_BUTTON_THUMBR -> { engine.input.meleePressed = true; true }
            KeyEvent.KEYCODE_DPAD_UP -> { engine.input.interactPressed = true; true }
            KeyEvent.KEYCODE_BUTTON_START -> { engine.paused = !engine.paused; true }
            else -> false
        }
    }

    fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        val engine = activeEngine ?: return false
        if ((event.source and InputDevice.SOURCE_GAMEPAD) != InputDevice.SOURCE_GAMEPAD &&
            (event.source and InputDevice.SOURCE_JOYSTICK) != InputDevice.SOURCE_JOYSTICK
        ) {
            return false
        }
        return when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_L1 -> { engine.input.sprinting = false; true }
            KeyEvent.KEYCODE_BUTTON_R2 -> { engine.input.firing = false; true }
            KeyEvent.KEYCODE_BUTTON_L2 -> { engine.input.aiming = false; true }
            else -> false
        }
    }

    private fun deadzone(value: Float): Float = if (abs(value) < 0.14f) 0f else value
}
