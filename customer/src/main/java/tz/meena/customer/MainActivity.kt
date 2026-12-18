package tz.meena.customer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private val Navy = Color(0xFF081426)
private val Panel = Color(0xFF13243A)
private val Green = Color(0xFF00D68F)
private fun request(base:String,key:String,path:String,body:String):String {
    val c=URL(base.trimEnd('/')+path).openConnection() as HttpURLConnection
    c.requestMethod="POST"; c.connectTimeout=15000; c.readTimeout=15000
    c.setRequestProperty("apikey",key); c.setRequestProperty("Authorization","Bearer $key")
    c.setRequestProperty("Content-Type","application/json"); c.doOutput=true
    c.outputStream.use { it.write(body.toByteArray()) }
    val stream=if(c.responseCode in 200..299)c.inputStream else c.errorStream
    val result=stream.bufferedReader().use{it.readText()}
    if(c.responseCode !in 200..299) throw Exception(result)
    return result
}
class MainActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent { CustomerScreen() }}
}
@Composable fun CustomerScreen(){
 var base by remember { mutableStateOf("") }; var key by remember { mutableStateOf("") }
 var password by remember { mutableStateOf("") }; var payload by remember { mutableStateOf<JSONArray?>(null) }
 var message by remember { mutableStateOf("Enter today's access password to view published tips.") }
 var busy by remember { mutableStateOf(false) }; val scope= rememberCoroutineScope()
 MaterialTheme(colorScheme=darkColorScheme(primary=Green,background=Navy,surface=Panel)){
  Column(Modifier.fillMaxSize().background(Navy).padding(20.dp)) {
   Text("MEENA TIPS",color=Green,fontSize=28.sp,fontWeight=FontWeight.Black)
   Text("DAILY FOOTBALL INSIGHTS",color=Color.LightGray,fontSize=12.sp)
   Spacer(Modifier.height(22.dp))
   OutlinedTextField(base,{base=it},label={Text("Supabase project URL")},singleLine=true,modifier=Modifier.fillMaxWidth())
   OutlinedTextField(key,{key=it},label={Text("Supabase publishable / anon key")},singleLine=true,modifier=Modifier.fillMaxWidth())
   OutlinedTextField(password,{password=it},label={Text("Today's password")},visualTransformation=PasswordVisualTransformation(),singleLine=true,modifier=Modifier.fillMaxWidth())
   Spacer(Modifier.height(12.dp))
   Button(onClick={
    if(base.isBlank()||key.isBlank()||password.isBlank()){message="Enter the project URL, publishable key and daily password.";return@Button}
    busy=true; scope.launch { try { val result=withContext(Dispatchers.IO){request(base,key,"/rest/v1/rpc/meena_customer_get_tips",JSONObject().put("p_password",password).toString())}; payload=JSONArray(result); message="Access granted"; }catch(e:Exception){message="Could not load tips: ${e.message}"}; busy=false }
   },enabled=!busy,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Green,contentColor=Navy)){Text(if(busy)"LOADING..." else "UNLOCK TODAY'S TIPS",fontWeight=FontWeight.Bold)}
   Text(message,color=Color.LightGray,modifier=Modifier.padding(vertical=12.dp))
   payload?.let { days -> LazyColumn(verticalArrangement=Arrangement.spacedBy(12.dp)) {
    items(days.length()){i-> val day=days.getJSONObject(i)
     Card(colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(16.dp),modifier=Modifier.fillMaxWidth()){
      Column(Modifier.padding(14.dp)){
       Text(day.optString("title","Daily Tips"),color=Green,fontWeight=FontWeight.Bold,fontSize=18.sp)
       Text(day.optString("tip_date"),color=Color.LightGray,fontSize=12.sp)
       val tips=day.optJSONArray("tips")?:JSONArray()
       for(j in 0 until tips.length()){val t=tips.getJSONObject(j)
        HorizontalDivider(color=Color.DarkGray,modifier=Modifier.padding(vertical=8.dp))
        Text("${t.optString("home_team")} vs ${t.optString("away_team")}",color=Color.White,fontWeight=FontWeight.Bold)
        Text("Prediction: ${t.optString("prediction")}",color=Color.LightGray)
        Text("Odds: ${t.optString("odds")}     Result: ${t.optString("result")}",color=Green)
       }
      }
     }
    }
   }}
  }
 }
}
