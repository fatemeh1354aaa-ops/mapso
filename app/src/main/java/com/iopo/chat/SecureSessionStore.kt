package com.iopo.chat

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class SecureSessionStore(context:Context){
    private val prefs=context.getSharedPreferences("iopo_session",Context.MODE_PRIVATE)
    private val alias="iopo_aes_session_key"
    private fun key():SecretKey{
        val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
        (ks.getKey(alias,null) as? SecretKey)?.let{return it}
        val gen=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore")
        gen.init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        return gen.generateKey()
    }
    fun save(s:IopoSession){
        val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key())
        val raw=JSONObject().put("a",s.accessToken).put("r",s.refreshToken).put("u",s.userId).put("e",s.email?:"").put("ev",s.emailVerified).put("pe",s.pendingEmail?:"").toString().toByteArray()
        val value=Base64.encodeToString(c.iv,Base64.NO_WRAP)+":"+Base64.encodeToString(c.doFinal(raw),Base64.NO_WRAP)
        prefs.edit().putString("value",value).apply()
    }
    fun load():IopoSession?{
        val v=prefs.getString("value",null)?:return null
        return try{
            val p=v.split(":",limit=2);val c=Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,Base64.decode(p[0],Base64.NO_WRAP)))
            val j=JSONObject(String(c.doFinal(Base64.decode(p[1],Base64.NO_WRAP))))
            IopoSession(j.getString("a"),j.getString("r"),j.getString("u"),j.optString("e").takeIf{it.isNotBlank()},j.optBoolean("ev",false),j.optString("pe").takeIf{it.isNotBlank()})
        }catch(_:Exception){clear();null}
    }
    fun clear(){prefs.edit().remove("value").apply()}
}
