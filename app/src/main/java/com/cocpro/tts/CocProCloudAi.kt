package com.cocpro.tts

import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/** Calls Coc Pro Cloud using a signed-in Firebase user ID token, never an embedded AI secret. */
internal object CocProCloudAi {
 private const val ENDPOINT="https://ojurbbilutcblibtjkqx.supabase.co/functions/v1/coc-pro-ai-v1"
 fun status(firebaseIdToken:String):String = call(firebaseIdToken,"status",null)
 fun request(firebaseIdToken:String, prompt:String):String = call(firebaseIdToken,"generate",prompt)
 private fun call(firebaseIdToken:String, action:String, prompt:String?):String {
  require(firebaseIdToken.length in 100..10000){"Đăng nhập tài khoản Firebase trước."}
  if(action=="generate")require(prompt!=null&&prompt.isNotBlank()&&prompt.length<=12000){"Nội dung vượt giới hạn."}
  val c=URL(ENDPOINT).openConnection() as HttpsURLConnection
  try {
   c.instanceFollowRedirects=false;c.requestMethod="POST";c.connectTimeout=15000;c.readTimeout=60000;c.doOutput=true
   c.setRequestProperty("Authorization","Bearer "+firebaseIdToken)
   c.setRequestProperty("Content-Type","application/json; charset=utf-8")
   val body=JSONObject().put("action",action)
   if(action=="generate")body.put("app","voice").put("mode","character").put("prompt",prompt)
   c.outputStream.use{it.write(body.toString().toByteArray(Charsets.UTF_8))}
   val status=c.responseCode
   if(status!=200)throw IllegalStateException(when(status){
    401->"Phiên đăng nhập Firebase hết hạn hoặc không hợp lệ."
    429->"Đã hết hạn mức AI miễn phí hôm nay."
    503->"Máy chủ AI tạm thời không sẵn sàng."
    else->"Cóc Pro Cloud lỗi HTTP "+status
   })
   val data=JSONObject(c.inputStream.bufferedReader().use{it.readText()})
   if(action=="status")return if(data.optBoolean("authenticated")&&data.optBoolean("quota_ready"))
    "Đã kết nối Cóc Pro Cloud. Tài khoản Firebase hợp lệ, máy chủ sẵn sàng." else
    "Firebase đã xác thực nhưng Cloud chưa sẵn sàng."
   return data.optString("text").trim().ifBlank{error("AI không có phản hồi.")}
  }finally{c.disconnect()}
 }
}
