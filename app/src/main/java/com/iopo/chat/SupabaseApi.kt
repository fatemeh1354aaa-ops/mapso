package com.iopo.chat

import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

data class IopoShowcasePost(val id:String,val userId:String,val username:String,val displayName:String,val avatarUrl:String?,val type:String,val body:String,val mediaPath:String?,val mediaUrl:String?,val createdAt:String,val likeCount:Int,val commentCount:Int,val liked:Boolean,val saved:Boolean)
data class IopoShowcaseComment(val id:String,val username:String,val displayName:String,val body:String,val createdAt:String,val replyToId:String?)

data class IopoSession(val accessToken:String,val refreshToken:String,val userId:String,val email:String?,val emailVerified:Boolean=false,val pendingEmail:String?=null)
data class IopoChat(val id:String,val title:String,val type:String,val description:String="",val avatarUrl:String?=null,val phone:String?=null)
data class IopoChatFolder(val id:String,val name:String)
data class IopoPublicGroup(val id:String,val title:String,val memberCount:Int,val onlineCount:Int,val isMember:Boolean)
data class IopoGroupMember(val userId:String,val username:String,val displayName:String,val role:String,val online:Boolean=false)
data class IopoMessage(val id:String,val senderId:String,val body:String,val type:String="text",val attachmentPath:String?=null,val mimeType:String?=null,val replyToId:String?=null,val replyBody:String?=null,val edited:Boolean=false,val deleted:Boolean=false,val readByPeer:Boolean=false,val delivered:Boolean=false)
data class IopoSettings(val darkMode:Boolean=false,val allowCalls:Boolean=true,val notifyMessages:Boolean=true,val notifyCalls:Boolean=true,val phonePublic:Boolean=false,val batterySaver:Boolean=false,val chatFoldersEnabled:Boolean=true,val autoDownload:Boolean=false,val chatWallpaper:String="white")
data class IopoNotification(val id:String,val type:String,val preview:String,val chatId:String?,val read:Boolean)
data class IopoDeviceSession(val deviceId:String,val deviceName:String,val createdAt:String,val lastSeenAt:String,val isPrimary:Boolean)
data class IopoPresence(val online:Boolean,val lastSeenAt:String?)

