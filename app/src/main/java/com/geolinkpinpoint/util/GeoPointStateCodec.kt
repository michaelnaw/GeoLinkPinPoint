package com.geolinkpinpoint.util

/**
 * Pure String encoding of a [GeoPoint] for SavedStateHandle persistence.
 *
 * Points A/B live only in the shared ViewModel; the app's primary flow backgrounds the
 * app between the two WhatsApp shares, so a process death would silently drop Point A.
 * MainViewModel writes each point through this codec into its SavedStateHandle and
 * restores it on recreation.
 *
 * Format: `<lat>,<lng>` or `<lat>,<lng>,<label>`. The label is last and the split is
 * bounded, so labels containing commas round-trip intact. `Double.toString`/`toDouble`
 * are locale-independent (always `.`), keeping the encoding stable across locales.
 */
object GeoPointStateCodec {

    fun encode(point: GeoPoint?): String? {
        point ?: return null
        return buildString {
            append(point.latitude)
            append(',')
            append(point.longitude)
            point.label?.let {
                append(',')
                append(it)
            }
        }
    }

    fun decode(value: String?): GeoPoint? {
        value ?: return null
        val parts = value.split(",", limit = 3)
        if (parts.size < 2) return null
        val lat = parts[0].toDoubleOrNull() ?: return null
        val lng = parts[1].toDoubleOrNull() ?: return null
        if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return null
        return GeoPoint(lat, lng, parts.getOrNull(2))
    }
}
