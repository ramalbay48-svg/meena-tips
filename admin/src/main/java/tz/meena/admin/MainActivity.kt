package tz.meena.admin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val SUPABASE_URL = "https://hclgguciyhdqaqsvuddp.supabase.co"
private const val SUPABASE_KEY = "sb_publishable_6WzBBcoIz8YABVp2KlHh8A_vSOOKbJU"
private val Navy = Color(0xFF081426)
private val Panel = Color(0xFF13243A)
private val Green = Color(0xFF00D68F)

private fun api(method: String, path: String, token: String, body: String? = null): String {
    val c = (URL(SUPABASE_URL.trimEnd('/') + path).openConnection() as HttpURLConnection)
    c.requestMethod = method
    c.connectTimeout = 15000
    c.readTimeout = 15000
    c.setRequestProperty("apikey", SUPABASE_KEY)
    c.setRequestProperty("Authorization", "Bearer " + if (token.isBlank()) SUPABASE_KEY else token)
    c.setRequestProperty("Content-Type", "application/json")
    c.setRequestProperty("Prefer", "return=representation")
    if (body != null) {
        c.doOutput = true
        c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
    }
    val code = c.responseCode
    val stream = if (code in 200..299) c.inputStream else c.errorStream
    val result = stream?.bufferedReader()?.use { it.readText() } ?: ""
    c.disconnect()
    if (code !in 200..299) throw Exception(result.ifBlank { "HTTP $code" })
    return result
}

private data class TipDay(val id: String, val date: String, val title: String, val published: Boolean)
private data class MatchTip(
    val id: String, val home: String, val away: String, val competition: String,
    val prediction: String, val odds: String, val result: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AdminScreen() }
    }
}

@Composable
private fun EntryField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, secret: Boolean = false) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) },
        singleLine = true, modifier = modifier.fillMaxWidth(),
        visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None
    )
}

