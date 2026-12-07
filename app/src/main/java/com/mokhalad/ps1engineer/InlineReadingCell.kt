package com.mokhalad.ps1engineer

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun InlineReadingCell(value:String,width:Int,requester:FocusRequester?,next:FocusRequester?,hour:Boolean=false,onValue:(String)->Unit){
    var draft by remember{mutableStateOf(value)}
    var focused by remember{mutableStateOf(false)}
    val manager=LocalFocusManager.current
    LaunchedEffect(value,focused){if(!focused)draft=value}
    fun valid(s:String)=if(hour)Regex("(?:[01][0-9]|2[0-3]):[0-5][0-9]|24:00").matches(s) else s.isBlank()||parseNumber(s)!=null
    fun advance(){if(valid(draft)){if(next!=null)next.requestFocus() else manager.clearFocus()}}
    val border=if(!valid(draft))MaterialTheme.colorScheme.error else if(focused)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha=.35f)
    Box(Modifier.width(width.dp).height(48.dp).border(if(focused)2.dp else .5.dp,border).padding(4.dp),contentAlignment=Alignment.Center){
        BasicTextField(value=draft,onValueChange={s->draft=s.take(24);if(valid(draft))onValue(draft)},
            modifier=Modifier.fillMaxWidth().then(if(requester!=null)Modifier.focusRequester(requester)else Modifier).onFocusChanged{focused=it.isFocused}.onPreviewKeyEvent{
                if(it.key==Key.Enter){if(it.type==KeyEventType.KeyDown)advance();true}else false
            },singleLine=true,textStyle=TextStyle(color=MaterialTheme.colorScheme.onSurface,fontSize=12.sp,textAlign=TextAlign.Center,fontFamily=MaterialTheme.typography.bodySmall.fontFamily),cursorBrush=SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions=KeyboardOptions(keyboardType=if(hour)KeyboardType.Text else KeyboardType.Decimal,imeAction=if(next!=null)ImeAction.Next else ImeAction.Done),
            keyboardActions=KeyboardActions(onNext={advance()},onDone={advance()}))
    }
}
