package dev.red74.conclaude

import android.view.InputDevice
import android.view.KeyEvent

/**
 * One way to move everywhere: outside a game the gamepad sends the same keys as the remote, so hub, menus and
 * pages react to both alike. In a game the gamepad goes to the game untouched.
 */
object Controls {
    fun fromGamepad(source: Int): Boolean =
        source and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
            source and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK

    /** The remote's key for a gamepad button, or null when the button does nothing outside a game. */
    fun remoteKey(gamepadKey: Int): Int? = when (gamepadKey) {
        KeyEvent.KEYCODE_BUTTON_A -> KeyEvent.KEYCODE_DPAD_CENTER
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> KeyEvent.KEYCODE_BACK
        KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_MENU -> KeyEvent.KEYCODE_MENU
        KeyEvent.KEYCODE_BUTTON_L1 -> KeyEvent.KEYCODE_PAGE_UP
        KeyEvent.KEYCODE_BUTTON_R1 -> KeyEvent.KEYCODE_PAGE_DOWN
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT,
        KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER,
        -> gamepadKey
        else -> null
    }

    /** The same key press as if it came from the remote: the web engine would keep a gamepad's key for games. */
    fun asRemote(event: KeyEvent, key: Int) =
        KeyEvent(event.downTime, event.eventTime, event.action, key, event.repeatCount, 0, -1, 0, 0, InputDevice.SOURCE_KEYBOARD)

    /** The connected gamepad's name in the form browsers give it, or null when there is none. */
    fun gamepadId(): String? = InputDevice.getDeviceIds().asSequence()
        .mapNotNull { InputDevice.getDevice(it) }
        .firstOrNull { !it.isVirtual && it.sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD }
        ?.let { String.format(java.util.Locale.ROOT, "%s (STANDARD GAMEPAD Vendor: %04x Product: %04x)", it.name, it.vendorId, it.productId) }

    /** Pointer step in dp: small at first for precision, faster while the key is held. */
    fun pointerStep(repeat: Int): Int = (10 + repeat * 4).coerceAtMost(48)
}
