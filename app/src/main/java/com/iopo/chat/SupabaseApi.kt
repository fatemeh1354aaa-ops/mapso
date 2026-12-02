package com.iopo.chat

import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class IopoSession(val accessToken:String,val refreshToken:String,val userId:String,val email:String?)
data class IopoChat(val id:String,val title:String,val type:String)
data class IopoMessage(val id:String,val senderId:String,val body:String)

class SupabaseApi {
    private val base = BuildConfig.SUPABASE_URL
    private val key = BuildConfig.SUPABASE_PUBLISHABLE_KEY

    private fun call(method:String,path:String,token:String?=null,body:JSONObject?=null,prefer:String?=null):String {
        val c = URL(base+path).openConnection() as HttpURLConnection
        try {
            c.requestMethod=method; c.connectTimeout=15000; c.readTimeout=20000
            c.setRequestProperty("apikey",key)
            c.setRequestProperty("Authorization","Bearer ${token ?: key}")
            c.setRequestProperty("Accept","application/json")
            if(body!=null){c.doOutput=true;c.setRequestProperty("Content-Type","application/json")}
            if(prefer!=null)c.setRequestProperty("Prefer",prefer)
            if(body!=null)c.outputStream.use{it.write(body.toString().toByteArray(Charsets.UTF_8))}
            val code=c.responseCode
            val stream=if(code in 200..299)c.inputStream else c.errorStream
            val text=stream?.bufferedReader()?.use{it.readText()}.orEmpty()
            if(code !in 200..299){
                val detail=try{JSONObject(text).optString("message").ifBlank{text}}catch(_:Exception){text}
                error("خطای Supabase ($code): $detail")
            }
            return text
        } finally { c.disconnect() }
    }

    fun sendMagicLink(email:String){
        val redirect=URLEncoder.encode("iopo://login-callback","UTF-8")
        call("POST","/auth/v1/otp?redirect_to=$redirect",body=JSONObject().put("email",email.trim()).put("create_user",true))
    }

    fun callback(uriText:String):IopoSession {
        val uri=Uri.parse(uriText)
        val values=mutableMapOf<String,String>()
        uri.queryParameterNames.forEach{n->uri.getQueryParameter(n)?.let{values[n]=it}}
        uri.fragment?.split("&")?.forEach{p->
            val a=p.split("=",limit=2)
            if(a.size==2) values[java.net.URLDecoder.decode(a[0],"UTF-8")]=java.net.URLDecoder.decode(a[1],"UTF-8")
        }
        val access=values["access_token"] ?: error("لینک ورود کامل نشد. دوباره لینک ورود بگیر.")
        val refresh=values["refresh_token"] ?: error("توکن نشست دریافت نشد.")
        val user=JSONObject(call("GET","/auth/v1/user",access))
        return IopoSession(access,refresh,user.getString("id"),user.optString("email").takeIf{it.isNotBlank()})
    }

    fun refresh(old:IopoSession):IopoSession {
        val j=JSONObject(call("POST","/auth/v1/token?grant_type=refresh_token",body=JSONObject().put("refresh_token",old.refreshToken)))
        val u=j.getJSONObject("user")
        return IopoSession(j.getString("access_token"),j.getString("refresh_token"),u.getString("id"),u.optString("email").takeIf{it.isNotBlank()})
    }

    fun hasProfile(s:IopoSession):Boolean {
        val id=URLEncoder.encode("eq.${s.userId}","UTF-8")
        return JSONArray(call("GET","/rest/v1/profiles?select=id&id=$id&limit=1",s.accessToken)).length()>0
    }

    fun saveProfile(s:IopoSession,name:String,username:String,phone:String){
        call("POST","/rest/v1/profiles?on_conflict=id",s.accessToken,
            JSONObject().put("id",s.userId).put("display_name",name.trim()).put("username",username.trim().lowercase()),
            "resolution=merge-duplicates,return=minimal")
        call("POST","/rest/v1/private_profiles?on_conflict=user_id",s.accessToken,
            JSONObject().put("user_id",s.userId).put("phone_e164",phone.trim()),
            "resolution=merge-duplicates,return=minimal")
    }

    fun chats(s:IopoSession):List<IopoChat>{
        val uid=URLEncoder.encode("eq.${s.userId}","UTF-8")
        val m=JSONArray(call("GET","/rest/v1/chat_members?select=chat_id&user_id=$uid",s.accessToken))
        if(m.length()==0)return emptyList()
        val ids=(0 until m.length()).map{m.getJSONObject(it).getString("chat_id")}.joinToString(",")
        val rows=JSONArray(call("GET","/rest/v1/chats?select=id,title,chat_type&id=in.($ids)&order=created_at.desc",s.accessToken))
        return (0 until rows.length()).map{val x=rows.getJSONObject(it);IopoChat(x.getString("id"),x.optString("title").ifBlank{"گفتگو"},x.getString("chat_type"))}
    }

