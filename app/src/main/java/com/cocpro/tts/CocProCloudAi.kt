package com.cocpro.tts

import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/** Calls Coc Pro Cloud using a signed-in Firebase user ID token, never an embedded AI secret. */
internal object CocProCloudAi {
 private const val ENDPOINT="https://ojurbbilutcblibtjkqx.supabase.co/functions/v1/coc-pro-ai-v1"
 fun request(firebaseIdToken:String, prompt:String):String {
  require(firebaseIdToken.length in 100..10000){"Đăng nhập tài khoản Firebase trước."}
  require(prompt.isNotBlank()&&prompt.length<=12000){"Nội dung vượt giới hạn."}
  val c=URL(ENDPOINT).openConnection() as HttpsURLConnection
  try {
   c.instanceFollowRedirects=false;c.requestMethod="POST";c.connectTimeout=15000;c.readTimeout=60000;c.doOutput=true
   c.setRequestProperty("Authorization","Bearer "+firebaseIdToken)
   c.setRequestProperty("Content-Type","application/json; charset=utf-8")
   val body=JSONObject().put("action","generate").put("app","voice").put("prompt",prompt)
   c.outputStream.use{it.write(body.toString().toByteArray(Charsets.UTF_8))}
   val status=c.responseCode
   if(status!=200)throw IllegalStateException(when(status){
    401->"Phiên đăng nhập Firebase hết hạn hoặc không hợp lệ."
    429->"Đã hết hạn mức AI miễn phí hôm nay."
    503->"Máy chủ AI tạm thời không sẵn sàng."
    else->"Cóc Pro Cloud lỗi HTTP "+status
   })
   return JSONObject(c.inputStream.bufferedReader().use{it.readText()}).optString("text").trim().ifBlank{error("AI không có phản hồi.")}
  }finally{c.disconnect()}
 }
}
