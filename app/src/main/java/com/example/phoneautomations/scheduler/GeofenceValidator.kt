package com.example.phoneautomations.scheduler

import com.example.phoneautomations.data.TriggerType

/** Pure JVM helper for validating geofence settings (radius 100–1000 m, enter vs exit). */
object GeofenceValidator {
    const val MIN_RADIUS_METERS = 100
    const val MAX_RADIUS_METERS = 1000

    fun clampRadius(radiusMeters: Int): Int =
        radiusMeters.coerceIn(MIN_RADIUS_METERS, MAX_RADIUS_METERS)

    fun isValidCoordinates(latitude: Double, longitude: Double): Boolean {
        if (latitude.isNaN() || longitude.isNaN()) return false
        if (latitude == 0.0 && longitude == 0.0) return false
        return latitude in -90.0..90.0 && longitude in -180.0..180.0
    }

    fun isLocationTrigger(type: TriggerType): Boolean =
        type == TriggerType.LOCATION_ENTER || type == TriggerType.LOCATION_EXIT

    fun transitionLabel(isEnter: Boolean): String =
        if (isEnter) TriggerType.LOCATION_ENTER.name else TriggerType.LOCATION_EXIT.name
}
