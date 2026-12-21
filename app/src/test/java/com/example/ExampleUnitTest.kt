package com.example

import com.example.data.DefaultNameBank
import com.example.data.RegionalNameBank
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun all_regional_and_default_names_are_facebook_valid() {
        for ((iso, pool) in RegionalNameBank.allPools()) {
            val allNames = pool.maleFirst + pool.femaleFirst + pool.last
            for (name in allNames) {
                assertTrue(
                    "Invalid FB name '$name' in pool $iso",
                    DefaultNameBank.isValidFacebookNamePart(name)
                )
            }
        }
        for (i in 0 until 400) {
            val male = DefaultNameBank.getName("male", i)
            val female = DefaultNameBank.getName("female", i)
            assertTrue(DefaultNameBank.isValidFacebookNamePart(male.first))
            assertTrue(DefaultNameBank.isValidFacebookNamePart(male.second))
            assertTrue(DefaultNameBank.isValidFacebookNamePart(female.first))
            assertTrue(DefaultNameBank.isValidFacebookNamePart(female.second))
        }
    }

    @Test
    fun custom_name_sanitizer_filters_md_titles_and_diacritics() {
        val mdSpace = DefaultNameBank.resolveNamePair("MD Rahim Khan", "male", 0, "88017")
        assertEquals("Rahim", mdSpace.first)
        assertEquals("Khan", mdSpace.second)

        val mdPipe = DefaultNameBank.resolveNamePair("MD|Karim", "male", 0, "88017")
        assertTrue(DefaultNameBank.isValidFacebookNamePart(mdPipe.first))
        assertTrue(mdPipe.first != "Md" && mdPipe.first != "MD")
        assertEquals("Karim", mdPipe.second)

        val mdOnly = DefaultNameBank.resolveNamePair("MD", "male", 0, "88017")
        assertTrue(DefaultNameBank.isValidFacebookNamePart(mdOnly.first))
        assertTrue(DefaultNameBank.isValidFacebookNamePart(mdOnly.second))

        val accented = DefaultNameBank.resolveNamePair("Sékou|Touré", "male", 0, "22467")
        assertEquals("Sekou", accented.first)
        assertEquals("Toure", accented.second)
    }

    @Test
    fun regional_locale_mapping_matches_country_ranges() {
        assertEquals("bn_IN", RegionalNameBank.getLocaleForRange("88017"))
        assertEquals("id_ID", RegionalNameBank.getLocaleForRange("62812"))
        assertEquals("fr_FR", RegionalNameBank.getLocaleForRange("22467"))
        assertEquals("hi_IN", RegionalNameBank.getLocaleForRange("9198"))
        assertEquals("el_GR", RegionalNameBank.getLocaleForRange("3069"))
    }
}
