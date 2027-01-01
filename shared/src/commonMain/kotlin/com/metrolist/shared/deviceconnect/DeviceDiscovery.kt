/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * LAN service discovery (mDNS/NSD). The platform actual uses Android NsdManager /
 * desktop JmDNS. The [context] is the platform application context (Android: Context).
 * [onError] is invoked for asynchronous registration/discovery failures so the caller
 * (the manager) can surface them in the in-app debug log.
 */

package com.metrolist.shared.deviceconnect

internal const val DEVICE_CONNECT_DEVICE_ID_TXT_KEY = "deviceId"
internal const val DEVICE_CONNECT_DEVICE_NAME_TXT_KEY = "deviceName"
internal const val DEVICE_CONNECT_DEVICE_TYPE_TXT_KEY = "deviceType"
private const val DEVICE_CONNECT_JAM_TXT_KEY = "jam"
private const val DEVICE_CONNECT_JAM_TXT_VALUE = "1"
private const val DEVICE_CONNECT_DISCOVERY_NAME_MAX_CHARS = 48

internal fun deviceConnectDiscoveryTxtRecords(
    deviceId: String,
    deviceName: String,
    deviceType: DeviceConnectDeviceType,
    jam: Boolean = false,
): Map<String, String> =
    buildMap {
        put(DEVICE_CONNECT_DEVICE_ID_TXT_KEY, deviceId)
        put(
            DEVICE_CONNECT_DEVICE_NAME_TXT_KEY,
            sanitizeDeviceName(deviceName)
                .take(DEVICE_CONNECT_DISCOVERY_NAME_MAX_CHARS)
                .dropLastWhile(Char::isHighSurrogate),
        )
        put(DEVICE_CONNECT_DEVICE_TYPE_TXT_KEY, deviceType.wireName)
        if (jam) put(DEVICE_CONNECT_JAM_TXT_KEY, DEVICE_CONNECT_JAM_TXT_VALUE)
    }

internal fun deviceConnectNameFromTxtRecord(valueFor: (String) -> String?): String =
    sanitizeDeviceName(valueFor(DEVICE_CONNECT_DEVICE_NAME_TXT_KEY).orEmpty())

internal fun deviceConnectTypeFromTxtRecord(valueFor: (String) -> String?): DeviceConnectDeviceType =
    DeviceConnectDeviceType.fromWireName(valueFor(DEVICE_CONNECT_DEVICE_TYPE_TXT_KEY))

internal fun deviceConnectJamFromTxtRecord(valueFor: (String) -> String?): Boolean =
    valueFor(DEVICE_CONNECT_JAM_TXT_KEY) == DEVICE_CONNECT_JAM_TXT_VALUE

expect class DeviceDiscoveryController(
    context: Any,
    onError: (message: String, throwable: Throwable?) -> Unit,
    onClosed: () -> Unit = {},
    onFailure: () -> Unit = {},
) {
    fun registerService(
        deviceId: String,
        deviceName: String,
        port: Int,
        deviceType: DeviceConnectDeviceType = DeviceConnectDeviceType.UNKNOWN,
        jam: Boolean = false,
    )

    suspend fun unregisterService()

    fun startDiscovery(
        onFound: (DiscoveredDevice) -> Unit,
        onLost: (DiscoveredDevice) -> Unit,
    )

    suspend fun stopDiscovery()

    suspend fun close()
}

data class DiscoveredDevice(
    val serviceName: String,
    val deviceId: String,
    val deviceName: String,
    val host: String,
    val port: Int,
    val deviceType: DeviceConnectDeviceType = DeviceConnectDeviceType.UNKNOWN,
    /** Whether the device hosts a jam that people nearby can ask to join. */
    val jam: Boolean = false,
)
