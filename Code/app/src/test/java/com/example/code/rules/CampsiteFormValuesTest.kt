package com.example.code.rules

import com.example.code.model.Campsite
import org.junit.Assert.assertEquals
import org.junit.Test

class CampsiteFormValuesTest {

    @Test
    fun savedCampsiteFillsEveryField() {
        val campsite = Campsite(
            name = "Pine Hollow", location = "Canmore", maxOccupancy = 6, pricePerNight = 42.5,
            description = "Quiet", tags = mutableListOf("lake", "dogs"),
            latitude = 51.1, longitude = -115.3, imagePath = ""
        )
        assertEquals(
            listOf("Pine Hollow", "Canmore", "6", "42.5", "Quiet", "lake, dogs", "51.1", "-115.3"),
            campsiteFormValues(campsite)
        )
    }

    @Test
    fun wholePricesHaveNoDecimal() {
        assertEquals("30", campsiteFormValues(Campsite(pricePerNight = 30.0))[3])
    }

    @Test
    fun unsetNumbersAreBlank() {
        val values = campsiteFormValues(Campsite())
        assertEquals("", values[2])
        assertEquals("", values[3])
        assertEquals("", values[6])
        assertEquals("", values[7])
    }

    @Test
    fun formValuesRoundTripThroughTheDraft() {
        val campsite = Campsite(
            name = "Pine Hollow", location = "Canmore", maxOccupancy = 6, pricePerNight = 42.5,
            description = "Quiet", tags = mutableListOf("lake", "dogs"),
            latitude = 51.1, longitude = -115.3
        )
        val v = campsiteFormValues(campsite)
        assertEquals(campsite, campsiteDraft(v[0], v[1], v[2], v[3], v[4], v[5],
            v[6].toDouble(), v[7].toDouble(), ""))
    }
}
