package com.mokhalad.ps1engineer
import org.junit.Assert.*
import org.junit.Test
class ReportSnapshotTest {
 @Test fun searchByNameOrDate(){
    val r=ReportSnapshot("synthetic","Test report","2027-01-01",0,null,null,null)
    assertTrue(r.matches(" TEST "))
    assertTrue(r.matches("2027-01"))
    assertFalse(r.matches("other"))
 }
}
