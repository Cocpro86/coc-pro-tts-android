package com.cocpro.tts

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.net.URL
import java.net.URLEncoder
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.net.ssl.HttpsURLConnection
import java.security.KeyStore
import java.security.SecureRandom

/**
 * Shared Coc Pro Firebase email/password account, without borrowing another Android app's
 * google-services.json or embedding any server secret. Public project API key identifies Firebase.
 * Refresh token is AES-GCM encrypted with Android Keystore; password is never persisted.
 * Note: Google/Facebook-only identities need a provider-specific sign-in flow in a future version.
 */
internal class CocProVoiceAccount(private val context:Context){
 companion object{
  private const val PROJECT="coc-pro-truyen"
  private const val API_KEY="AIzaSyCWtmyGBDKcKYL-Wo9OI52qKvMZhJxxfU4"
  private const val KEY_ALIAS="cocpro_voice_firebase_refresh_v1"
 }
 private val prefs=context.getSharedPreferences("cocpro-voice-auth",Context.MODE_PRIVATE)
 private fun key():SecretKey{
  val store=KeyStore.getInstance("AndroidKeyStore");store.load(null)
  val found=store.getKey(KEY_ALIAS,null)
  if(found is SecretKey)return found
  return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply{
   init(KeyGenParameterSpec.Builder(KEY_ALIAS,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
    .setRandomizedEncryptionRequired(true).build())
  }.generateKey()
 }
 private fun seal(value:String):String{
  val c=Cipher.getInstance("AES/GCM/NoPadding")
  c.init(Cipher.ENCRYPT_MODE,key())
  val bytes=c.iv+c.doFinal(value.toByteArray(Charsets.UTF_8))
  return Base64.encodeToString(bytes,Base64.NO_WRAP)
 }
 private fun unseal(ciphertext:String):String{
  val raw=Base64.decode(ciphertext,Base64.NO_WRAP)
  require(raw.size>28)
  val c=Cipher.getInstance("AES/GCM/NoPadding")
  c.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,raw.copyOfRange(0,12)))
  return String(c.doFinal(raw.copyOfRange(12,raw.size)),Charsets.UTF_8)
 }
 val signedIn:Boolean get()=prefs.contains("refresh")
 val signedInEmail:String get()=prefs.getString("email","").orEmpty()
 fun signOut(){prefs.edit().clear().commit()}
 private fun post(url:String,body:String,contentType:String="application/json; charset=utf-8"):JSONObject{
  val c=URL(url).openConnection() as HttpsURLConnection
  try{
   c.instanceFollowRedirects=false;c.requestMethod="POST";c.doOutput=true
   c.connectTimeout=12000;c.readTimeout=20000
   c.setRequestProperty("Content-Type",contentType)
   c.outputStream.use{it.write(body.toByteArray(Charsets.UTF_8))}
   val status=c.responseCode
   if(status !in 200..299){
    // Do not echo raw provider errors (which could include account details).
    throw IllegalStateException(when(status){
     400,401->"Tài khoản hoặc phiên đăng nhập không hợp lệ. Kiểm tra email và mật khẩu."
     403->"Firebase không cho phép yêu cầu đăng nhập."
     429->"Quá nhiều lượt đăng nhập; thử lại sau."
     else->"Firebase trả HTTP "+status
    })
   }
   return JSONObject(c.inputStream.bufferedReader().use{it.readText().take(16384)})
  }finally{c.disconnect()}
 }
 @Synchronized fun signIn(email:String,password:String){
  require(android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()){"Email không hợp lệ."}
  require(password.isNotBlank()){"Nhập mật khẩu."}
  val response=post("https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key="+API_KEY,
   JSONObject().put("email",email.trim()).put("password",password).put("returnSecureToken",true).toString())
  val refresh=response.getString("refreshToken")
  val id=response.getString("idToken")
  require(refresh.length>=20&&id.length>=100)
  val expires=response.optLong("expiresIn",3600).coerceIn(60,3600)
  check(prefs.edit().putString("refresh",seal(refresh))
   .putString("id",seal(id)).putLong("expiry",System.currentTimeMillis()+expires*1000L-120000)
   .putString("email",email.trim()).commit()){"Không lưu được phiên đăng nhập."}
 }
 @Synchronized fun idToken():String{
  if(!signedIn)error("Hãy đăng nhập Cóc Pro Cloud bằng tài khoản Firebase.")
  try{
   if(System.currentTimeMillis()<prefs.getLong("expiry",0)){
    val token=unseal(prefs.getString("id","").orEmpty())
    if(token.length>=100)return token
   }
   val refresh=unseal(prefs.getString("refresh","").orEmpty())
   val form="grant_type=refresh_token&refresh_token="+URLEncoder.encode(refresh,"UTF-8")
   val response=post("https://securetoken.googleapis.com/v1/token?key="+API_KEY,
    form,"application/x-www-form-urlencoded")
   val newToken=response.getString("id_token")
   val newRefresh=response.getString("refresh_token")
   val expires=response.optLong("expires_in",3600).coerceIn(60,3600)
   check(prefs.edit().putString("id",seal(newToken)).putString("refresh",seal(newRefresh))
    .putLong("expiry",System.currentTimeMillis()+expires*1000L-120000).commit())
   return newToken
  }catch(e:Exception){
   // Revoked or damaged encrypted tokens require a fresh explicit sign-in.
   signOut()
   throw IllegalStateException("Phiên đăng nhập không còn hợp lệ. Đăng nhập lại Cóc Pro Cloud.")
  }
 }
}