    fun createGroup(s:IopoSession,title:String):IopoChat{
        val x=JSONArray(call("POST","/rest/v1/chats?select=id,title,chat_type",s.accessToken,
            JSONObject().put("chat_type","group").put("created_by",s.userId).put("title",title.trim()).put("visibility","private"),
            "return=representation")).getJSONObject(0)
        val id=x.getString("id")
        call("POST","/rest/v1/chat_members",s.accessToken,
            JSONObject().put("chat_id",id).put("user_id",s.userId).put("role","owner"),"return=minimal")
        return IopoChat(id,x.optString("title",title),"group")
    }


    fun createDirectChat(s:IopoSession,username:String):IopoChat{
        val user=URLEncoder.encode("eq.${username.trim().lowercase()}","UTF-8")
        val found=JSONArray(call("GET","/rest/v1/profiles?select=id,display_name&username=$user&limit=1",s.accessToken))
        if(found.length()==0) error("این نام کاربری پیدا نشد.")
        val target=found.getJSONObject(0)
        val targetId=target.getString("id")
        if(targetId==s.userId) error("نمی‌توانی با حساب خودت گفتگو بسازی.")
        val title=target.optString("display_name").ifBlank{"گفتگوی خصوصی"}
        val row=JSONArray(call("POST","/rest/v1/chats?select=id,title,chat_type",s.accessToken,
            JSONObject().put("chat_type","direct").put("created_by",s.userId).put("title",title).put("visibility","private"),
            "return=representation")).getJSONObject(0)
        val chatId=row.getString("id")
        call("POST","/rest/v1/chat_members",s.accessToken,
            JSONObject().put("chat_id",chatId).put("user_id",s.userId).put("role","owner"),"return=minimal")
        call("POST","/rest/v1/chat_members",s.accessToken,
            JSONObject().put("chat_id",chatId).put("user_id",targetId).put("role","member"),"return=minimal")
        return IopoChat(chatId,title,"direct")
    }

    fun messages(s:IopoSession,chatId:String):List<IopoMessage>{
        val chat=URLEncoder.encode("eq.$chatId","UTF-8")
        val rows=JSONArray(call("GET","/rest/v1/messages?select=id,sender_id,body&chat_id=$chat&order=created_at.asc&limit=100",s.accessToken))
        return (0 until rows.length()).map{val x=rows.getJSONObject(it);IopoMessage(x.getString("id"),x.getString("sender_id"),x.optString("body"))}
    }

    fun chatMemberIds(s:IopoSession,chatId:String):List<String>{
        val chat=URLEncoder.encode("eq.$chatId","UTF-8")
        val rows=JSONArray(call("GET","/rest/v1/chat_members?select=user_id&chat_id=$chat",s.accessToken))
        return (0 until rows.length()).map{rows.getJSONObject(it).getString("user_id")}
    }

    fun createCall(s:IopoSession,chatId:String,callType:String):String{
        val row=JSONArray(call("POST","/rest/v1/calls?select=id",s.accessToken,
            JSONObject().put("chat_id",chatId).put("initiated_by",s.userId).put("call_type",callType),
            "return=representation")).getJSONObject(0)
        return row.getString("id")
    }

    fun sendCallSignal(s:IopoSession,callId:String,chatId:String,recipientId:String,type:String,payload:JSONObject=JSONObject()){
        call("POST","/rest/v1/call_signals",s.accessToken,
            JSONObject().put("call_id",callId).put("chat_id",chatId)
                .put("sender_id",s.userId).put("recipient_id",recipientId)
                .put("signal_type",type).put("payload",payload),
            "return=minimal")
    }

    fun finishCall(s:IopoSession,callId:String){
        val id=URLEncoder.encode("eq.$callId","UTF-8")
        call("PATCH","/rest/v1/calls?id=$id",s.accessToken,
            JSONObject().put("status","ended").put("ended_at",java.time.Instant.now().toString()),
            "return=minimal")
    }

    fun send(s:IopoSession,chatId:String,body:String){
        call("POST","/rest/v1/messages",s.accessToken,
            JSONObject().put("chat_id",chatId).put("sender_id",s.userId).put("body",body).put("message_type","text"),
            "return=minimal")
    }
}
