package com.example.data

object TamilNaduDirectory {
    val districts: List<String> = listOf(
        "Ariyalur",
        "Chengalpattu",
        "Chennai",
        "Coimbatore",
        "Cuddalore",
        "Dharmapuri",
        "Dindigul",
        "Erode",
        "Kallakurichi",
        "Kancheepuram",
        "Kanyakumari",
        "Karur",
        "Krishnagiri",
        "Madurai",
        "Mayiladuthurai",
        "Nagapattinam",
        "Namakkal",
        "Perambalur",
        "Pudukkottai",
        "Ramanathapuram",
        "Ranipet",
        "Salem",
        "Sivaganga",
        "Tenkasi",
        "Thanjavur",
        "The Nilgiris",
        "Theni",
        "Thoothukudi",
        "Tiruchirappalli",
        "Tirunelveli",
        "Tirupattur",
        "Tiruppur",
        "Tiruvallur",
        "Tiruvannamalai",
        "Thiruvarur",
        "Vellore",
        "Villupuram",
        "Virudhunagar"
    )

    val indianStates: List<String> = listOf(
        "Tamil Nadu",
        "Puducherry",
        "Kerala",
        "Karnataka",
        "Andhra Pradesh",
        "Telangana",
        "Maharashtra",
        "Delhi",
        "Other"
    )

    val bloodGroups: List<String> = listOf(
        "A+ Positive",
        "A- Negative",
        "B+ Positive",
        "B- Negative",
        "AB+ Positive",
        "AB- Negative",
        "O+ Positive",
        "O- Negative",
        "Unknown"
    )

    val genders: List<String> = listOf(
        "Male",
        "Female",
        "Non-binary",
        "Prefer not to say"
    )

    val emergencyRelationships: List<String> = listOf(
        "Spouse",
        "Parent",
        "Child",
        "Sibling",
        "Relative",
        "Friend",
        "Caregiver"
    )

    val supportedLanguages: List<String> = listOf(
        "English",
        "Tamil (தமிழ்)",
        "Hindi (हिन्दी)",
        "Telugu (తెలుగు)",
        "Kannada (ಕನ್ನಡ)",
        "Malayalam (മലയാളം)"
    )

    data class DistrictCoords(val district: String, val lat: Double, val lng: Double)

    val districtCoordinates: Map<String, DistrictCoords> = mapOf(
        "Chennai" to DistrictCoords("Chennai", 13.0827, 80.2707),
        "Coimbatore" to DistrictCoords("Coimbatore", 11.0168, 76.9558),
        "Madurai" to DistrictCoords("Madurai", 9.9252, 78.1198),
        "Tiruchirappalli" to DistrictCoords("Tiruchirappalli", 10.7905, 78.7047),
        "Salem" to DistrictCoords("Salem", 11.6643, 78.1460),
        "Tirunelveli" to DistrictCoords("Tirunelveli", 8.7139, 77.7567),
        "Vellore" to DistrictCoords("Vellore", 12.9165, 79.1325),
        "Erode" to DistrictCoords("Erode", 11.3410, 77.7172),
        "Thanjavur" to DistrictCoords("Thanjavur", 10.7870, 79.1378),
        "Thoothukudi" to DistrictCoords("Thoothukudi", 8.7642, 78.1348)
    )
}
