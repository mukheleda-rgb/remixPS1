package com.mokhalad.ps1engineer
import org.junit.Test
import org.junit.Assert.*
class WorkDateTest {
 @Test fun validatesDates() { assertTrue(validWorkDate("")); assertTrue(validWorkDate("2028-02-29")); assertFalse(validWorkDate("2027-02-29")); assertFalse(validWorkDate("2027-1-1")) }
}
