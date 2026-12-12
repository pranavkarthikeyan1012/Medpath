package com.example

import com.example.data.HealthDataManager
import com.example.location.NearbyHospitalFinder
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NearbyHospitalFinderTest {

    @Test
    fun `overpass parser classifies public and private hospitals and sorts by distance`() {
        val sampleJson = """
            {
              "elements": [
                {
                  "type": "node",
                  "id": 1001,
                  "lat": 11.0180,
                  "lon": 76.9580,
                  "tags": {
                    "name": "Ganga Medical Centre & Hospitals",
                    "amenity": "hospital",
                    "operator:type": "private",
                    "emergency": "yes",
                    "addr:city": "Coimbatore"
                  }
                },
                {
                  "type": "way",
                  "id": 1002,
                  "center": { "lat": 11.0170, "lon": 76.9562 },
                  "tags": {
                    "name": "District Government Head Quarters Hospital",
                    "amenity": "hospital",
                    "operator:type": "government",
                    "emergency": "yes",
                    "addr:street": "Avinashi Road",
                    "addr:city": "Coimbatore"
                  }
                },
                {
                  "type": "node",
                  "id": 1003,
                  "lat": 11.0180,
                  "lon": 76.9580,
                  "tags": {
                    "name": "Ganga Medical Centre & Hospitals",
                    "amenity": "hospital"
                  }
                }
              ]
            }
        """.trimIndent()

        // User located in Coimbatore (11.0168, 76.9558)
        val parsed = NearbyHospitalFinder.parseOverpassHospitalsJson(sampleJson, 11.0168, 76.9558)

        // Duplicate name deduplicated -> 2 results
        assertEquals(2, parsed.size)

        // Nearest should be the Government hospital at 11.0170, 76.9562
        val first = parsed[0]
        assertEquals("District Government Head Quarters Hospital", first.name)
        assertTrue(first.isPublicGovernment)
        assertTrue(first.isLiveOsmResult)
        assertFalse(first.hasIllustrativeBedTelemetry)

        val second = parsed[1]
        assertEquals("Ganga Medical Centre & Hospitals", second.name)
        assertFalse(second.isPublicGovernment)
        assertTrue(second.isLiveOsmResult)
        assertFalse(second.hasIllustrativeBedTelemetry)
        assertTrue(first.distanceKm <= second.distanceKm)
    }

    @Test
    fun `health data manager reorders facilities around current coordinates for both public and private`() {
        // Move user to Madurai (9.9252, 78.1198)
        HealthDataManager.updateUserLocation(9.9252, 78.1198, "Madurai, Tamil Nadu")
        val facilities = HealthDataManager.facilities.value

        val nearestGovt = facilities.first { it.isPublicGovernment }
        val nearestPrivate = facilities.first { !it.isPublicGovernment }

        assertTrue("Expected Madurai Rajaji Govt Hospital nearest, got ${nearestGovt.name}",
            nearestGovt.name.contains("Rajaji", ignoreCase = true))
        assertTrue("Expected Meenakshi Mission nearest private, got ${nearestPrivate.name}",
            nearestPrivate.name.contains("Meenakshi", ignoreCase = true))

        // Restore default Chennai coords for subsequent tests cleanly
        HealthDataManager.updateUserLocation(13.0827, 80.2707, "Chennai, Tamil Nadu (Enable GPS for Exact Area)")
    }

    @Test
    fun `overpass pharmacy parser finds sub km nearby pharmacies and classifies Jan Aushadhi`() {
        val sampleJson = """
            {
              "elements": [
                {
                  "type": "node",
                  "id": 2001,
                  "lat": 11.0240,
                  "lon": 76.9558,
                  "tags": {
                    "name": "Pradhan Mantri Jan Aushadhi Kendra",
                    "amenity": "pharmacy",
                    "opening_hours": "24/7",
                    "addr:street": "RS Puram"
                  }
                },
                {
                  "type": "node",
                  "id": 2002,
                  "lat": 11.0350,
                  "lon": 76.9600,
                  "tags": {
                    "name": "Sri Lakshmi Medicals",
                    "amenity": "pharmacy",
                    "phone": "+91 422 2541122"
                  }
                },
                {
                  "type": "node",
                  "id": 2003,
                  "lat": 11.0240,
                  "lon": 76.9558,
                  "tags": {
                    "name": "Pradhan Mantri Jan Aushadhi Kendra",
                    "amenity": "pharmacy"
                  }
                }
              ]
            }
        """.trimIndent()

        // User located at (11.0168, 76.9558) -> 11.0240 is ~0.80 km = 800 m north
        val parsed = NearbyHospitalFinder.parseOverpassPharmaciesJson(sampleJson, 11.0168, 76.9558)

        assertEquals(2, parsed.size)
        val nearest = parsed[0]
        assertEquals("Pradhan Mantri Jan Aushadhi Kendra", nearest.name)
        assertTrue(nearest.isLiveOsmResult)
        assertTrue(nearest.isGovernmentJanAushadhi)
        assertTrue(nearest.openHours.contains("24", ignoreCase = true))
        assertTrue("Expected distance < 1.0 km, got ${nearest.distanceKm}", nearest.distanceKm in 0.70..0.90)
        assertTrue(com.example.data.formatDistanceLabel(nearest.distanceKm).endsWith(" m"))
        assertEquals("800 m", com.example.data.formatDistanceLabel(0.8))
        assertEquals("2.4 km", com.example.data.formatDistanceLabel(2.4))
    }

    @Test
    fun `merging live nearby pharmacies drops distant 300km Chennai entries`() {
        HealthDataManager.updateUserLocation(11.0168, 76.9558, "Coimbatore, Tamil Nadu")
        val localJson = """
            {
              "elements": [
                {
                  "type": "node",
                  "id": 3001,
                  "lat": 11.0240,
                  "lon": 76.9558,
                  "tags": {
                    "name": "Neighborhood Meds 800m",
                    "amenity": "pharmacy"
                  }
                }
              ]
            }
        """.trimIndent()
        val liveNearby = NearbyHospitalFinder.parseOverpassPharmaciesJson(localJson, 11.0168, 76.9558)
        HealthDataManager.mergeLiveNearbyPharmacies(liveNearby)

        val currentPharmacies = HealthDataManager.pharmacies.value
        assertEquals("Neighborhood Meds 800m", currentPharmacies.first().name)
        assertTrue(
            "Distant >35 km Chennai fallback pharmacies should be excluded when live nearby pharmacies exist",
            currentPharmacies.all { it.distanceKm <= 35.0 }
        )

        // Restore default Chennai coords cleanly
        HealthDataManager.updateUserLocation(13.0827, 80.2707, "Chennai, Tamil Nadu (Enable GPS for Exact Area)")
    }
}
