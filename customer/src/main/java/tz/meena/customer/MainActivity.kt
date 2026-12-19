package tz.meena.customer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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

private const val SUPABASE_URL = "https://hclgguciyhdqaqsvuddp.supabase.co"
private const val SUPABASE_KEY = "sb_publishable_6WzBBcoIz8YABVp2KlHh8A_vSOOKbJU"

private val Navy = Color(0xFF081426)
private val Panel = Color(0xFF13243A)
private val Blue = Color(0xFF168BFF)

private fun request(base: String, key: String, path: String, body: String): String {
    val c = URL(base.trimEnd('/') + path).openConnection() as HttpURLConnection
    c.requestMethod = "POST"
    c.connectTimeout = 15000
    c.readTimeout = 15000
    c.setRequestProperty("apikey", key)
    c.setRequestProperty("Authorization", "Bearer $key")
    c.setRequestProperty("Content-Type", "application/json")
    c.doOutput = true
    c.outputStream.use { it.write(body.toByteArray()) }
    val code = c.responseCode
    val stream = if (code in 200..299) c.inputStream else c.errorStream
    val result = stream.bufferedReader().use { it.readText() }
    c.disconnect()
    if (code !in 200..299) throw Exception(result)
    return result
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { CustomerScreen() }
    }
}

@Composable
fun CustomerScreen() {
    var password by remember { mutableStateOf("") }
    var payload by remember { mutableStateOf<JSONArray?>(null) }
    var hasAccess by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Enter today's password to view the tips.") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    MaterialTheme(colorScheme = darkColorScheme(primary = Blue, background = Navy, surface = Panel)) {
        Column(Modifier.fillMaxSize().background(Navy).padding(20.dp)) {
            Text("MEENA TIPS", color = Blue, fontSize = 28.sp, fontWeight = FontWeight.Black)
            Text("DAILY FOOTBALL INSIGHTS", color = Color.LightGray, fontSize = 12.sp)
            Spacer(Modifier.height(20.dp))

            if (!hasAccess) {
                Text("WELCOME", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Enter the current daily password to unlock all published tips.", color = Color.LightGray)
                Spacer(Modifier.height(18.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Today's password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        if (password.isBlank()) {
                            message = "Please enter today's password."
                            return@Button
                        }
                        busy = true
                        scope.launch {
                            try {
                                val result = withContext(Dispatchers.IO) {
                                    request(
                                        SUPABASE_URL,
                                        SUPABASE_KEY,
                                        "/rest/v1/rpc/meena_customer_get_tips",
                                        JSONObject().put("p_password", password).toString()
                                    )
                                }
                                payload = JSONArray(result)
                                hasAccess = true
                                message = "Access granted"
                            } catch (e: Exception) {
                                message = "Could not unlock tips. Check password and internet, then try again."
                            } finally {
                                busy = false
                            }
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Blue, contentColor = Color.White)
                ) {
                    Text(if (busy) "PLEASE WAIT..." else "UNLOCK TODAY'S TIPS", fontWeight = FontWeight.Bold)
                }
                Text(message, color = Color.LightGray, modifier = Modifier.padding(top = 12.dp))
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("TODAY'S TIPS", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text("Your access is active", color = Blue, fontSize = 12.sp)
                    }
                    TextButton(onClick = {
                        hasAccess = false
                        payload = null
                        password = ""
                        message = "Enter today's password to view the tips."
                    }) { Text("LOCK", color = Blue) }
                }
                Spacer(Modifier.height(12.dp))
                val days = payload
                if (days == null || days.length() == 0) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Panel),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(18.dp)) {
                            Text("ACCESS GRANTED", color = Blue, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Spacer(Modifier.height(8.dp))
                            Text("There are no published tips yet. Please check again later.", color = Color.White)
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(days.length()) { i ->
                            val day = days.getJSONObject(i)
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Panel),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(14.dp)) {
                                    Text(day.optString("title", "Daily Tips"), color = Blue, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                    Text(day.optString("tip_date"), color = Color.LightGray, fontSize = 12.sp)
                                    val tips = day.optJSONArray("tips") ?: JSONArray()
                                    if (tips.length() == 0) {
                                        Text("No matches added for this day yet.", color = Color.LightGray, modifier = Modifier.padding(top = 10.dp))
                                    }
                                    for (j in 0 until tips.length()) {
                                        val tip = tips.getJSONObject(j)
                                        HorizontalDivider(color = Color.DarkGray, modifier = Modifier.padding(vertical = 8.dp))
                                        Text(
                                            "${tip.optString("home_team")} vs ${tip.optString("away_team")}",
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                        val competition = tip.optString("competition")
                                        if (competition.isNotBlank() && competition != "null") {
                                            Text(competition, color = Color.LightGray, fontSize = 12.sp)
                                        }
                                        Text("Prediction: ${tip.optString("prediction")}", color = Color.LightGray)
                                        Text("Odds: ${tip.optString("odds")}", color = Blue, fontWeight = FontWeight.Bold)
                                        Text("Result: ${tip.optString("result", "PENDING")}", color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
