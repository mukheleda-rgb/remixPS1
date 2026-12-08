package com.mokhalad.ps1engineer
import org.junit.Assert.*
import org.junit.Test
class SmartEntryTest {
 @Test fun onlySelectedCellChanges(){
  val t=DailyTable(listOf(WebTankMath.Row("00:00",mapOf("B1" to 12.0,"B2" to 20.0)),WebTankMath.Row("02:00",emptyMap())),emptyMap())
  val n=applyTankEdits(t,listOf(OcrEdit(0,"B1",15.0)))
  assertEquals(15.0,n.rows[0].levels["B1"]!!,0.0)
  assertEquals(20.0,n.rows[0].levels["B2"]!!,0.0)
  assertEquals(t.rows[1],n.rows[1])
 }
 @Test(expected=IllegalArgumentException::class) fun cannotOverwriteBalance(){
  applyFlowEdits(FlowDay(WebFlowMath.empty(),WebFlowMath.empty(),"WQ"),true,listOf(OcrEdit(0,"WQ",10.0)))
 }
 @Test fun recognizesNumericCandidates(){assertEquals(listOf("125","٣٤٫٥"),ocrTokens("B1 125 ٣٤٫٥"))}
}
