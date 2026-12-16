package vn.cocpro.voice

import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import java.net.URL
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject

/** Portable Android integration source; wire into Voice UI after Android application scaffold exists. */
internal object CocProCloudVoice {
 private const val ENDPOINT="https://ojurbbilutcblibtjkqx.supabase.co/functions/v1/coc-pro-ai-v1"
 fun analyzeText(question:String):String {
  require(question.isNotBlank() && question.length<=12000)
  val session=FirebaseAuth.getInstance().currentUser ?: error("Cần đăng nhập Cóc Pro.")
  val token=Tasks.await(session.getIdToken(false),15,TimeUnit.SECONDS).token ?: error("Không có phiên Firebase.")
  val c=URL(ENDPOINT).openConnection() as HttpsURLConnection
  try{
   c.instanceFollowRedirects=false;c.requestMethod="POST";c.doOutput=true
   c.connectTimeout=15000;c.readTimeout=60000
   c.setRequestProperty("Authorization","Bearer "+token)
   c.setRequestProperty("Content-Type","application/json; charset=utf-8")
   val body=JSONObject().put("action","generate").put("app","voice").put("prompt",question)
   c.outputStream.use{it.write(body.toString().toByteArray(Charsets.UTF_8))}
   if(c.responseCode!=200)throw IllegalStateException("Cóc Pro Cloud trả về HTTP "+c.responseCode)
   return JSONObject(c.inputStream.bufferedReader().use{it.readText()}).optString("text").ifBlank{error("AI không trả lời.")}
  }finally{c.disconnect()}
 }
}