class SupabaseApi {
    private val base = BuildConfig.SUPABASE_URL
    private val key = BuildConfig.SUPABASE_PUBLISHABLE_KEY
    private val httpClient=OkHttpClient.Builder()
        .connectTimeout(10,TimeUnit.SECONDS)
        .readTimeout(20,TimeUnit.SECONDS)
        .writeTimeout(30,TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .connectionPool(ConnectionPool(8,5,TimeUnit.MINUTES))
        .build()
    private val jsonType="application/json; charset=utf-8".toMediaType()

    private fun call(method:String,path:String,token:String?=null,body:JSONObject?=null,prefer:String?=null):String {
        val verb=method.uppercase()
        val requestBody=body?.toString()?.toRequestBody(jsonType)
        val builder=Request.Builder().url(base+path)
            .header("apikey",key)
            .header("Authorization","Bearer ${token ?: key}")
            .header("Accept","application/json")
        if(prefer!=null)builder.header("Prefer",prefer)
        val payload=when(verb){
            "GET","HEAD"->null
            "DELETE"->requestBody
            else->requestBody?:ByteArray(0).toRequestBody(null)
        }
        val request=builder.method(verb,payload).build()
        return httpClient.newCall(request).execute().use{response->
            val text=response.body?.string().orEmpty()
            if(!response.isSuccessful){
                val detail=try{JSONObject(text).optString("message").ifBlank{text}}catch(_:Exception){text}
                error("خطای Supabase (${response.code}): $detail")
            }
            text
        }
    }

    fun signInAnonymously():IopoSession {
        val result=JSONObject(call("POST","/auth/v1/signup",body=JSONObject().put("data",JSONObject())))
        val user=result.optJSONObject("user")?:error("ساخت حساب مهمان ناموفق بود.")
        val access=result.optString("access_token")
        val refresh=result.optString("refresh_token")
        if(access.isBlank()||refresh.isBlank())error("حساب مهمان ساخته شد اما نشست دریافت نشد.")
        return IopoSession(access,refresh,user.getString("id"),null,true,null)
    }

    fun sendMagicLink(email:String){
        val redirect=URLEncoder.encode("vlachat://login-callback","UTF-8")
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
        val authError=values["error_description"] ?: values["error"]
        if(!authError.isNullOrBlank()) error(java.net.URLDecoder.decode(authError.replace("+","%2B"),"UTF-8"))
        val access=values["access_token"] ?: error("لینک کامل نبود یا منقضی شده است. دوباره لینک تأیید بگیر.")
        val refresh=values["refresh_token"] ?: error("توکن نشست دریافت نشد.")
        val user=JSONObject(call("GET","/auth/v1/user",access))
        return IopoSession(access,refresh,user.getString("id"),user.optString("email").takeIf{it.isNotBlank()},!user.optString("email_confirmed_at").isNullOrBlank(),user.optString("new_email").takeIf{it.isNotBlank()})
    }

    fun refresh(old:IopoSession):IopoSession {
        val j=JSONObject(call("POST","/auth/v1/token?grant_type=refresh_token",body=JSONObject().put("refresh_token",old.refreshToken)))
        val u=j.getJSONObject("user")
        return IopoSession(j.getString("access_token"),j.getString("refresh_token"),u.getString("id"),u.optString("email").takeIf{it.isNotBlank()},!u.optString("email_confirmed_at").isNullOrBlank(),u.optString("new_email").takeIf{it.isNotBlank()})
    }

    fun hasProfile(s:IopoSession):Boolean {
        val id=URLEncoder.encode("eq.${s.userId}","UTF-8")
        val rows=JSONArray(call("GET","/rest/v1/profiles?select=id,display_name,username&id=$id&limit=1",s.accessToken))
        val row=rows.optJSONObject(0)?:return false
        return row.optString("display_name").isNotBlank() && row.optString("display_name")!="کاربر" &&
            row.optString("username").isNotBlank() && !row.optString("username").startsWith("user_")
    }

    fun saveProfile(s:IopoSession,name:String,username:String,bio:String){
        require(name.trim().length in 2..40){"نام نمایشی باید بین ۲ تا ۴۰ نویسه باشد."}
        require(username.matches(Regex("^[A-Za-z0-9_@]{3,24}$"))){"نام کاربری باید ۳ تا ۲۴ حرف انگلیسی، عدد، زیرخط یا @ باشد."}
        require(bio.length<=160){"بیوگرافی حداکثر ۱۶۰ نویسه باشد."}
        call("POST","/rest/v1/profiles?on_conflict=id",s.accessToken,
            JSONObject().put("id",s.userId).put("display_name",name.trim()).put("username",username.trim().lowercase()).put("bio",bio.trim()),
            "resolution=merge-duplicates,return=minimal")
    }

    fun updateEmail(s:IopoSession,email:String){
        require(email.matches(Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"))){ "ایمیل معتبر وارد کن." }
        val redirect=URLEncoder.encode("vlachat://login-callback","UTF-8")
        call("PUT","/auth/v1/user?redirect_to=$redirect",s.accessToken,JSONObject().put("email",email.trim()))
    }

    fun resendEmailVerification(s:IopoSession,email:String){
        require(email.matches(Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"))){ "ایمیل معتبر وارد کن." }
        val redirect=URLEncoder.encode("vlachat://login-callback","UTF-8")
        call("POST","/auth/v1/resend?redirect_to=$redirect",s.accessToken,
            JSONObject().put("type","signup").put("email",email.trim()))
    }

    fun revokeOtherSessions(s:IopoSession){
        call("POST","/auth/v1/logout?scope=others",s.accessToken)
    }

    fun privatePhone(s:IopoSession):String{
        val uid=URLEncoder.encode("eq.${s.userId}","UTF-8")
        val rows=JSONArray(call("GET","/rest/v1/private_profiles?select=phone_e164&user_id=$uid&limit=1",s.accessToken))
        return rows.optJSONObject(0)?.optString("phone_e164").orEmpty()
    }

    fun updatePrivatePhone(s:IopoSession,phone:String){
        require(phone.matches(Regex("^\\+[1-9][0-9]{7,14}$"))){ "شماره را با کد کشور وارد کن؛ مثل +4915123456789." }
        val uid=URLEncoder.encode("eq.${s.userId}","UTF-8")
        val updated=JSONArray(call("PATCH","/rest/v1/private_profiles?user_id=$uid",s.accessToken,
            JSONObject().put("phone_e164",phone.trim()),"return=representation"))
        if(updated.length()==0)error("شماره ذخیره نشد؛ رکورد پروفایل خصوصی پیدا نشد یا اجازهٔ ویرایش وجود ندارد.")
    }

    fun chats(s:IopoSession):List<IopoChat>{
        val uid=URLEncoder.encode("eq.${s.userId}","UTF-8")
        val m=JSONArray(call("GET","/rest/v1/chat_members?select=chat_id&user_id=$uid",s.accessToken))
        if(m.length()==0)return emptyList()
        val ids=(0 until m.length()).map{m.getJSONObject(it).getString("chat_id")}.joinToString(",")
        val rows=JSONArray(call("GET","/rest/v1/chats?select=id,title,chat_type,description,avatar_url&id=in.($ids)&order=created_at.desc",s.accessToken))
        return (0 until rows.length()).map{val x=rows.getJSONObject(it);IopoChat(x.getString("id"),x.optString("title").ifBlank{"گفتگو"},x.getString("chat_type"),x.optString("description"),x.optString("avatar_url").takeIf{it.isNotBlank()&&it!="null"})}
    }

    fun publicGroups(s:IopoSession):List<IopoPublicGroup>{
        val rows=JSONArray(call("POST","/rest/v1/rpc/list_public_groups",s.accessToken,JSONObject()))
        return (0 until rows.length()).map{ i ->
            val x=rows.getJSONObject(i)
            IopoPublicGroup(x.getString("chat_id"),x.optString("title").ifBlank{"گروه"},
                x.optInt("member_count"),x.optInt("online_count"),x.optBoolean("is_member"))
        }
    }

    fun searchDirectory(s:IopoSession,query:String):List<IopoChat>{
        val raw=query.trim()
        if(raw.isBlank()) return emptyList()
        if(raw.matches(Regex("[+0-9() .-]{8,24}"))){
            val rows=JSONArray(call("POST","/rest/v1/rpc/search_chat_phone",s.accessToken,JSONObject().put("p_phone",raw)))
            return (0 until rows.length()).map{ i ->
                val u=rows.getJSONObject(i)
                val username=u.optString("username")
                IopoChat(u.getString("user_id"),u.optString("display_name").ifBlank{username},"user",username,
                    u.optString("avatar_url").takeIf{it.isNotBlank()&&it!="null"},u.optString("phone_e164").takeIf{it.isNotBlank()})
            }
        }
        val q=raw.removePrefix("@")
        val term=URLEncoder.encode("ilike.*$q*","UTF-8")
        val results=mutableListOf<IopoChat>()
        val users=JSONArray(call("GET","/rest/v1/profiles?select=id,username,display_name&username=$term&order=username.asc&limit=20",s.accessToken))
        for(i in 0 until users.length()){
            val u=users.getJSONObject(i)
            val username=u.optString("username")
            if(username.isNotBlank()) results.add(IopoChat(u.getString("id"),u.optString("display_name").ifBlank{username},"user",username))
        }
        if(q.matches(Regex("[0-9a-fA-F-]{36}"))){
            val id=URLEncoder.encode("eq.$q","UTF-8")
            val byId=JSONArray(call("GET","/rest/v1/profiles?select=id,username,display_name&id=$id&limit=1",s.accessToken))
            if(byId.length()>0){
                val u=byId.getJSONObject(0)
                val username=u.optString("username")
                if(username.isNotBlank()&&results.none{it.id==u.getString("id")})results.add(IopoChat(u.getString("id"),u.optString("display_name").ifBlank{username},"user",username))
            }
        }
        results.addAll(searchPublicGroups(s,q))
        if(q.matches(Regex("[0-9a-fA-F-]{36}"))){
            val id=URLEncoder.encode("eq.$q","UTF-8")
            val rows=JSONArray(call("GET","/rest/v1/chats?select=id,title,chat_type,description,avatar_url&id=$id&chat_type=eq.group&visibility=eq.public&limit=1",s.accessToken))
            if(rows.length()>0){
                val x=rows.getJSONObject(0)
                if(results.none{it.id==x.getString("id")}) results.add(IopoChat(x.getString("id"),x.optString("title").ifBlank{"گروه"},"group",x.optString("description"),x.optString("avatar_url")))
            }
        }
        return results
    }

    fun searchVideos(s:IopoSession,availableChats:List<IopoChat>,query:String):List<IopoChat>{
        val q=query.trim()
        val found=mutableListOf<IopoChat>()
        for(chat in availableChats){
            val rows=messages(s,chat.id)
            rows.filter{it.mimeType?.startsWith("video/")==true && (q.isBlank()||it.body.contains(q,true))}
                .forEach{m->found.add(IopoChat(chat.id,chat.title,"video",m.body,m.attachmentPath))}
        }
        return found
    }

    fun searchPublicGroups(s:IopoSession,query:String):List<IopoChat>{
        val term=URLEncoder.encode("ilike.*${query.trim()}*","UTF-8")
        val rows=JSONArray(call("GET","/rest/v1/chats?select=id,title,chat_type,description,avatar_url&chat_type=eq.group&visibility=eq.public&title=$term&order=created_at.desc&limit=40",s.accessToken))
        return (0 until rows.length()).map{val x=rows.getJSONObject(it);IopoChat(x.getString("id"),x.optString("title").ifBlank{"گروه"},"group",x.optString("description"),x.optString("avatar_url").takeIf{it.isNotBlank()&&it!="null"})}
    }

    fun joinPublicGroup(s:IopoSession,chatId:String){
        call("POST","/rest/v1/rpc/join_public_group",s.accessToken,JSONObject().put("p_chat_id",chatId))
    }

    fun createGroup(s:IopoSession,title:String):IopoChat{
        val x=JSONArray(call("POST","/rest/v1/rpc/create_public_group",s.accessToken,
            JSONObject().put("p_title",title.trim()))).getJSONObject(0)
        return IopoChat(x.getString("id"),x.optString("title",title.trim()),"group")
    }


    fun createDirectChat(s:IopoSession,username:String):IopoChat{
        val user=URLEncoder.encode("eq.${username.trim().lowercase()}","UTF-8")
        val found=JSONArray(call("GET","/rest/v1/profiles?select=id,display_name&username=$user&limit=1",s.accessToken))
        if(found.length()==0) error("این نام کاربری پیدا نشد.")
        val target=found.getJSONObject(0)
        val targetId=target.getString("id")
        if(targetId==s.userId) error("نمی‌توانی با حساب خودت گفتگو بسازی.")
        val title=target.optString("display_name").ifBlank{"گفتگوی خصوصی"}
        val existing=chats(s).firstOrNull{chat->chat.type=="direct"&&targetId in chatMemberIds(s,chat.id)}
        if(existing!=null)return existing.copy(title=title)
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
        val rows=JSONArray(call("GET","/rest/v1/messages?select=id,sender_id,body,message_type,reply_to_id,edited_at,deleted_for_everyone_at,delivered_at,attachments(object_path,mime_type),reads:message_reads(user_id)&chat_id=$chat&order=created_at.desc&limit=200",s.accessToken))
        val replyIds=(0 until rows.length()).mapNotNull{rows.getJSONObject(it).optString("reply_to_id").takeIf{v->v.isNotBlank()&&v!="null"}}.distinct()
        val replyBodies=if(replyIds.isEmpty())emptyMap() else {
            val inValue=URLEncoder.encode("("+replyIds.joinToString(",")+")","UTF-8")
            val replyRows=JSONArray(call("GET","/rest/v1/messages?select=id,body&id=in.$inValue",s.accessToken))
            (0 until replyRows.length()).associate{val row=replyRows.getJSONObject(it);row.getString("id") to row.optString("body")}
        }
        return (0 until rows.length()).reversed().map{ index ->
            val x=rows.getJSONObject(index)
            val a=x.optJSONArray("attachments")?.optJSONObject(0)
            IopoMessage(x.getString("id"),x.getString("sender_id"),
                if(x.isNull("body")) "" else x.optString("body"),
                x.optString("message_type","text"),a?.optString("object_path"),a?.optString("mime_type"),
                x.optString("reply_to_id").takeIf{it.isNotBlank()},
                x.optString("reply_to_id").takeIf{it.isNotBlank()&&it!="null"}?.let{replyBodies[it]?.takeIf{body->body.isNotBlank()}},
                !x.isNull("edited_at"),!x.isNull("deleted_for_everyone_at"),(x.optJSONArray("reads")?.let{reads->(0 until reads.length()).any{reads.getJSONObject(it).optString("user_id")!=s.userId}}?:false),!x.isNull("delivered_at"))
        }
    }

    fun markChatDelivered(s:IopoSession,chatId:String){
        call("POST","/rest/v1/rpc/mark_chat_delivered",s.accessToken,
            JSONObject().put("p_chat_id",chatId))
    }

    fun markChatRead(s:IopoSession,chatId:String){
        call("POST","/rest/v1/rpc/mark_chat_read",s.accessToken,
            JSONObject().put("p_chat_id",chatId))
    }

    private fun encodedPath(path:String)=path.split("/").joinToString("/") { URLEncoder.encode(it,"UTF-8").replace("+","%20") }

    private fun storageRequest(method:String,path:String,s:IopoSession,bytes:ByteArray?=null,mime:String="application/octet-stream"):String{
        val verb=method.uppercase()
        val payload=bytes?.toRequestBody(mime.toMediaType())
        val request=Request.Builder().url("$base/storage/v1/$path")
            .header("apikey",key)
            .header("Authorization","Bearer ${s.accessToken}")
            .method(verb,if(verb=="GET"||verb=="DELETE")null else payload?:ByteArray(0).toRequestBody(null))
            .build()
        return httpClient.newCall(request).execute().use{response->
            val text=response.body?.string().orEmpty()
            if(!response.isSuccessful)error("خطای فضای فایل (${response.code}): $text")
            text
        }
    }

    fun sendAttachment(s:IopoSession,chatId:String,fileName:String,mimeType:String,bytes:ByteArray,caption:String=""){
        require(bytes.isNotEmpty()){"فایل خالی است."}
        require(bytes.size<=20*1024*1024){"حداکثر حجم فایل ۲۰ مگابایت است."}
        val safeName=fileName.replace(Regex("[^A-Za-z0-9._-]"),"_").take(90).ifBlank{"file"}
        val path="$chatId/${s.userId}/${java.util.UUID.randomUUID()}_$safeName"
        storageRequest("POST","object/chat-media/${encodedPath(path)}",s,bytes,mimeType)
        try{
            val type=when{
                mimeType.startsWith("image/")->"image"
                mimeType.startsWith("video/")->"video"
                mimeType.startsWith("audio/")->"audio"
                else->"file"
            }
            val row=JSONArray(call("POST","/rest/v1/messages?select=id",s.accessToken,
                JSONObject().put("chat_id",chatId).put("sender_id",s.userId).put("body",caption.trim().ifBlank{fileName})
                    .put("message_type",type),"return=representation")).getJSONObject(0)
            call("POST","/rest/v1/attachments",s.accessToken,
                JSONObject().put("message_id",row.getString("id")).put("uploaded_by",s.userId)
                    .put("bucket_id","chat-media").put("object_path",path)
                    .put("mime_type",mimeType).put("size_bytes",bytes.size),"return=minimal")
        }catch(e:Exception){
            try{storageRequest("DELETE","object/chat-media/${encodedPath(path)}",s)}catch(_:Exception){}
            throw e
        }
    }

    fun signedAttachmentUrl(s:IopoSession,path:String):String{
        val body=JSONObject().put("expiresIn",900).toString().toByteArray(Charsets.UTF_8)
        val result=JSONObject(storageRequest("POST","object/sign/chat-media/${encodedPath(path)}",s,body,"application/json"))
        val signed=result.optString("signedURL")
        if(signed.startsWith("http"))return signed
        return base+if(signed.startsWith("/object/"))"/storage/v1$signed" else if(signed.startsWith("/"))signed else "/storage/v1/$signed"
    }

    fun sendLocation(s:IopoSession,chatId:String,lat:Double,lon:Double,accuracy:Float?){
        val expiry=java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",java.util.Locale.US).apply{
            timeZone=java.util.TimeZone.getTimeZone("UTC")
        }.format(java.util.Date(System.currentTimeMillis()+30*60*1000L))
        val row=JSONArray(call("POST","/rest/v1/location_shares?select=id",s.accessToken,
            JSONObject().put("chat_id",chatId).put("user_id",s.userId)
                .put("latitude",lat).put("longitude",lon)
                .put("accuracy_m",accuracy?.toDouble()?:JSONObject.NULL)
                .put("expires_at",expiry),"return=representation")).getJSONObject(0)
        call("POST","/rest/v1/messages",s.accessToken,
            JSONObject().put("chat_id",chatId).put("sender_id",s.userId)
                .put("body","share:"+row.getString("id")).put("message_type","location"),"return=minimal")
    }

    fun sharedLocation(s:IopoSession,shareId:String):Pair<Double,Double>{
        val id=URLEncoder.encode("eq.$shareId","UTF-8")
        val rows=JSONArray(call("GET","/rest/v1/location_shares?select=latitude,longitude&id=$id&ended_at=is.null",s.accessToken))
        if(rows.length()==0)error("این موقعیت منقضی شده یا دیگر در دسترس نیست.")
        val row=rows.getJSONObject(0)
        return row.getDouble("latitude") to row.getDouble("longitude")
    }

    fun getSettings(s:IopoSession):IopoSettings{
        ensureProfile(s)
        val uid=URLEncoder.encode("eq.${s.userId}","UTF-8")
        val rows=JSONArray(call("GET","/rest/v1/user_settings?select=*&user_id=$uid&limit=1",s.accessToken))
        if(rows.length()==0){
            call("POST","/rest/v1/user_settings",s.accessToken,JSONObject().put("user_id",s.userId),"return=minimal")
        }
        val fresh=if(rows.length()==0)JSONObject() else rows.getJSONObject(0)
        val p=JSONArray(call("GET","/rest/v1/private_profiles?select=phone_visibility,phone_public&user_id=$uid&limit=1",s.accessToken))
        return IopoSettings(fresh.optBoolean("dark_mode",false),fresh.optBoolean("allow_calls",true),
            fresh.optBoolean("notify_messages",true),fresh.optBoolean("notify_calls",true),
            p.optJSONObject(0)?.optString("phone_visibility")=="contacts",
            fresh.optBoolean("battery_saver",false),fresh.optBoolean("chat_folders_enabled",true),
            fresh.optBoolean("auto_download",false),if(fresh.optString("chat_wallpaper","white")=="purple")"white" else fresh.optString("chat_wallpaper","white"))
    }

    fun saveSettings(s:IopoSession,settings:IopoSettings){
        ensureProfile(s)
        call("POST","/rest/v1/user_settings?on_conflict=user_id",s.accessToken,
            JSONObject().put("user_id",s.userId).put("dark_mode",settings.darkMode)
                .put("allow_calls",settings.allowCalls).put("notify_messages",settings.notifyMessages)
                .put("notify_calls",settings.notifyCalls).put("battery_saver",settings.batterySaver)
                .put("chat_folders_enabled",settings.chatFoldersEnabled).put("auto_download",settings.autoDownload)
                .put("chat_wallpaper",settings.chatWallpaper),
            "resolution=merge-duplicates,return=minimal")
        call("POST","/rest/v1/rpc/set_phone_public_consent",s.accessToken,
            JSONObject().put("p_public",settings.phonePublic))
    }

    fun notifications(s:IopoSession):List<IopoNotification>{
        val uid=URLEncoder.encode("eq.${s.userId}","UTF-8")
        val rows=JSONArray(call("GET","/rest/v1/notifications?select=id,notification_type,payload,read_at&user_id=$uid&order=created_at.desc&limit=50",s.accessToken))
        return (0 until rows.length()).map{ i ->
            val x=rows.getJSONObject(i);val p=x.optJSONObject("payload")?:JSONObject()
            IopoNotification(x.getString("id"),x.optString("notification_type"),
                p.optString("preview",p.optString("sender_name","اعلان جدید")),
                p.optString("chat_id").takeIf{it.isNotBlank()},!x.isNull("read_at"))
        }
    }

    fun markNotificationRead(s:IopoSession,id:String){
        val encoded=URLEncoder.encode("eq.$id","UTF-8")
        val now=java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",java.util.Locale.US).apply{
            timeZone=java.util.TimeZone.getTimeZone("UTC")
        }.format(java.util.Date())
        call("PATCH","/rest/v1/notifications?id=$encoded",s.accessToken,
            JSONObject().put("read_at",now),"return=minimal")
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
        call("POST","/rest/v1/rpc/finish_call",s.accessToken,
            JSONObject().put("p_call_id",callId))
    }

    fun send(s:IopoSession,chatId:String,body:String,replyToId:String?=null,silent:Boolean=false):IopoMessage{
        val payload=JSONObject().put("chat_id",chatId).put("sender_id",s.userId).put("body",body).put("message_type","text").put("silent",silent)
        if(replyToId!=null)payload.put("reply_to_id",replyToId)
        val row=JSONArray(call("POST","/rest/v1/messages?select=id",s.accessToken,payload,"return=representation")).getJSONObject(0)
        return IopoMessage(row.getString("id"),s.userId,body,"text",replyToId=replyToId)
    }

    fun editMessage(s:IopoSession,messageId:String,newBody:String){
        val id=URLEncoder.encode("eq.$messageId","UTF-8")
        call("PATCH","/rest/v1/messages?id=$id&sender_id=eq.${s.userId}&deleted_for_everyone_at=is.null",s.accessToken,
            JSONObject().put("body",newBody.trim()).put("edited_at",java.time.Instant.now().toString()),"return=minimal")
    }

    fun deleteMessage(s:IopoSession,messageId:String){
        val id=URLEncoder.encode("eq.$messageId","UTF-8")
        call("PATCH","/rest/v1/messages?id=$id&sender_id=eq.${s.userId}&deleted_for_everyone_at=is.null",s.accessToken,
            JSONObject().put("body",JSONObject.NULL).put("deleted_for_everyone_at",java.time.Instant.now().toString()),"return=minimal")
    }

    private fun ensureProfile(s:IopoSession){
        val uid=URLEncoder.encode("eq.${s.userId}","UTF-8")
        val found=JSONArray(call("GET","/rest/v1/profiles?select=id&id=$uid&limit=1",s.accessToken))
        if(found.length()==0){
            val username="user_"+s.userId.replace("-","").take(12)
            call("POST","/rest/v1/profiles?on_conflict=id",s.accessToken,
                JSONObject().put("id",s.userId).put("username",username).put("display_name","کاربر").put("bio",""),
                "resolution=ignore-duplicates,return=minimal")
        }
    }

    fun profile(s:IopoSession):Pair<String,String>{
        ensureProfile(s)
        val uid=URLEncoder.encode("eq.${s.userId}","UTF-8")
        val rows=JSONArray(call("GET","/rest/v1/profiles?select=display_name,username,avatar_url&id=$uid&limit=1",s.accessToken))
        if(rows.length()==0)error("پروفایل ساخته نشد؛ دوباره تلاش کن.")
        val row=rows.getJSONObject(0)
        return row.optString("display_name") to row.optString("avatar_url")
    }

    fun updateProfile(s:IopoSession,displayName:String){
        require(displayName.trim().length in 2..40){"نام نمایشی باید بین ۲ تا ۴۰ نویسه باشد."}
        ensureProfile(s)
        val uid=URLEncoder.encode("eq.${s.userId}","UTF-8")
        val rows=JSONArray(call("PATCH","/rest/v1/profiles?id=$uid",s.accessToken,
            JSONObject().put("display_name",displayName.trim()),"return=representation"))
        if(rows.length()==0)error("پروفایل ذخیره نشد؛ دسترسی و رکورد پروفایل را بررسی کن.")
    }

    fun uploadAvatar(s:IopoSession,fileName:String,mimeType:String,bytes:ByteArray):String{
        require(bytes.isNotEmpty() && bytes.size<=5*1024*1024){"تصویر باید حداکثر ۵ مگابایت باشد."}
        require(mimeType in listOf("image/jpeg","image/png","image/webp")){"فقط JPG، PNG یا WebP مجاز است."}
        val ext=when(mimeType){"image/png"->"png";"image/webp"->"webp";else->"jpg"}
        val path="${s.userId}/${java.util.UUID.randomUUID()}.$ext"
        storageRequest("POST","object/iopo-avatars/${encodedPath(path)}",s,bytes,mimeType)
        val publicUrl="$base/storage/v1/object/public/iopo-avatars/$path"
        ensureProfile(s)
        val uid=URLEncoder.encode("eq.${s.userId}","UTF-8")
        call("PATCH","/rest/v1/profiles?id=$uid",s.accessToken,
            JSONObject().put("avatar_url",publicUrl),"return=minimal")
        return publicUrl
    }

    fun updateGroupDescription(s:IopoSession,chatId:String,description:String){
        require(description.length<=500){"معرفی گروه حداکثر ۵۰۰ نویسه باشد."}
        val id=URLEncoder.encode("eq.$chatId","UTF-8")
        val rows=JSONArray(call("PATCH","/rest/v1/chats?id=$id&chat_type=eq.group",s.accessToken,
            JSONObject().put("description",description.trim()),"return=representation"))
        if(rows.length()==0)error("معرفی گروه ذخیره نشد؛ فقط مدیران گروه اجازهٔ ویرایش دارند.")
    }

    fun uploadGroupAvatar(s:IopoSession,chatId:String,fileName:String,mimeType:String,bytes:ByteArray):String{
        require(bytes.isNotEmpty() && bytes.size<=5*1024*1024){"عکس گروه باید حداکثر ۵ مگابایت باشد."}
        require(mimeType in listOf("image/jpeg","image/png","image/webp")){"فقط JPG، PNG یا WebP مجاز است."}
        val ext=when(mimeType){"image/png"->"png";"image/webp"->"webp";else->"jpg"}
        val path="${s.userId}/groups/$chatId/${java.util.UUID.randomUUID()}.$ext"
        storageRequest("POST","object/iopo-avatars/${encodedPath(path)}",s,bytes,mimeType)
        val publicUrl="$base/storage/v1/object/public/iopo-avatars/$path"
        val id=URLEncoder.encode("eq.$chatId","UTF-8")
        call("PATCH","/rest/v1/chats?id=$id",s.accessToken,JSONObject().put("avatar_url",publicUrl),"return=minimal")
        return publicUrl
    }

    fun addGroupMember(s:IopoSession,chatId:String,username:String){
        val user=URLEncoder.encode("eq.${username.trim().lowercase()}","UTF-8")
        val rows=JSONArray(call("GET","/rest/v1/profiles?select=id&username=$user&limit=1",s.accessToken))
        if(rows.length()==0)error("این نام کاربری پیدا نشد.")
        val target=rows.getJSONObject(0).getString("id")
        if(target==s.userId)error("خودت از قبل عضو این گفتگو هستی.")
        call("POST","/rest/v1/chat_members",s.accessToken,
            JSONObject().put("chat_id",chatId).put("user_id",target).put("role","member"),"return=minimal")
    }

    fun groupMembers(s:IopoSession,chatId:String):List<IopoGroupMember>{
        val chat=URLEncoder.encode("eq.$chatId","UTF-8")
        val rows=JSONArray(call("GET","/rest/v1/chat_members?select=user_id,role&chat_id=$chat",s.accessToken))
        val members=mutableListOf<IopoGroupMember>()
        for(i in 0 until rows.length()){
            val member=rows.getJSONObject(i)
            val uid=member.getString("user_id")
            val id=URLEncoder.encode("eq.$uid","UTF-8")
            val profiles=JSONArray(call("GET","/rest/v1/profiles?select=username,display_name&id=$id&limit=1",s.accessToken))
            val profile=profiles.optJSONObject(0)
            members.add(IopoGroupMember(uid,profile?.optString("username").orEmpty(),profile?.optString("display_name").orEmpty(),member.optString("role","member"),presence(s,uid).online))
        }
        return members
    }

    fun setGroupMemberRole(s:IopoSession,chatId:String,userId:String,role:String){
        require(role=="admin"||role=="member"){"نقش نامعتبر است."}
        val chat=URLEncoder.encode("eq.$chatId","UTF-8")
        val user=URLEncoder.encode("eq.$userId","UTF-8")
        call("PATCH","/rest/v1/chat_members?chat_id=$chat&user_id=$user",s.accessToken,
            JSONObject().put("role",role),"return=minimal")
    }

    fun removeGroupMember(s:IopoSession,chatId:String,userId:String){
        val chat=URLEncoder.encode("eq.$chatId","UTF-8")
        val user=URLEncoder.encode("eq.$userId","UTF-8")
        call("DELETE","/rest/v1/chat_members?chat_id=$chat&user_id=$user",s.accessToken)
    }

    fun isBlocked(s:IopoSession,targetId:String):Boolean{
        val owner=URLEncoder.encode("eq.${s.userId}","UTF-8")
        val target=URLEncoder.encode("eq.$targetId","UTF-8")
        return JSONArray(call("GET","/rest/v1/user_blocks?select=blocked_id&blocker_id=$owner&blocked_id=$target&limit=1",s.accessToken)).length()>0
    }

    fun unblockUser(s:IopoSession,targetId:String){
        val owner=URLEncoder.encode("eq.${s.userId}","UTF-8")
        val target=URLEncoder.encode("eq.$targetId","UTF-8")
        call("DELETE","/rest/v1/user_blocks?blocker_id=$owner&blocked_id=$target",s.accessToken)
    }
    fun blockUser(s:IopoSession,targetId:String){
        call("POST","/rest/v1/user_blocks",s.accessToken,
            JSONObject().put("blocker_id",s.userId).put("blocked_id",targetId),"resolution=ignore-duplicates,return=minimal")
    }

    fun registerDevice(s:IopoSession,deviceId:String,deviceName:String):JSONObject {
        return JSONObject(call("POST","/rest/v1/rpc/register_iopo_device",s.accessToken,JSONObject().put("p_device_id",deviceId).put("p_device_name",deviceName)))
    }
    fun touchDevice(s:IopoSession,deviceId:String):Boolean = call("POST","/rest/v1/rpc/touch_iopo_device",s.accessToken,JSONObject().put("p_device_id",deviceId)).trim()=="true"
    fun deviceSessions(s:IopoSession):List<IopoDeviceSession>{
        val uid=URLEncoder.encode("eq."+s.userId,"UTF-8")
        val rows=JSONArray(call("GET","/rest/v1/device_sessions?select=device_id,device_name,created_at,last_seen_at,is_primary,revoked_at,is_active&user_id="+uid+"&revoked_at=is.null&is_active=eq.true&order=created_at.asc",s.accessToken))
        return (0 until rows.length()).map{val x=rows.getJSONObject(it);IopoDeviceSession(x.getString("device_id"),x.optString("device_name"),x.optString("created_at"),x.optString("last_seen_at"),x.optBoolean("is_primary"))}
    }
    fun logoutDevice(s:IopoSession,deviceId:String){
        call("POST","/rest/v1/rpc/logout_iopo_device",s.accessToken,JSONObject().put("p_device_id",deviceId))
    }
    fun revokeDevice(s:IopoSession,currentDeviceId:String,targetDeviceId:String){
        call("POST","/rest/v1/rpc/revoke_iopo_device",s.accessToken,JSONObject().put("p_current_device",currentDeviceId).put("p_target_device",targetDeviceId))
    }
    fun setPresence(s:IopoSession,online:Boolean){
        call("POST","/rest/v1/user_presence?on_conflict=user_id",s.accessToken,JSONObject().put("user_id",s.userId).put("is_online",online).put("last_seen_at",java.time.Instant.now().toString()),"resolution=merge-duplicates,return=minimal")
    }
    fun presence(s:IopoSession,userId:String):IopoPresence{
        val uid=URLEncoder.encode("eq."+userId,"UTF-8")
        val rows=JSONArray(call("GET","/rest/v1/user_presence?select=is_online,last_seen_at&user_id="+uid+"&limit=1",s.accessToken))
        val x=rows.optJSONObject(0)?:return IopoPresence(false,null)
        val seen=x.optString("last_seen_at").takeIf{it.isNotBlank()}
        val online=x.optBoolean("is_online") && seen?.let{try{java.time.Instant.parse(it).isAfter(java.time.Instant.now().minusSeconds(75))}catch(_:Exception){false}}==true
        return IopoPresence(online,seen)
    }

    fun reportUser(s:IopoSession,targetId:String,reason:String,details:String){
        call("POST","/rest/v1/user_reports",s.accessToken,
            JSONObject().put("reporter_id",s.userId).put("target_user_id",targetId)
                .put("reason",reason.trim()).put("details",details.trim().take(1000)),"return=minimal")
    }

    fun setReaction(s:IopoSession,messageId:String,emoji:String){
        require(emoji in listOf("👍","❤️","😂","😮","😢","👏","🔥"))
        val id=URLEncoder.encode("eq.$messageId","UTF-8")
        val uid=URLEncoder.encode("eq.${s.userId}","UTF-8")
        val existing=JSONArray(call("GET","/rest/v1/message_reactions?select=reaction&message_id=$id&user_id=$uid&limit=1",s.accessToken))
        if(existing.length()>0){
            val current=existing.getJSONObject(0).optString("reaction")
            if(current==emoji)call("DELETE","/rest/v1/message_reactions?message_id=$id&user_id=$uid",s.accessToken)
            else call("PATCH","/rest/v1/message_reactions?message_id=$id&user_id=$uid",s.accessToken,JSONObject().put("reaction",emoji),"return=minimal")
        }else call("POST","/rest/v1/message_reactions",s.accessToken,JSONObject().put("message_id",messageId).put("user_id",s.userId).put("reaction",emoji),"return=minimal")
    }

    fun reactionSummary(s:IopoSession,chatId:String):Map<String,String>{
        val chat=URLEncoder.encode("eq.$chatId","UTF-8")
        val messages=JSONArray(call("GET","/rest/v1/messages?select=id&chat_id=$chat&deleted_for_everyone_at=is.null",s.accessToken))
        val ids=(0 until messages.length()).map{messages.getJSONObject(it).getString("id")}
        if(ids.isEmpty())return emptyMap()
        val inValue=URLEncoder.encode("("+ids.joinToString(",")+")","UTF-8")
        val rows=JSONArray(call("GET","/rest/v1/message_reactions?select=message_id,reaction&message_id=in.$inValue",s.accessToken))
        val counts=linkedMapOf<String,MutableMap<String,Int>>()
        for(i in 0 until rows.length()){
            val row=rows.getJSONObject(i);val map=counts.getOrPut(row.getString("message_id")){linkedMapOf()}
            val emoji=row.getString("reaction");map[emoji]=(map[emoji]?:0)+1
        }
        return counts.mapValues{(_,map)->map.entries.joinToString("   "){ "${it.key} ${it.value}" }}
    }

    fun folders(s:IopoSession):List<IopoChatFolder>{
        val uid=URLEncoder.encode("eq.${s.userId}","UTF-8")
        val rows=JSONArray(call("GET","/rest/v1/chat_folders?select=id,name&user_id=$uid&order=created_at.asc",s.accessToken))
        return (0 until rows.length()).map{val row=rows.getJSONObject(it);IopoChatFolder(row.getString("id"),row.getString("name"))}
    }

    fun folderMemberships(s:IopoSession):Map<String,Set<String>>{
        val uid=URLEncoder.encode("eq.${s.userId}","UTF-8")
        val rows=JSONArray(call("GET","/rest/v1/chat_folder_members?select=folder_id,chat_id&user_id=$uid",s.accessToken))
        val result=linkedMapOf<String,MutableSet<String>>()
        for(i in 0 until rows.length()){
            val row=rows.getJSONObject(i)
            result.getOrPut(row.getString("folder_id")){linkedSetOf()}.add(row.getString("chat_id"))
        }
        return result.mapValues{it.value.toSet()}
    }

    fun createGroupInvite(s:IopoSession,chatId:String):String{
        val token=java.util.UUID.randomUUID().toString().replace("-","")+java.util.UUID.randomUUID().toString().replace("-","")
        val hash=java.security.MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it)}
        call("POST","/rest/v1/group_invites",s.accessToken,
            JSONObject().put("chat_id",chatId).put("created_by",s.userId).put("token_hash",hash),"return=minimal")
        return "vlachat://group-invite?token=$token"
    }

    fun acceptGroupInvite(s:IopoSession,token:String):String{
        require(token.matches(Regex("^[a-fA-F0-9]{40,80}$"))){"لینک دعوت معتبر نیست."}
        val result=call("POST","/rest/v1/rpc/accept_group_invite",s.accessToken,JSONObject().put("p_token",token))
        return result.trim().removeSurrounding("\"")
    }

    fun createFolder(s:IopoSession,name:String):String{
        val row=JSONArray(call("POST","/rest/v1/chat_folders?select=id",s.accessToken,JSONObject().put("user_id",s.userId).put("name",name.trim()),"return=representation"))
        return row.getJSONObject(0).getString("id")
    }

    fun addChatToFolder(s:IopoSession,folderId:String,chatId:String){
        call("POST","/rest/v1/chat_folder_members?on_conflict=folder_id,chat_id",s.accessToken,
            JSONObject().put("folder_id",folderId).put("chat_id",chatId).put("user_id",s.userId),"resolution=merge-duplicates,return=minimal")
    }

    fun scheduleMessage(s:IopoSession,chatId:String,body:String,sendAt:String,silent:Boolean){
        call("POST","/rest/v1/scheduled_messages",s.accessToken,
            JSONObject().put("chat_id",chatId).put("sender_id",s.userId).put("body",body.trim()).put("send_at",sendAt).put("silent",silent),"return=minimal")
    }

    fun publishShowcase(s:IopoSession,type:String,body:String,mediaPath:String?=null){
        require(type=="story"||type=="post")
        val cleanBody=body.trim().ifBlank{if(mediaPath!=null)" " else error("متن یا رسانه برای انتشار لازم است.")}
        val row=JSONObject().put("user_id",s.userId).put("item_type",type).put("body",cleanBody)
        if(mediaPath!=null)row.put("media_path",mediaPath)
        if(type=="story")row.put("expires_at",java.time.Instant.now().plusSeconds(24*60*60).toString())
        call("POST","/rest/v1/showcase_items",s.accessToken,row,"return=minimal")
    }
    fun uploadShowcaseMedia(s:IopoSession,fileName:String,mime:String,bytes:ByteArray):String{
        require(mime.startsWith("image/")||mime=="video/mp4"||mime=="video/webm"){"این نوع فایل پشتیبانی نمی‌شود."}
        require(bytes.isNotEmpty()&&bytes.size<=50*1024*1024){"حجم رسانه باید حداکثر ۵۰ مگابایت باشد."}
        val ext=when(mime){"image/png"->"png";"image/webp"->"webp";"video/mp4"->"mp4";"video/webm"->"webm";else->"jpg"}
        val path="${s.userId}/${java.util.UUID.randomUUID()}.$ext"
        storageRequest("POST","object/showcase-media/${encodedPath(path)}",s,bytes,mime)
        return path
    }
    fun signedShowcaseMediaUrl(s:IopoSession,path:String):String{
        val result=JSONObject(storageRequest("POST","object/sign/showcase-media/${encodedPath(path)}",s,JSONObject().put("expiresIn",3600).toString().toByteArray(Charsets.UTF_8),"application/json"))
        val signed=result.optString("signedURL")
        return if(signed.startsWith("http"))signed else base+if(signed.startsWith("/"))"/storage/v1$signed" else "/storage/v1/$signed"
    }
    fun showcase(s:IopoSession):List<IopoShowcasePost>{
        val rows=JSONArray(call("GET","/rest/v1/showcase_items?select=id,user_id,item_type,body,media_path,created_at&order=created_at.desc&limit=100",s.accessToken))
        return (0 until rows.length()).map{idx->
            val x=rows.getJSONObject(idx);val uid=x.getString("user_id");val id=x.getString("id")
            val encUid=URLEncoder.encode("eq.$uid","UTF-8")
            val profile=JSONArray(call("GET","/rest/v1/profiles?select=username,display_name,avatar_url&id=$encUid&limit=1",s.accessToken)).optJSONObject(0)
            val encId=URLEncoder.encode("eq.$id","UTF-8")
            val likes=JSONArray(call("GET","/rest/v1/showcase_likes?select=user_id&item_id=$encId",s.accessToken))
            val comments=JSONArray(call("GET","/rest/v1/showcase_comments?select=id&item_id=$encId",s.accessToken))
            val saved=JSONArray(call("GET","/rest/v1/showcase_saved_items?select=item_id&item_id=$encId&user_id=eq.${s.userId}",s.accessToken))
            IopoShowcasePost(id,uid,profile?.optString("username").orEmpty().ifBlank{"کاربر"},profile?.optString("display_name").orEmpty().ifBlank{"کاربر"},
                profile?.optString("avatar_url")?.takeIf{it.isNotBlank()&&it!="null"},x.optString("item_type"),x.optString("body"),
                x.optString("media_path").takeIf{it.isNotBlank()&&it!="null"},x.optString("media_path").takeIf{it.isNotBlank()&&it!="null"}?.let{signedShowcaseMediaUrl(s,it)},x.optString("created_at"),likes.length(),comments.length(),
                (0 until likes.length()).any{likes.getJSONObject(it).optString("user_id")==s.userId},
                saved.length()>0)
        }
    }
    fun toggleShowcaseLike(s:IopoSession,itemId:String,liked:Boolean){
        val id=URLEncoder.encode("eq.$itemId","UTF-8");val uid=URLEncoder.encode("eq.${s.userId}","UTF-8")
        if(liked)call("DELETE","/rest/v1/showcase_likes?item_id=$id&user_id=$uid",s.accessToken)
        else call("POST","/rest/v1/showcase_likes",s.accessToken,JSONObject().put("item_id",itemId).put("user_id",s.userId),"return=minimal")
    }
    fun showcaseComments(s:IopoSession,itemId:String):List<IopoShowcaseComment>{
        val id=URLEncoder.encode("eq.$itemId","UTF-8")
        val rows=JSONArray(call("GET","/rest/v1/showcase_comments?select=id,user_id,body,created_at,reply_to_id&item_id=$id&order=created_at.asc",s.accessToken))
        return (0 until rows.length()).map{i->
            val x=rows.getJSONObject(i);val uid=URLEncoder.encode("eq.${x.getString("user_id")}","UTF-8")
            val p=JSONArray(call("GET","/rest/v1/profiles?select=username,display_name&id=$uid&limit=1",s.accessToken)).optJSONObject(0)
            IopoShowcaseComment(x.getString("id"),p?.optString("username").orEmpty().ifBlank{"کاربر"},p?.optString("display_name").orEmpty().ifBlank{"کاربر"},x.optString("body"),x.optString("created_at"),x.optString("reply_to_id").takeIf{it.isNotBlank()&&it!="null"})
        }
    }
    fun addShowcaseComment(s:IopoSession,itemId:String,body:String,replyToId:String?=null){
        require(body.isNotBlank()&&body.length<=2000)
        val row=JSONObject().put("item_id",itemId).put("user_id",s.userId).put("body",body.trim())
        if(replyToId!=null)row.put("reply_to_id",replyToId)
        call("POST","/rest/v1/showcase_comments",s.accessToken,row,"return=minimal")
    }
    fun toggleShowcaseSaved(s:IopoSession,itemId:String,saved:Boolean){
        val id=URLEncoder.encode("eq.$itemId","UTF-8")
        val uid=URLEncoder.encode("eq.${s.userId}","UTF-8")
        if(saved)call("DELETE","/rest/v1/showcase_saved_items?item_id=$id&user_id=$uid",s.accessToken)
        else call("POST","/rest/v1/showcase_saved_items",s.accessToken,JSONObject().put("item_id",itemId).put("user_id",s.userId),"return=minimal")
    }
    fun deleteShowcaseComment(s:IopoSession,commentId:String){
        val id=URLEncoder.encode("eq.$commentId","UTF-8")
        call("DELETE","/rest/v1/showcase_comments?id=$id&user_id=eq.${s.userId}",s.accessToken)
    }
    fun deleteShowcaseItem(s:IopoSession,itemId:String){
        val id=URLEncoder.encode("eq.$itemId","UTF-8")
        call("DELETE","/rest/v1/showcase_items?id=$id&user_id=eq.${s.userId}",s.accessToken)
    }
    fun deleteFolder(s:IopoSession,folderId:String){
        val id=URLEncoder.encode("eq.$folderId","UTF-8")
        call("DELETE","/rest/v1/chat_folders?id=$id&user_id=eq.${s.userId}",s.accessToken)
    }
}
