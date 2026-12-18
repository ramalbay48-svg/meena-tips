package tz.meena.admin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private val Navy=Color(0xFF081426); private val Panel=Color(0xFF13243A); private val Green=Color(0xFF00D68F)
private fun post(base:String,key:String,token:String,path:String,body:String):String{
 val c=URL(base.trimEnd('/')+path).openConnection() as HttpURLConnection
 c.requestMethod="POST";c.connectTimeout=15000;c.readTimeout=15000
 c.setRequestProperty("apikey",key);c.setRequestProperty("Authorization","Bearer ${if(token.isBlank())key else token}")
 c.setRequestProperty("Content-Type","application/json");c.doOutput=true;c.outputStream.use{it.write(body.toByteArray())}
 val s=if(c.responseCode in 200..299)c.inputStream else c.errorStream;val out=s.bufferedReader().use{it.readText()}
 if(c.responseCode !in 200..299)throw Exception(out);return out
}
class MainActivity:ComponentActivity(){override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent{AdminScreen()}}}
@Composable fun AdminScreen(){
 var base by remember{mutableStateOf("")};var key by remember{mutableStateOf("")};var email by remember{mutableStateOf("")};var loginPass by remember{mutableStateOf("")};var newPass by remember{mutableStateOf("")}
 var token by remember{mutableStateOf("")};var message by remember{mutableStateOf("Sign in with your authorized MEENA TIPS admin account.")};var busy by remember{mutableStateOf(false)}
 val scope= rememberCoroutineScope()
 MaterialTheme(colorScheme=darkColorScheme(primary=Green,background=Navy,surface=Panel)){
  Column(Modifier.fillMaxSize().background(Navy).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
   Text("MEENA TIPS",color=Green,fontSize=27.sp,fontWeight=FontWeight.Black)
   Text("ADMIN CONTROL CENTER",color=Color.LightGray,fontSize=12.sp)
   OutlinedTextField(base,{base=it},label={Text("Supabase project URL")},singleLine=true,modifier=Modifier.fillMaxWidth())
   OutlinedTextField(key,{key=it},label={Text("Supabase publishable / anon key")},singleLine=true,modifier=Modifier.fillMaxWidth())
   OutlinedTextField(email,{email=it},label={Text("Admin email")},singleLine=true,modifier=Modifier.fillMaxWidth())
   OutlinedTextField(loginPass,{loginPass=it},label={Text("Admin login password")},visualTransformation=PasswordVisualTransformation(),singleLine=true,modifier=Modifier.fillMaxWidth())
   Button(onClick={
    busy=true;scope.launch{try{val res=withContext(Dispatchers.IO){post(base,key,"","/auth/v1/token?grant_type=password",JSONObject().put("email",email).put("password",loginPass).toString())};token=JSONObject(res).getString("access_token");message="Signed in. Admin access is checked by Supabase."; }catch(e:Exception){message="Sign in failed: ${e.message}"};busy=false}
   },enabled=!busy,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Green,contentColor=Navy)){Text("SIGN IN",fontWeight=FontWeight.Bold)}
   HorizontalDivider(color=Color.DarkGray)
   Text("DAILY CUSTOMER PASSWORD",color=Green,fontWeight=FontWeight.Bold)
   OutlinedTextField(newPass,{newPass=it},label={Text("New shared password (minimum 6 characters)")},visualTransformation=PasswordVisualTransformation(),singleLine=true,modifier=Modifier.fillMaxWidth())
   Button(onClick={
    if(token.isBlank()){message="Sign in first.";return@Button}
    busy=true;scope.launch{try{withContext(Dispatchers.IO){post(base,key,token,"/rest/v1/rpc/meena_set_daily_password",JSONObject().put("p_new_password",newPass).toString())};message="Daily customer password updated. Previous password is now invalid.";newPass="";}catch(e:Exception){message="Update failed: ${e.message}"};busy=false}
   },enabled=!busy&&token.isNotBlank(),modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Green,contentColor=Navy)){Text("UPDATE DAILY PASSWORD",fontWeight=FontWeight.Bold)}
   Card(colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(14.dp)){Text(message,color=Color.White,modifier=Modifier.padding(14.dp))}
   Text("Admin account must be listed in public.meena_admins. Never share your password or service-role key.",color=Color.LightGray,fontSize=11.sp)
  }
 }
}