@Composable
fun AdminScreen() {
    var email by remember { mutableStateOf("") }
    var loginPass by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("Sign in with your authorized MEENA TIPS admin account.") }
    var busy by remember { mutableStateOf(false) }
    var days by remember { mutableStateOf(listOf<TipDay>()) }
    var selectedDay by remember { mutableStateOf<TipDay?>(null) }
    var matches by remember { mutableStateOf(listOf<MatchTip>()) }
    var dayDate by remember { mutableStateOf("") }
    var dayTitle by remember { mutableStateOf("Daily Tips") }
    var home by remember { mutableStateOf("") }
    var away by remember { mutableStateOf("") }
    var competition by remember { mutableStateOf("") }
    var prediction by remember { mutableStateOf("") }
    var odds by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    fun loadDays() {
        scope.launch {
            busy = true
            try {
                val raw = withContext(Dispatchers.IO) {
                    api("GET", "/rest/v1/tip_days?select=*&order=tip_date.desc", token)
                }
                val arr = JSONArray(raw)
                val list = (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    TipDay(o.getString("id"), o.getString("tip_date"), o.optString("title", "Daily Tips"), o.optBoolean("is_published"))
                }
                days = list
                if (selectedDay != null) selectedDay = list.firstOrNull { it.id == selectedDay!!.id }
                message = "Loaded ${list.size} tip day(s)."
            } catch (e: Exception) { message = "Could not load days: ${e.message}" }
            busy = false
        }
    }

    fun loadMatches(day: TipDay) {
        selectedDay = day
        scope.launch {
            busy = true
            try {
                val raw = withContext(Dispatchers.IO) {
                    api("GET", "/rest/v1/match_tips?select=*&tip_day_id=eq.${day.id}&order=sort_order.asc,created_at.asc", token)
                }
                val arr = JSONArray(raw)
                matches = (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    MatchTip(o.getString("id"), o.getString("home_team"), o.getString("away_team"),
                        o.optString("competition", ""), o.getString("prediction"), o.getString("odds"), o.getString("result"))
                }
                message = "Loaded ${matches.size} match(es) for ${day.date}."
            } catch (e: Exception) { message = "Could not load matches: ${e.message}" }
            busy = false
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Green, background = Navy, surface = Panel)) {
        Column(
            Modifier.fillMaxSize().background(Navy).verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("MEENA TIPS", color = Green, fontSize = 27.sp, fontWeight = FontWeight.Black)
            Text("ADMIN CONTROL CENTER", color = Color.LightGray, fontSize = 12.sp)

            if (token.isBlank()) {
                EntryField(email, { email = it }, "Admin email")
                EntryField(loginPass, { loginPass = it }, "Admin login password", secret = true)
                Button(
                    onClick = {
                        busy = true
                        scope.launch {
                            try {
                                val raw = withContext(Dispatchers.IO) {
                                    api("POST", "/auth/v1/token?grant_type=password", "",
                                        JSONObject().put("email", email).put("password", loginPass).toString())
                                }
                                token = JSONObject(raw).getString("access_token")
                                message = "Signed in. Admin access is checked by Supabase."
                                loadDays()
                            } catch (e: Exception) { message = "Sign in failed: ${e.message}" }
                            busy = false
                        }
                    }, enabled = !busy && email.isNotBlank() && loginPass.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Navy)
                ) { Text("SIGN IN", fontWeight = FontWeight.Bold) }
            } else {
                Text("ADMIN SIGNED IN", color = Green, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { token = ""; days = emptyList(); matches = emptyList(); selectedDay = null }, modifier = Modifier.fillMaxWidth()) {
                    Text("SIGN OUT")
                }

                HorizontalDivider(color = Color.DarkGray)
                Text("DAILY CUSTOMER PASSWORD", color = Green, fontWeight = FontWeight.Bold)
                EntryField(newPass, { newPass = it }, "New shared password (minimum 6 characters)", secret = true)
                Button(
                    onClick = {
                        if (newPass.trim().length < 6) { message = "Password must contain at least 6 characters." }
                        else {
                            busy = true
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        api("POST", "/rest/v1/rpc/meena_set_daily_password", token,
                                            JSONObject().put("p_new_password", newPass).toString())
                                    }
                                    message = "Daily customer password updated. Previous password is now invalid."
                                    newPass = ""
                                } catch (e: Exception) { message = "Password update failed: ${e.message}" }
                                busy = false
                            }
                        }
                    }, enabled = !busy && newPass.trim().length >= 6, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Navy)
                ) { Text("UPDATE DAILY PASSWORD", fontWeight = FontWeight.Bold) }

                HorizontalDivider(color = Color.DarkGray)
                Text("CREATE TIP DAY", color = Green, fontWeight = FontWeight.Bold)
                EntryField(dayDate, { dayDate = it }, "Date: YYYY-MM-DD")
                EntryField(dayTitle, { dayTitle = it }, "Day title")
                Button(
                    onClick = {
                        if (!dayDate.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) message = "Enter date as YYYY-MM-DD."
                        else {
                            busy = true
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        api("POST", "/rest/v1/tip_days", token,
                                            JSONArray().put(JSONObject().put("tip_date", dayDate).put("title", dayTitle)).toString())
                                    }
                                    message = "Tip day created."
                                    dayDate = ""
                                    loadDays()
                                } catch (e: Exception) { message = "Could not create day: ${e.message}" }
                                busy = false
                            }
                        }
                    }, enabled = !busy, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Navy)
                ) { Text("CREATE DAY") }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("TIP DAYS", color = Green, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    TextButton(onClick = { loadDays() }) { Text("REFRESH") }
                }
                if (days.isEmpty()) Text("No tip days yet. Create a day above.", color = Color.LightGray)
                days.forEach { day ->
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(12.dp)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${day.date}  •  ${day.title}", color = Color.White, fontWeight = FontWeight.Bold)
                            Text(if (day.published) "PUBLISHED" else "DRAFT", color = if (day.published) Green else Color.Yellow)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { loadMatches(day) }, modifier = Modifier.weight(1f)) { Text("OPEN") }
                                OutlinedButton(onClick = {
                                    busy = true
                                    scope.launch {
                                        try {
                                            withContext(Dispatchers.IO) {
                                                api("PATCH", "/rest/v1/tip_days?id=eq.${day.id}", token,
                                                    JSONObject().put("is_published", !day.published).toString())
                                            }
                                            message = if (day.published) "Day unpublished." else "Day published to customers."
                                            loadDays()
                                        } catch (e: Exception) { message = "Publish update failed: ${e.message}" }
                                        busy = false
                                    }
                                }, modifier = Modifier.weight(1f)) { Text(if (day.published) "UNPUBLISH" else "PUBLISH") }
                            }
                        }
                    }
                }

                if (selectedDay != null) {
                    HorizontalDivider(color = Color.DarkGray)
                    Text("MATCHES • ${selectedDay!!.date}", color = Green, fontWeight = FontWeight.Bold)
                    EntryField(home, { home = it }, "Home team")
                    EntryField(away, { away = it }, "Away team")
                    EntryField(competition, { competition = it }, "Competition (optional)")
                    EntryField(prediction, { prediction = it }, "Prediction")
                    EntryField(odds, { odds = it }, "Odds (e.g. 1.85)")
                    Button(
                        onClick = {
                            val price = odds.toDoubleOrNull()
                            if (home.isBlank() || away.isBlank() || prediction.isBlank() || price == null || price <= 1.0) {
                                message = "Enter both teams, prediction, and valid odds greater than 1."
                            } else {
                                busy = true
                                scope.launch {
                                    try {
                                        val obj = JSONObject().put("tip_day_id", selectedDay!!.id)
                                            .put("home_team", home).put("away_team", away)
                                            .put("competition", competition).put("prediction", prediction)
                                            .put("odds", price).put("result", "PENDING")
                                        val path = if (editingId.isBlank()) "/rest/v1/match_tips" else "/rest/v1/match_tips?id=eq.$editingId"
                                        withContext(Dispatchers.IO) {
                                            api(if (editingId.isBlank()) "POST" else "PATCH", path, token,
                                                if (editingId.isBlank()) JSONArray().put(obj).toString() else obj.toString())
                                        }
                                        message = if (editingId.isBlank()) "Match tip added." else "Match tip updated."
                                        home = ""; away = ""; competition = ""; prediction = ""; odds = ""; editingId = ""
                                        loadMatches(selectedDay!!)
                                    } catch (e: Exception) { message = "Could not save match: ${e.message}" }
                                    busy = false
                                }
                            }
                        }, enabled = !busy, modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Navy)
                    ) { Text(if (editingId.isBlank()) "ADD MATCH" else "SAVE MATCH CHANGES") }
                    if (editingId.isNotBlank()) {
                        TextButton(onClick = { editingId = ""; home = ""; away = ""; competition = ""; prediction = ""; odds = "" }) {
                            Text("CANCEL EDIT")
                        }
                    }

                    if (matches.isEmpty()) Text("No matches added to this day yet.", color = Color.LightGray)
                    matches.forEach { match ->
                        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(12.dp)) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("${match.home} vs ${match.away}", color = Color.White, fontWeight = FontWeight.Bold)
                                if (match.competition.isNotBlank()) Text(match.competition, color = Color.LightGray, fontSize = 12.sp)
                                Text("${match.prediction}  •  Odds ${match.odds}", color = Color.White)
                                Text("RESULT: ${match.result}", color = when (match.result) { "WON" -> Green; "LOST" -> Color.Red; else -> Color.Yellow })
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                                    TextButton(onClick = {
                                        editingId = match.id; home = match.home; away = match.away
                                        competition = match.competition; prediction = match.prediction; odds = match.odds
                                    }) { Text("EDIT") }
                                    TextButton(onClick = {
                                        busy = true
                                        scope.launch {
                                            try {
                                                withContext(Dispatchers.IO) { api("DELETE", "/rest/v1/match_tips?id=eq.${match.id}", token) }
                                                message = "Match deleted."
                                                loadMatches(selectedDay!!)
                                            } catch (e: Exception) { message = "Delete failed: ${e.message}" }
                                            busy = false
                                        }
                                    }) { Text("DELETE", color = Color.Red) }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                                    listOf("PENDING", "WON", "LOST").forEach { status ->
                                        OutlinedButton(onClick = {
                                            busy = true
                                            scope.launch {
                                                try {
                                                    withContext(Dispatchers.IO) {
                                                        api("PATCH", "/rest/v1/match_tips?id=eq.${match.id}", token,
                                                            JSONObject().put("result", status).toString())
                                                    }
                                                    message = "Result updated to $status."
                                                    loadMatches(selectedDay!!)
                                                } catch (e: Exception) { message = "Result update failed: ${e.message}" }
                                                busy = false
                                            }
                                        }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp)) {
                                            Text(status, fontSize = 10.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(12.dp)) {
                Text(if (busy) "Please wait…" else message, color = Color.White, modifier = Modifier.padding(14.dp))
            }
            Text("Only the admin account listed in public.meena_admins can manage tips. Never share your login password or service-role key.", color = Color.LightGray, fontSize = 11.sp)
        }
    }
}
