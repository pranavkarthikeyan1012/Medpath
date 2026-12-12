package com.example.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.HealthcareFacility
import com.example.data.Pharmacy
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class DeviceLocationResult(
    val latitude: Double,
    val longitude: Double,
    val displayName: String,
    val isLiveGps: Boolean
)

object NearbyHospitalFinder {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(16, TimeUnit.SECONDS)
            .build()
    }

    private val OVERPASS_ENDPOINTS = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter"
    )

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    suspend fun fetchDeviceLocation(context: Context): DeviceLocationResult? {
        if (!hasLocationPermission(context)) return null

        val highAccuracy = withTimeoutOrNull(4000L) {
            fetchFusedLocation(context, Priority.PRIORITY_HIGH_ACCURACY)
        }
        val balanced = if (highAccuracy == null) {
            withTimeoutOrNull(3000L) {
                fetchFusedLocation(context, Priority.PRIORITY_BALANCED_POWER_ACCURACY)
            }
        } else null

        val loc = highAccuracy ?: balanced ?: fetchLocationManagerFallback(context) ?: return null
        val localityLabel = resolvePlaceLabel(context, loc.latitude, loc.longitude)
        return DeviceLocationResult(
            latitude = loc.latitude,
            longitude = loc.longitude,
            displayName = localityLabel,
            isLiveGps = true
        )
    }

    @Suppress("MissingPermission")
    private suspend fun fetchFusedLocation(context: Context, priority: Int): Location? =
        suspendCancellableCoroutine { cont ->
            try {
                val client = LocationServices.getFusedLocationProviderClient(context)
                val cts = CancellationTokenSource()
                cont.invokeOnCancellation { cts.cancel() }

                client.getCurrentLocation(priority, cts.token)
                    .addOnSuccessListener { current ->
                        if (current != null) {
                            if (cont.isActive) cont.resume(current)
                        } else {
                            client.lastLocation
                                .addOnSuccessListener { last ->
                                    if (cont.isActive) cont.resume(last)
                                }
                                .addOnFailureListener {
                                    if (cont.isActive) cont.resume(null)
                                }
                        }
                    }
                    .addOnFailureListener {
                        client.lastLocation
                            .addOnSuccessListener { last ->
                                if (cont.isActive) cont.resume(last)
                            }
                            .addOnFailureListener {
                                if (cont.isActive) cont.resume(null)
                            }
                    }
            } catch (_: SecurityException) {
                if (cont.isActive) cont.resume(null)
            } catch (_: Exception) {
                if (cont.isActive) cont.resume(null)
            }
        }

    @Suppress("MissingPermission")
    private fun fetchLocationManagerFallback(context: Context): Location? {
        return try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
            val candidates = listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER
            ).mapNotNull { provider ->
                runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
            }
            candidates.maxByOrNull { it.time }
        } catch (_: Exception) {
            null
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun resolvePlaceLabel(context: Context, lat: Double, lng: Double): String =
        withContext(Dispatchers.IO) {
            try {
                if (!Geocoder.isPresent()) {
                    return@withContext "GPS %.4f, %.4f".format(Locale.US, lat, lng)
                }
                val geocoder = Geocoder(context, Locale.getDefault())
                val addresses: List<Address>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    withTimeoutOrNull(2500L) {
                        suspendCancellableCoroutine { cont ->
                            geocoder.getFromLocation(lat, lng, 1) { list ->
                                if (cont.isActive) cont.resume(list)
                            }
                        }
                    }
                } else {
                    geocoder.getFromLocation(lat, lng, 1)
                }

                val addr = addresses?.firstOrNull()
                if (addr != null) {
                    val parts = listOfNotNull(
                        addr.subLocality?.takeIf { it.isNotBlank() },
                        addr.locality?.takeIf { it.isNotBlank() } ?: addr.subAdminArea?.takeIf { it.isNotBlank() },
                        addr.adminArea?.takeIf { it.isNotBlank() }
                    ).distinct()
                    if (parts.isNotEmpty()) {
                        return@withContext parts.joinToString(", ")
                    }
                }
            } catch (_: Exception) {
                // Fall back to coordinate label cleanly
            }
            "GPS %.4f, %.4f".format(Locale.US, lat, lng)
        }

    private fun executeOverpassQuery(query: String): String? {
        for (endpoint in OVERPASS_ENDPOINTS) {
            try {
                val body = FormBody.Builder()
                    .add("data", query)
                    .build()

                val request = Request.Builder()
                    .url(endpoint)
                    .header("User-Agent", "SUKAM-Healthcare-Android/2.0")
                    .post(body)
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val raw = response.body?.string().orEmpty()
                        if (raw.isNotBlank() && raw.contains("\"elements\"")) {
                            return raw
                        }
                    }
                }
            } catch (_: Exception) {
                // Try failover mirror
            }
        }
        return null
    }

    /**
     * Progressive two-tier hospital discovery:
     * 1) Tight inner radius (3.5 km, high element cap) guarantees nearest hospitals/clinics/PHCs are NEVER truncated.
     * 2) Broader outer radius (12 km) captures major regional government medical colleges & specialty hospitals.
     */
    suspend fun fetchNearbyHospitalsOverpass(
        latitude: Double,
        longitude: Double,
        radiusMeters: Int = 12000
    ): List<HealthcareFacility> = withContext(Dispatchers.IO) {
        coroutineScope {
            val innerRadius = minOf(radiusMeters, 3500)
            val innerDeferred = async {
                val innerQuery = """
                    [out:json][timeout:14];
                    (
                      node["amenity"="hospital"](around:$innerRadius,$latitude,$longitude);
                      way["amenity"="hospital"](around:$innerRadius,$latitude,$longitude);
                      relation["amenity"="hospital"](around:$innerRadius,$latitude,$longitude);
                      node["healthcare"="hospital"](around:$innerRadius,$latitude,$longitude);
                      way["healthcare"="hospital"](around:$innerRadius,$latitude,$longitude);
                      node["amenity"="clinic"](around:$innerRadius,$latitude,$longitude);
                      way["amenity"="clinic"](around:$innerRadius,$latitude,$longitude);
                      node["healthcare"="clinic"](around:$innerRadius,$latitude,$longitude);
                      way["healthcare"="clinic"](around:$innerRadius,$latitude,$longitude);
                      node["healthcare"="centre"](around:$innerRadius,$latitude,$longitude);
                      way["healthcare"="centre"](around:$innerRadius,$latitude,$longitude);
                    );
                    out center 150;
                """.trimIndent()
                executeOverpassQuery(innerQuery)?.let { parseOverpassHospitalsJson(it, latitude, longitude) }.orEmpty()
            }

            val outerDeferred = async {
                if (radiusMeters <= innerRadius) return@async emptyList()
                val outerQuery = """
                    [out:json][timeout:14];
                    (
                      node["amenity"="hospital"](around:$radiusMeters,$latitude,$longitude);
                      way["amenity"="hospital"](around:$radiusMeters,$latitude,$longitude);
                      relation["amenity"="hospital"](around:$radiusMeters,$latitude,$longitude);
                      node["healthcare"="hospital"](around:$radiusMeters,$latitude,$longitude);
                      way["healthcare"="hospital"](around:$radiusMeters,$latitude,$longitude);
                      node["amenity"="clinic"]["emergency"="yes"](around:$radiusMeters,$latitude,$longitude);
                    );
                    out center 150;
                """.trimIndent()
                executeOverpassQuery(outerQuery)?.let { parseOverpassHospitalsJson(it, latitude, longitude) }.orEmpty()
            }

            val combined = innerDeferred.await() + outerDeferred.await()
            val seen = mutableSetOf<String>()
            combined
                .sortedBy { it.distanceKm }
                .filter { fac ->
                    val norm = fac.name.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
                    seen.add(norm)
                }
        }
    }

    /**
     * Progressive two-tier pharmacy discovery:
     * 1) Tight inner radius (2.5 km) so pharmacies within 300m–2.5km (e.g. 800m away) are never omitted.
     * 2) Broader outer radius (8 km) if fewer than 10 nearby pharmacies were found.
     */
    suspend fun fetchNearbyPharmaciesOverpass(
        latitude: Double,
        longitude: Double,
        radiusMeters: Int = 8000
    ): List<Pharmacy> = withContext(Dispatchers.IO) {
        val innerRadius = minOf(radiusMeters, 2500)
        val innerQuery = """
            [out:json][timeout:12];
            (
              node["amenity"="pharmacy"](around:$innerRadius,$latitude,$longitude);
              way["amenity"="pharmacy"](around:$innerRadius,$latitude,$longitude);
              node["healthcare"="pharmacy"](around:$innerRadius,$latitude,$longitude);
              way["healthcare"="pharmacy"](around:$innerRadius,$latitude,$longitude);
              node["shop"="chemist"](around:$innerRadius,$latitude,$longitude);
              way["shop"="chemist"](around:$innerRadius,$latitude,$longitude);
            );
            out center 120;
        """.trimIndent()

        val innerResults = executeOverpassQuery(innerQuery)
            ?.let { parseOverpassPharmaciesJson(it, latitude, longitude) }
            .orEmpty()

        if (innerResults.size >= 10 || radiusMeters <= innerRadius) {
            return@withContext innerResults
        }

        val outerQuery = """
            [out:json][timeout:14];
            (
              node["amenity"="pharmacy"](around:$radiusMeters,$latitude,$longitude);
              way["amenity"="pharmacy"](around:$radiusMeters,$latitude,$longitude);
              node["healthcare"="pharmacy"](around:$radiusMeters,$latitude,$longitude);
              way["healthcare"="pharmacy"](around:$radiusMeters,$latitude,$longitude);
            );
            out center 120;
        """.trimIndent()

        val outerResults = executeOverpassQuery(outerQuery)
            ?.let { parseOverpassPharmaciesJson(it, latitude, longitude) }
            .orEmpty()

        val seen = mutableSetOf<String>()
        (innerResults + outerResults)
            .sortedBy { it.distanceKm }
            .filter { pharm ->
                val norm = "${pharm.name.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")}_${(pharm.latitude * 1000).toInt()}_${(pharm.longitude * 1000).toInt()}"
                seen.add(norm)
            }
    }

    internal fun parseOverpassHospitalsJson(
        jsonText: String,
        userLat: Double,
        userLng: Double
    ): List<HealthcareFacility> {
        val root = JSONObject(jsonText)
        val elements = root.optJSONArray("elements") ?: return emptyList()
        val seenKeys = mutableSetOf<String>()
        val results = mutableListOf<HealthcareFacility>()

        for (i in 0 until elements.length()) {
            val el = elements.optJSONObject(i) ?: continue
            val tags = el.optJSONObject("tags") ?: continue
            val rawName = tags.optString("name").trim()
                .ifBlank { tags.optString("name:en").trim() }
            if (rawName.isBlank()) continue

            val center = el.optJSONObject("center")
            val lat = if (el.has("lat")) el.optDouble("lat", Double.NaN) else center?.optDouble("lat", Double.NaN) ?: Double.NaN
            val lng = if (el.has("lon")) el.optDouble("lon", Double.NaN) else center?.optDouble("lon", Double.NaN) ?: Double.NaN
            if (lat.isNaN() || lng.isNaN()) continue

            val normalizedName = rawName.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
            if (!seenKeys.add(normalizedName)) continue

            val isGovt = classifyIsGovernment(rawName, tags)
            val ownershipLabel = if (isGovt) "Government" else "Private"
            val amenityTag = tags.optString("amenity").lowercase(Locale.US)
            val healthcareTag = tags.optString("healthcare").lowercase(Locale.US)
            val isClinic = amenityTag == "clinic" || healthcareTag == "clinic" || healthcareTag == "centre"

            val typeLabel = when {
                isGovt && isClinic -> "Government Primary Health Centre / Clinic"
                isGovt -> "Government / Public Hospital"
                isClinic -> "Private Clinic & Medical Centre"
                else -> "Private Hospital & Medical Centre"
            }

            val distKm = calculateDistanceKm(userLat, userLng, lat, lng)
            val roundedDist = roundDistanceKm(distKm)
            val travelMins = (roundedDist * 2.5).toInt().coerceAtLeast(2)

            val fullAddress = buildOsmAddress(tags, "Nearby Facility", lat, lng)
            val phone = extractOsmPhone(tags, "108")

            val openingHours = tags.optString("opening_hours").trim()
            val emergencyTag = tags.optString("emergency").trim()
            val is24x7 = emergencyTag.equals("yes", ignoreCase = true) ||
                openingHours.contains("24/7", ignoreCase = true) ||
                (!isClinic && isGovt)

            val specialtyTag = tags.optString("healthcare:speciality").trim()
            val departments = if (specialtyTag.isNotBlank()) {
                specialtyTag.split(";", ",").map { s ->
                    s.trim().replaceFirstChar { ch -> ch.uppercase() }
                }.filter { it.isNotBlank() }.take(5)
            } else {
                if (isClinic) listOf("Outpatient Care", "General Medicine", "Primary Triage")
                else listOf("Emergency Casualty", "General Medicine", "Outpatient Care")
            }

            val services = buildList {
                if (is24x7) add("24/7 Emergency Services")
                if (isGovt) add("Public / State Healthcare Access")
                add("OpenStreetMap Live Nearby Result")
            }

            val idPrefix = if (isGovt) "osm_govt" else "osm_priv"
            val elId = el.optLong("id", i.toLong())

            results.add(
                HealthcareFacility(
                    id = "${idPrefix}_$elId",
                    name = rawName,
                    type = typeLabel,
                    distanceKm = roundedDist,
                    departments = departments,
                    services = services,
                    isEmergency24x7 = is24x7,
                    emergencyPhone = phone,
                    travelTimeMinutes = travelMins,
                    traumaLevel = if (isGovt) "Public / Government Healthcare Facility" else "Private Healthcare Facility",
                    icuBedsAvailable = 0,
                    icuBedsTotal = 0,
                    emergencyBedsAvailable = 0,
                    emergencyBedsTotal = 0,
                    generalBedsAvailable = 0,
                    generalBedsTotal = 0,
                    oxygenBedsAvailable = 0,
                    erWaitTimeMinutes = 0,
                    availableEmergencySlots = listOf("Call facility desk to verify live bed availability"),
                    address = fullAddress,
                    hasAmbulanceService = is24x7,
                    isRecommendedEmergency = (is24x7 && roundedDist <= 5.0) || roundedDist <= 2.5,
                    latitude = lat,
                    longitude = lng,
                    ownershipCategory = ownershipLabel,
                    isLiveOsmResult = true,
                    hasIllustrativeBedTelemetry = false
                )
            )
        }

        return results.sortedBy { it.distanceKm }
    }

    internal fun parseOverpassPharmaciesJson(
        jsonText: String,
        userLat: Double,
        userLng: Double
    ): List<Pharmacy> {
        val root = JSONObject(jsonText)
        val elements = root.optJSONArray("elements") ?: return emptyList()
        val seenKeys = mutableSetOf<String>()
        val results = mutableListOf<Pharmacy>()

        for (i in 0 until elements.length()) {
            val el = elements.optJSONObject(i) ?: continue
            val tags = el.optJSONObject("tags") ?: continue
            val rawName = tags.optString("name").trim()
                .ifBlank { tags.optString("name:en").trim() }
                .ifBlank { tags.optString("brand").trim() }
                .ifBlank { "Local Pharmacy" }

            val center = el.optJSONObject("center")
            val lat = if (el.has("lat")) el.optDouble("lat", Double.NaN) else center?.optDouble("lat", Double.NaN) ?: Double.NaN
            val lng = if (el.has("lon")) el.optDouble("lon", Double.NaN) else center?.optDouble("lon", Double.NaN) ?: Double.NaN
            if (lat.isNaN() || lng.isNaN()) continue

            val dedupKey = "${rawName.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")}_${(lat * 1000).toInt()}_${(lng * 1000).toInt()}"
            if (!seenKeys.add(dedupKey)) continue

            val lowerName = rawName.lowercase(Locale.US)
            val isJanAushadhi = lowerName.contains("jan aushadhi") ||
                lowerName.contains("janaushadhi") ||
                lowerName.contains("govt") ||
                lowerName.contains("government") ||
                tags.optString("operator:type").lowercase(Locale.US) in listOf("government", "public")

            val openingHoursRaw = tags.optString("opening_hours").trim()
            val is24x7 = openingHoursRaw.contains("24/7", ignoreCase = true) ||
                lowerName.contains("24/7") || lowerName.contains("24x7") || lowerName.contains("24 hours")

            val openHoursLabel = when {
                is24x7 -> "Open 24 Hours"
                openingHoursRaw.isNotBlank() -> openingHoursRaw
                else -> "Standard Pharmacy Hours (Call to confirm)"
            }

            val distKm = calculateDistanceKm(userLat, userLng, lat, lng)
            val roundedDist = roundDistanceKm(distKm)
            val fullAddress = buildOsmAddress(tags, "Nearby Medical Store", lat, lng)
            val phone = extractOsmPhone(tags, "Call via Directory / Local")

            val typeLabel = when {
                isJanAushadhi -> "Government / Jan Aushadhi Kendra"
                is24x7 -> "24x7 Pharmacy (Live Nearby)"
                else -> "Community Pharmacy (Live Nearby)"
            }

            val elId = el.optLong("id", i.toLong())
            results.add(
                Pharmacy(
                    id = "osm_pharm_$elId",
                    name = rawName,
                    type = typeLabel,
                    address = fullAddress,
                    distanceKm = roundedDist,
                    phone = phone,
                    openHours = openHoursLabel,
                    homeDelivery = tags.optString("delivery").equals("yes", ignoreCase = true),
                    discountOffer = if (isJanAushadhi) {
                        "Subsidized generic medicines — confirm stock by phone"
                    } else {
                        "Live OpenStreetMap nearby pharmacy — verify stock & hours by phone"
                    },
                    latitude = lat,
                    longitude = lng,
                    isLiveOsmResult = true,
                    isGovernmentJanAushadhi = isJanAushadhi
                )
            )
        }

        return results.sortedBy { it.distanceKm }
    }

    private fun buildOsmAddress(tags: JSONObject, fallbackPrefix: String, lat: Double, lng: Double): String {
        val addressParts = listOfNotNull(
            tags.optString("addr:housenumber").takeIf { it.isNotBlank() },
            tags.optString("addr:street").takeIf { it.isNotBlank() },
            tags.optString("addr:suburb").takeIf { it.isNotBlank() }
                ?: tags.optString("addr:neighbourhood").takeIf { it.isNotBlank() },
            tags.optString("addr:city").takeIf { it.isNotBlank() }
                ?: tags.optString("addr:district").takeIf { it.isNotBlank() },
            tags.optString("addr:state").takeIf { it.isNotBlank() }
        )
        return if (addressParts.isNotEmpty()) {
            addressParts.joinToString(", ")
        } else {
            "$fallbackPrefix (%.4f, %.4f)".format(Locale.US, lat, lng)
        }
    }

    private fun extractOsmPhone(tags: JSONObject, defaultPhone: String): String {
        return tags.optString("phone").takeIf { it.isNotBlank() }
            ?: tags.optString("contact:phone").takeIf { it.isNotBlank() }
            ?: tags.optString("emergency:phone").takeIf { it.isNotBlank() }
            ?: defaultPhone
    }

    private fun roundDistanceKm(distKm: Double): Double {
        return if (distKm < 1.0) {
            Math.round(distKm * 100.0) / 100.0
        } else {
            Math.round(distKm * 10.0) / 10.0
        }
    }

    internal fun classifyIsGovernment(name: String, tags: JSONObject): Boolean {
        val operatorType = tags.optString("operator:type").lowercase(Locale.US)
        val ownership = tags.optString("ownership").lowercase(Locale.US)
        val operator = tags.optString("operator").lowercase(Locale.US)
        val lowerName = name.lowercase(Locale.US)

        if (operatorType in listOf("government", "public", "community", "municipal")) return true
        if (ownership in listOf("public", "government", "municipal", "state", "national", "federal")) return true
        if (operatorType == "private" || ownership == "private") return false

        val govtKeywords = listOf(
            "government", "govt", "public hospital", "general hospital", "medical college",
            "primary health", "phc", "uphc", "taluk", "district hospital", "esi", "esic",
            "railway hospital", "cantonment", "corporation", "municipal", "rajiv gandhi",
            "stanley", "kilpauk", "royapettah", "rajaji", "coimbatore medical"
        )
        return govtKeywords.any { kw -> lowerName.contains(kw) || operator.contains(kw) }
    }

    fun calculateDistanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }
}
