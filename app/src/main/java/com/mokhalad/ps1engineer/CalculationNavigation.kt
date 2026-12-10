package com.mokhalad.ps1engineer
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun CalculationNavigation(ar:Boolean, modifier:Modifier=Modifier, openReadings:()->Unit){
    Column(modifier,verticalArrangement=Arrangement.spacedBy(12.dp)){
        Text(if(ar)"الحسابات المرتبطة بالقراءات اليومية" else "Daily reading calculations",style=MaterialTheme.typography.titleLarge)
        Text(if(ar)"تظهر نتائج الحسابات الحالية في جداول الخزانات والاستلام والضخ. المعادلات بحاجة إلى اعتماد هندسي." else "Existing results appear in tank and flow tables. Equations require engineering validation.")
        Button(onClick=openReadings,modifier=Modifier.fillMaxWidth()){Text(if(ar)"فتح جداول الحسابات والقراءات" else "Open calculation and reading tables")}
    }
}
