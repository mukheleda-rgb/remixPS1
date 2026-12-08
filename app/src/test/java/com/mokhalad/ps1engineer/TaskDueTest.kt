package com.mokhalad.ps1engineer
import org.junit.Test
import org.junit.Assert.*
import java.time.LocalDate
class TaskDueTest {
 @Test fun dueDates(){val today=LocalDate.of(2027,1,2);assertTrue(taskDue("2027-01-01",today));assertTrue(taskDue("2027-01-02",today));assertFalse(taskDue("2027-01-03",today));assertFalse(taskDue("",today));assertFalse(taskDue("invalid",today))}
}
