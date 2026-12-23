package ir.mahdisaman.app
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
 private val prefs by lazy {
  val master=MasterKey.Builder(this).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
  EncryptedSharedPreferences.create(this,"secure_settings",master,EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
 }
 override fun onCreate(savedInstanceState:Bundle?){ super.onCreate(savedInstanceState)
  setContent { MaterialTheme(colorScheme=darkColorScheme(primary=Color(0xFFB7D7C2),background=Color(0xFF101713),surface=Color(0xFF18221C))) {
   AssistantScreen(prefs.getString("api_key","")?: "", {prefs.edit().putString("api_key",it).apply()})
  } }
 }
}
data class ChatMessage(val text:String,val user:Boolean)
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun AssistantScreen(initialKey:String,onSave:(String)->Unit){
 var apiKey by remember { mutableStateOf(initialKey) }; var draft by remember { mutableStateOf(initialKey) }
 var showSettings by remember { mutableStateOf(initialKey.isBlank()) }; var input by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }
 val messages=remember { mutableStateListOf(ChatMessage("سلام. من دستیار حقوقی مهدی سامان هستم. پرسش یا متن پرونده را وارد کنید. برای پاسخ آنلاین ابتدا کلید API را در تنظیمات ثبت کنید.",false)) }
 val scope= rememberCoroutineScope(); val client= remember { OkHttpClient.Builder().connectTimeout(30,TimeUnit.SECONDS).readTimeout(120,TimeUnit.SECONDS).build() }
 Scaffold(topBar={TopAppBar(title={Column { Text("مهدی سامان"); Text("دستیار حقوقی ایران",style=MaterialTheme.typography.labelSmall) }},actions={IconButton(onClick={draft=apiKey;showSettings=true}){Icon(Icons.Default.Settings,contentDescription="تنظیمات")}})},bottomBar={
  Surface(tonalElevation=3.dp){Row(Modifier.fillMaxWidth().padding(10.dp),verticalAlignment=Alignment.CenterVertically){
   OutlinedTextField(value=input,onValueChange={input=it},modifier=Modifier.weight(1f),placeholder={Text("پرسش حقوقی خود را بنویسید…")},maxLines=4)
   Spacer(Modifier.width(8.dp)); Button(enabled=!busy&&input.isNotBlank(),onClick={
    val q=input.trim();input="";messages.add(ChatMessage(q,true));busy=true
    scope.launch { try { val a=withContext(Dispatchers.IO){ask(client,apiKey,q)};messages.add(ChatMessage(a,false)) }
     catch(e:Exception){messages.add(ChatMessage("خطا: "+(e.message?:"ارتباط ناموفق"),false))} finally{busy=false} }
   }){Text("ارسال")}
  }}
 }){ padding-> Column(Modifier.fillMaxSize().padding(padding).background(MaterialTheme.colorScheme.background)){
  LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal=12.dp),contentPadding=PaddingValues(vertical=12.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
   items(messages){m->Row(Modifier.fillMaxWidth(),horizontalArrangement=if(m.user)Arrangement.Start else Arrangement.End){
    Surface(color=if(m.user)Color(0xFF24382C) else Color(0xFF202A24),shape=RoundedCornerShape(16.dp),modifier=Modifier.fillMaxWidth(.92f)){
     Text(m.text,Modifier.padding(14.dp),textAlign=TextAlign.Start,color=Color(0xFFF0F4F0))
    }
   }}
  }
  if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
  if(apiKey.isBlank()) Text("برای فعال شدن پاسخ آنلاین، کلید OpenAI API را در تنظیمات وارد کنید.",Modifier.fillMaxWidth().padding(8.dp),color=MaterialTheme.colorScheme.error,textAlign=TextAlign.Center)
 }}
 if(showSettings) AlertDialog(onDismissRequest={if(apiKey.isNotBlank())showSettings=false},title={Text("تنظیم اتصال هوش مصنوعی")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
  Text("کلید API در حافظه رمزگذاری‌شده همین دستگاه ذخیره می‌شود؛ آن را در اختیار دیگران قرار ندهید.")
  OutlinedTextField(value=draft,onValueChange={draft=it},label={Text("OpenAI API Key")},singleLine=true)
  Text("مدل پیش‌فرض: gpt-5.2 با reasoning effort بالا",style=MaterialTheme.typography.bodySmall)
  Text("هزینه استفاده طبق تعرفه حساب OpenAI محاسبه می‌شود.",style=MaterialTheme.typography.bodySmall)
 }},confirmButton={TextButton(onClick={apiKey=draft.trim();onSave(apiKey);showSettings=false}){Text("ذخیره")}},dismissButton={if(apiKey.isNotBlank())TextButton(onClick={showSettings=false}){Text("انصراف")}})
}
private fun ask(client:OkHttpClient,key:String,question:String):String{
 require(key.isNotBlank()){"ابتدا کلید API را از تنظیمات وارد کنید."}
 val instructions="تو دستیار و استراتژیست حقوقی متخصص حقوق جمهوری اسلامی ایران هستی. فارسی، دقیق و ساختارمند پاسخ بده. مواد قانونی و رویه قضایی را فقط در صورت اطمینان ذکر کن و هرگز شماره ماده، رأی وحدت رویه یا نظریه مشورتی جعل نکن. میان قانون لازم‌الاجرا، رأی وحدت رویه، نظریه مشورتی و تحلیل خود تفکیک کن. نقاط قوت و ضعف، بار اثبات، ادله لازم، ایرادات شکلی و راهبرد عملی را بررسی کن. استدلال پنهان را افشا نکن؛ نتیجه و دلایل قابل ارائه را بیان کن."
 val body=JSONObject().put("model","gpt-5.2").put("reasoning",JSONObject().put("effort","high")).put("instructions",instructions).put("input",question)
 val req=Request.Builder().url("https://api.openai.com/v1/responses").header("Authorization","Bearer $key").header("Content-Type","application/json").post(body.toString().toRequestBody("application/json".toMediaType())).build()
 client.newCall(req).execute().use { res->
  val raw=res.body?.string().orEmpty()
  if(!res.isSuccessful) throw IllegalStateException("خطای سرویس ${res.code}: "+try{JSONObject(raw).optJSONObject("error")?.optString("message")?:raw.take(300)}catch(_:Exception){raw.take(300)})
  val json=JSONObject(raw);json.optString("output_text").takeIf{it.isNotBlank()}?.let{return it}
  val out=json.optJSONArray("output")?:throw IllegalStateException("پاسخ متنی دریافت نشد.")
  val parts=mutableListOf<String>()
  for(i in 0 until out.length()){val c=out.optJSONObject(i)?.optJSONArray("content")?:continue;for(j in 0 until c.length())c.optJSONObject(j)?.optString("text")?.takeIf{it.isNotBlank()}?.let(parts::add)}
  return parts.joinToString("\n").ifBlank{"پاسخ متنی قابل نمایش دریافت نشد."}
 }
}
