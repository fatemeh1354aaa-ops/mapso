package com.iopo.chat

import android.Manifest
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

import android.media.MediaRecorder
import android.app.DownloadManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Build
import android.os.Looper
import android.os.Handler
import android.os.Environment
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONObject
import org.webrtc.SurfaceViewRenderer
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.concurrent.Executors
import java.io.File

private val Purple=Color(0xFF7138C8)
private val Pale=Color(0xFFF3ECFC)

class MainActivity:ComponentActivity(){
    private val api=SupabaseApi()
    private lateinit var store:SecureSessionStore
    private val worker=Executors.newSingleThreadExecutor()
    private val realtimeWorker=Executors.newSingleThreadExecutor()
    private var realtime:SupabaseRealtime?=null
    private var callManager:WebRtcCallManager?=null
    private var activeCallId by mutableStateOf<String?>(null)
    private var activePeerId by mutableStateOf<String?>(null)
    private var activeCallChatId by mutableStateOf<String?>(null)
    private var activeCallType by mutableStateOf("audio")
    private var activeCallIsCaller=false
    private var incomingCall by mutableStateOf<JSONObject?>(null)
    private var callScreen by mutableStateOf(false)
    private var callStatus by mutableStateOf("در حال آماده‌سازی تماس…")
    private var micEnabled by mutableStateOf(true)
    private var cameraEnabled by mutableStateOf(true)
    private var speakerEnabled by mutableStateOf(true)
    private val callTimeoutRunnable=Runnable{if(activeCallIsCaller&&activeCallId!=null){callStatus="پاسخی دریافت نشد.";endCall(true)}}
    private var pendingPermissionVideo=false
    private val pendingIce=mutableListOf<Pair<String,JSONObject>>()
    private var session by mutableStateOf<IopoSession?>(null)
    private var profileOk by mutableStateOf(false)
    private var busy by mutableStateOf(false)
    private var voiceRecording by mutableStateOf(false)
    private var voiceRecorder:MediaRecorder?=null
    private var voiceFile:File?=null
    private var status by mutableStateOf("")
    private var chats by mutableStateOf<List<IopoChat>>(emptyList())
    private var publicGroupResults by mutableStateOf<List<IopoChat>>(emptyList())
    private var publicDirectory by mutableStateOf<List<IopoPublicGroup>>(emptyList())
    private var customFolders by mutableStateOf<List<IopoChatFolder>>(emptyList())
    private var folderMemberships by mutableStateOf<Map<String,Set<String>>>(emptyMap())
    private var reactionSummaries by mutableStateOf<Map<String,String>>(emptyMap())
    private var showcaseScreen by mutableStateOf(false)
    private var showcaseItems by mutableStateOf<List<IopoShowcasePost>>(emptyList())
    private var showcaseComments by mutableStateOf<List<IopoShowcaseComment>>(emptyList())
    private var selectedShowcasePost by mutableStateOf<String?>(null)
    private var pendingGroupInvite by mutableStateOf<String?>(null)
    private var groupsScreen by mutableStateOf(false)
    private var active by mutableStateOf<IopoChat?>(null)
    private var messages by mutableStateOf<List<IopoMessage>>(emptyList())
    private var replyTarget by mutableStateOf<IopoMessage?>(null)
    private var groupMemberItems by mutableStateOf<List<IopoGroupMember>>(emptyList())
    private var activePeerBlocked by mutableStateOf(false)
    private var appSettings by mutableStateOf(IopoSettings())
    private var settingsScreen by mutableStateOf(false)
    private var notificationsScreen by mutableStateOf(false)
    private var menuScreen by mutableStateOf(false)
    private var profileScreen by mutableStateOf(false)
    private var profileName by mutableStateOf("")
    private var profilePhone by mutableStateOf("")
    private var profileAvatar by mutableStateOf("")
    private var notificationItems by mutableStateOf<List<IopoNotification>>(emptyList())
    private var pendingLocationPermission=false
    private var appVisible=false
    private lateinit var localDeviceId:String
    private var activeDeviceIsPrimary=false
    private var deviceSessions by mutableStateOf<List<IopoDeviceSession>>(emptyList())
    private var peerPresence by mutableStateOf<IopoPresence?>(null)
    private val lifecycleHandler=Handler(Looper.getMainLooper())
    private val heartbeatRunnable=object:Runnable{
        override fun run(){
            val current=session ?: return
            worker.execute{
                try{
                    if(!api.touchDevice(current,localDeviceId)){
                        rotateLocalDeviceId()
                        runOnUiThread{status="این دستگاه از نشست‌های فعال خارج شده است.";logout()}
                        return@execute
                    }
                    api.setPresence(current,true)
                    val groupRows=active?.takeIf{it.type=="group"}?.let{api.groupMembers(current,it.id)}
                    val directoryRows=if(groupsScreen)api.publicGroups(current) else null
                    runOnUiThread{
                        if(active?.type=="direct")refreshPeerPresence()
                        if(groupRows!=null && active?.type=="group")groupMemberItems=groupRows
                        if(directoryRows!=null && groupsScreen)publicDirectory=directoryRows
                    }
                }catch(_:Exception){}
            }
            lifecycleHandler.postDelayed(this,15_000)
        }
    }

    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        store=SecureSessionStore(this)
        localDeviceId=getSharedPreferences("iopo_device",MODE_PRIVATE).getString("id",null)?:java.util.UUID.randomUUID().toString().also{getSharedPreferences("iopo_device",MODE_PRIVATE).edit().putString("id",it).apply()}
        session=store.load()
        val isAuthCallback=intent?.data?.let{it.scheme=="vlachat"&&it.host=="login-callback"}==true
        if(isAuthCallback) handleIntent(intent) else {
            if(intent?.data?.host=="group-invite")handleIntent(intent)
            if(session!=null)refreshSession()
        }
        setContent{
       private fun ShowcaseView(posts:List<IopoShowcasePost>,status:String,busy:Boolean,onPublish:(String,String,Uri?)->Unit,onLike:(IopoShowcasePost)->Unit,onSave:(IopoShowcasePost)->Unit,onDelete:(IopoShowcasePost)->Unit,onComments:(IopoShowcasePost)->Unit,selected:String?,comments:List<IopoShowcaseComment>,onAddComment:(String,String?)->Unit,onBack:()->Unit,onCloseComments:()->Unit,myUserId:String){
 var compose by remember{mutableStateOf(false)};var menuPost by remember{mutableStateOf<String?>(null)};var activeStory by remember{mutableStateOf<IopoShowcasePost?>(null)};var replyTo by remember{mutableStateOf<String?>(null)};var type by remember{mutableStateOf("post")};var body by remember{mutableStateOf("")};var picked by remember{mutableStateOf<Uri?>(null)};var draft by remember{mutableStateOf("")}
 val imagePicker=androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()){picked=it}
 val videoPicker=androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()){picked=it}
 Column(Modifier.fillMaxSize().background(Color.White)){
  Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically){Text("vlachat",fontSize=25.sp,fontWeight=FontWeight.ExtraBold,color=Purple);Spacer(Modifier.weight(1f));IconButton(onClick={compose=true}){Icon(Icons.Default.AddBox,"انتشار")}}
  Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(10.dp),horizontalArrangement=Arrangement.spacedBy(14.dp)){
   Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.clickable{compose=true}){Box(Modifier.size(70.dp).border(2.dp,Color.LightGray,CircleShape),contentAlignment=Alignment.Center){Text("＋",fontSize=28.sp,color=Purple)};Text("داستان شما",fontSize=11.sp)}
   posts.filter{it.type=="story"}.forEach{p->Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.clickable{activeStory=p}){Box(Modifier.size(70.dp).border(3.dp,Brush.sweepGradient(listOf(Purple,Color.Magenta,Color.Yellow,Purple)),CircleShape).padding(4.dp),contentAlignment=Alignment.Center){if(p.avatarUrl!=null)coil.compose.AsyncImage(p.avatarUrl,null,Modifier.fillMaxSize().clip(CircleShape))else Text(p.username.take(1),color=Purple)};Text(p.username.take(10),fontSize=11.sp)}}
  }
  Divider()
  LazyColumn(Modifier.weight(1f)){items(posts.filter{it.type=="post"},key={it.id}){p->
   Column(Modifier.fillMaxWidth()){
    Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically){if(p.avatarUrl!=null)coil.compose.AsyncImage(p.avatarUrl,null,Modifier.size(38.dp).clip(CircleShape))else Box(Modifier.size(38.dp).background(Color(0xFFEDE7F6),CircleShape),contentAlignment=Alignment.Center){Text(p.username.take(1),color=Purple)};Column(Modifier.weight(1f).padding(start=9.dp)){Text(p.username,fontWeight=FontWeight.Bold);Text(p.displayName,fontSize=11.sp,color=Color.Gray)};Box{IconButton(onClick={menuPost=if(menuPost==p.id)null else p.id}){Icon(Icons.Default.MoreHoriz,"بیشتر")}
                        DropdownMenu(expanded=menuPost==p.id,onDismissRequest={menuPost=null}){if(p.userId==myUserId)DropdownMenuItem(text={Text("حذف پست")},onClick={menuPost=null;onDelete(p)});DropdownMenuItem(text={Text("اشتراک‌گذاری")},onClick={menuPost=null;val send=android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT,p.body);androidx.compose.ui.platform.LocalContext.current.startActivity(android.content.Intent.createChooser(send,"اشتراک‌گذاری پست"))})}}}
    if(p.mediaUrl!=null&&p.mediaPath?.substringAfterLast(".")?.lowercase() in listOf("mp4","webm"))androidx.compose.ui.viewinterop.AndroidView(factory={ctx->android.widget.VideoView(ctx).apply{setVideoURI(Uri.parse(p.mediaUrl));setOnPreparedListener{it.isLooping=true;start()}}},modifier=Modifier.fillMaxWidth().aspectRatio(1f))else if(p.mediaUrl!=null)coil.compose.AsyncImage(p.mediaUrl,null,Modifier.fillMaxWidth().aspectRatio(1f),contentScale=androidx.compose.ui.layout.ContentScale.Crop)else if(p.mediaPath!=null)Box(Modifier.fillMaxWidth().aspectRatio(1f).background(Color(0xFFECE7F2)),contentAlignment=Alignment.Center){Text("بارگذاری تصویر...",color=Purple)}else Box(Modifier.fillMaxWidth().aspectRatio(1f).background(Brush.linearGradient(listOf(Color(0xFFEDE7F6),Color(0xFFF9E8EF),Color(0xFFE8EEF8)))),contentAlignment=Alignment.Center){Text(p.body,Modifier.padding(24.dp),fontSize=22.sp,color=Color(0xFF34264B),textAlign=TextAlign.Center)}
    Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically){IconButton(onClick={onLike(p)}){Icon(if(p.liked)Icons.Default.Favorite else Icons.Default.FavoriteBorder,"پسند",tint=if(p.liked)Color.Red else Color.Black)};IconButton(onClick={onComments(p)}){Icon(Icons.Default.ModeComment,"دیدگاه")};Spacer(Modifier.weight(1f));IconButton(onClick={onSave(p)}){Icon(if(p.saved)Icons.Default.Bookmark else Icons.Default.BookmarkBorder,"ذخیره",tint=if(p.saved)Purple else Color.Black)}}
    Text(p.likeCount.toString()+" پسند",Modifier.padding(horizontal=14.dp),fontWeight=FontWeight.Bold,fontSize=12.sp)
    if(p.body.isNotBlank())Text(p.username+"  "+p.body,Modifier.padding(horizontal=14.dp,vertical=4.dp),fontSize=13.sp)
    Text("دیدن "+p.commentCount+" دیدگاه",Modifier.clickable{onComments(p)}.padding(14.dp),fontSize=12.sp,color=Color.Gray);Divider()
   }
  }}
  Row(Modifier.fillMaxWidth().border(0.5.dp,Color.LightGray).padding(10.dp),horizontalArrangement=Arrangement.SpaceEvenly){Icon(Icons.Default.Home,"خانه");Icon(Icons.Default.Search,"جست‌وجو");Icon(Icons.Default.AddCircleOutline,"انتشار",Modifier.clickable{compose=true});Icon(Icons.Default.VideoLibrary,"ویدیو");Icon(Icons.Default.Person,"پروفایل")}
  StatusLine(status)
 }
 if(compose)AlertDialog(onDismissRequest={compose=false},title={Text("انتشار در ویترین")},text={Column{Row{FilterChip(type=="post",{type="post"},{Text("پست")});FilterChip(type=="story",{type="story"},{Text("استوری")})};OutlinedTextField(body,{body=it},label={Text("متن یا کپشن")});Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(onClick={imagePicker.launch("image/*")}){Text("انتخاب عکس")};OutlinedButton(onClick={videoPicker.launch("video/*")}){Text("انتخاب ویدیو")}}
            if(picked!=null)Text("رسانه انتخاب شد.",fontSize=12.sp,color=Purple)}},confirmButton={TextButton(enabled=(body.isNotBlank()||picked!=null)&&!busy,onClick={onPublish(type,body,picked);compose=false;body="";picked=null}){Text("انتشار")}},dismissButton={TextButton(onClick={compose=false}){Text("لغو")}})
 if(selected!=null)AlertDialog(onDismissRequest=onCloseComments,title={Text("دیدگاه‌ها")},text={Column(Modifier.heightIn(max=420.dp)){LazyColumn(Modifier.weight(1f,false)){items(comments,key={it.id}){c->Column(Modifier.padding(vertical=5.dp)){Text(c.username,fontWeight=FontWeight.Bold);if(c.replyToId!=null)Text("پاسخ به دیدگاه",fontSize=10.sp,color=Purple);Text(c.body);TextButton(onClick={replyTo=c.id}){Text("پاسخ",fontSize=11.sp)}}}};if(replyTo!=null)Row(verticalAlignment=Alignment.CenterVertically){Text("در حال پاسخ به دیدگاه",Modifier.weight(1f),fontSize=11.sp,color=Purple);TextButton(onClick={replyTo=null}){Text("لغو")}}
            OutlinedTextField(draft,{draft=it},placeholder={Text("دیدگاهت را بنویس...")})}},confirmButton={TextButton(enabled=draft.isNotBlank()&&!busy,onClick={onAddComment(draft,replyTo);draft="";replyTo=null}){Text("ارسال")}},dismissButton={TextButton(onClick={onCloseComments;draft="";replyTo=null}){Text("بستن")}})
    if(activeStory!=null){val story=activeStory!!;AlertDialog(onDismissRequest={activeStory=null},title={Text(story.username)},text={Column{if(story.mediaUrl!=null){if(story.mediaPath?.substringAfterLast(".")?.lowercase() in listOf("mp4","webm"))androidx.compose.ui.viewinterop.AndroidView(factory={ctx->android.widget.VideoView(ctx).apply{setVideoURI(Uri.parse(story.mediaUrl));setOnPreparedListener{it.isLooping=true;start()}}},modifier=Modifier.fillMaxWidth().height(360.dp))else coil.compose.AsyncImage(story.mediaUrl,null,Modifier.fillMaxWidth().height(360.dp),contentScale=androidx.compose.ui.layout.ContentScale.Fit)};Text(story.body,Modifier.padding(top=8.dp))}},confirmButton={TextButton(onClick={activeStory=null}){Text("بستن")}})}
private fun ShowcaseView(posts:List<IopoShowcasePost>,status:String,busy:Boolean,onPublish:(String,String,Uri?)->Unit,onLike:(IopoShowcasePost)->Unit,onSave:(IopoShowcasePost)->Unit,onDelete:(IopoShowcasePost)->Unit,onComments:(IopoShowcasePost)->Unit,selected:String?,comments:List<IopoShowcaseComment>,onAddComment:(String,String?)->Unit,onBack:()->Unit,onCloseComments:()->Unit,myUserId:String){
 var compose by remember{mutableStateOf(false)};var menuPost by remember{mutableStateOf<String?>(null)};var activeStory by remember{mutableStateOf<IopoShowcasePost?>(null)};var replyTo by remember{mutableStateOf<String?>(null)};var type by remember{mutableStateOf("post")};var body by remember{mutableStateOf("")};var picked by remember{mutableStateOf<Uri?>(null)};var draft by remember{mutableStateOf("")}
 val imagePicker=androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()){picked=it}
 val videoPicker=androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()){picked=it}
 val context=androidx.compose.ui.platform.LocalContext.current
 Column(Modifier.fillMaxSize().background(Color.White)){
  Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically){Text("vlachat",fontSize=25.sp,fontWeight=FontWeight.ExtraBold,color=Purple);Spacer(Modifier.weight(1f));IconButton(onClick={compose=true}){Icon(Icons.Default.AddBox,"انتشار")}}
  Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(10.dp),horizontalArrangement=Arrangement.spacedBy(14.dp)){
   Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.clickable{compose=true}){Box(Modifier.size(70.dp).border(2.dp,Color.LightGray,CircleShape),contentAlignment=Alignment.Center){Text("＋",fontSize=28.sp,color=Purple)};Text("داستان شما",fontSize=11.sp)}
   posts.filter{it.type=="story"}.forEach{p->Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.clickable{activeStory=p}){Box(Modifier.size(70.dp).border(3.dp,Brush.sweepGradient(listOf(Purple,Color.Magenta,Color.Yellow,Purple)),CircleShape).padding(4.dp),contentAlignment=Alignment.Center){if(p.avatarUrl!=null)coil.compose.AsyncImage(p.avatarUrl,null,Modifier.fillMaxSize().clip(CircleShape))else Text(p.username.take(1),color=Purple)};Text(p.username.take(10),fontSize=11.sp)}}
  }
  Divider()
  LazyColumn(Modifier.weight(1f)){items(posts.filter{it.type=="post"},key={it.id}){p->
   Column(Modifier.fillMaxWidth()){
    Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically){if(p.avatarUrl!=null)coil.compose.AsyncImage(p.avatarUrl,null,Modifier.size(38.dp).clip(CircleShape))else Box(Modifier.size(38.dp).background(Color(0xFFEDE7F6),CircleShape),contentAlignment=Alignment.Center){Text(p.username.take(1),color=Purple)};Column(Modifier.weight(1f).padding(start=9.dp)){Text(p.username,fontWeight=FontWeight.Bold);Text(p.displayName,fontSize=11.sp,color=Color.Gray)};Box{IconButton(onClick={menuPost=if(menuPost==p.id)null else p.id}){Icon(Icons.Default.MoreHoriz,"بیشتر")}
                        DropdownMenu(expanded=menuPost==p.id,onDismissRequest={menuPost=null}){if(p.userId==myUserId)DropdownMenuItem(text={Text("حذف پست")},onClick={menuPost=null;onDelete(p)});DropdownMenuItem(text={Text("اشتراک‌گذاری")},onClick={menuPost=null;val send=android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT,p.body);context.startActivity(android.content.Intent.createChooser(send,"اشتراک‌گذاری پست"))})}}}
    if(p.mediaUrl!=null&&p.mediaPath?.substringAfterLast(".")?.lowercase() in listOf("mp4","webm"))androidx.compose.ui.viewinterop.AndroidView(factory={ctx->android.widget.VideoView(ctx).apply{setVideoURI(Uri.parse(p.mediaUrl));setOnPreparedListener{it.isLooping=true;start()}}},modifier=Modifier.fillMaxWidth().aspectRatio(1f))else if(p.mediaUrl!=null)coil.compose.AsyncImage(p.mediaUrl,null,Modifier.fillMaxWidth().aspectRatio(1f),contentScale=androidx.compose.ui.layout.ContentScale.Crop)else if(p.mediaPath!=null)Box(Modifier.fillMaxWidth().aspectRatio(1f).background(Color(0xFFECE7F2)),contentAlignment=Alignment.Center){Text("بارگذاری تصویر...",color=Purple)}else Box(Modifier.fillMaxWidth().aspectRatio(1f).background(Brush.linearGradient(listOf(Color(0xFFEDE7F6),Color(0xFFF9E8EF),Color(0xFFE8EEF8)))),contentAlignment=Alignment.Center){Text(p.body,Modifier.padding(24.dp),fontSize=22.sp,color=Color(0xFF34264B),textAlign=TextAlign.Center)}
    Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically){IconButton(onClick={onLike(p)}){Icon(if(p.liked)Icons.Default.Favorite else Icons.Default.FavoriteBorder,"پسند",tint=if(p.liked)Color.Red else Color.Black)};IconButton(onClick={onComments(p)}){Icon(Icons.Default.ModeComment,"دیدگاه")};Spacer(Modifier.weight(1f));IconButton(onClick={onSave(p)}){Icon(if(p.saved)Icons.Default.Bookmark else Icons.Default.BookmarkBorder,"ذخیره",tint=if(p.saved)Purple else Color.Black)}}
    Text(p.likeCount.toString()+" پسند",Modifier.padding(horizontal=14.dp),fontWeight=FontWeight.Bold,fontSize=12.sp)
    if(p.body.isNotBlank())Text(p.username+"  "+p.body,Modifier.padding(horizontal=14.dp,vertical=4.dp),fontSize=13.sp)
    Text("دیدن "+p.commentCount+" دیدگاه",Modifier.clickable{onComments(p)}.padding(14.dp),fontSize=12.sp,color=Color.Gray);Divider()
   }
  }}
  Row(Modifier.fillMaxWidth().border(0.5.dp,Color.LightGray).padding(10.dp),horizontalArrangement=Arrangement.SpaceEvenly){Icon(Icons.Default.Home,"خانه");Icon(Icons.Default.Search,"جست‌وجو");Icon(Icons.Default.AddCircleOutline,"انتشار",Modifier.clickable{compose=true});Icon(Icons.Default.VideoLibrary,"ویدیو");Icon(Icons.Default.Person,"پروفایل")}
  StatusLine(status)
 }
 if(compose)AlertDialog(onDismissRequest={compose=false},title={Text("انتشار در ویترین")},text={Column{Row{FilterChip(type=="post",{type="post"},{Text("پست")});FilterChip(type=="story",{type="story"},{Text("استوری")})};OutlinedTextField(body,{body=it},label={Text("متن یا کپشن")});Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(onClick={imagePicker.launch("image/*")}){Text("انتخاب عکس")};OutlinedButton(onClick={videoPicker.launch("video/*")}){Text("انتخاب ویدیو")}}
            if(picked!=null)Text("رسانه انتخاب شد.",fontSize=12.sp,color=Purple)}},confirmButton={TextButton(enabled=(body.isNotBlank()||picked!=null)&&!busy,onClick={onPublish(type,body,picked);compose=false;body="";picked=null}){Text("انتشار")}},dismissButton={TextButton(onClick={compose=false}){Text("لغو")}})
 if(selected!=null)AlertDialog(onDismissRequest=onCloseComments,title={Text("دیدگاه‌ها")},text={Column(Modifier.heightIn(max=420.dp)){LazyColumn(Modifier.weight(1f,false)){items(comments,key={it.id}){c->Column(Modifier.padding(vertical=5.dp)){Text(c.username,fontWeight=FontWeight.Bold);if(c.replyToId!=null)Text("پاسخ به دیدگاه",fontSize=10.sp,color=Purple);Text(c.body);TextButton(onClick={replyTo=c.id}){Text("پاسخ",fontSize=11.sp)}}}};if(replyTo!=null)Row(verticalAlignment=Alignment.CenterVertically){Text("در حال پاسخ به دیدگاه",Modifier.weight(1f),fontSize=11.sp,color=Purple);TextButton(onClick={replyTo=null}){Text("لغو")}}
            OutlinedTextField(draft,{draft=it},placeholder={Text("دیدگاهت را بنویس...")})}},confirmButton={TextButton(enabled=draft.isNotBlank()&&!busy,onClick={onAddComment(draft,replyTo);draft="";replyTo=null}){Text("ارسال")}},dismissButton={TextButton(onClick={onCloseComments;draft="";replyTo=null}){Text("بستن")}})
    if(activeStory!=null){val story=activeStory!!;AlertDialog(onDismissRequest={activeStory=null},title={Text(story.username)},text={Column{if(story.mediaUrl!=null){if(story.mediaPath?.substringAfterLast(".")?.lowercase() in listOf("mp4","webm"))androidx.compose.ui.viewinterop.AndroidView(factory={ctx->android.widget.VideoView(ctx).apply{setVideoURI(Uri.parse(story.mediaUrl));setOnPreparedListener{it.isLooping=true;start()}}},modifier=Modifier.fillMaxWidth().height(360.dp))else coil.compose.AsyncImage(story.mediaUrl,null,Modifier.fillMaxWidth().height(360.dp),contentScale=androidx.compose.ui.layout.ContentScale.Fit)};Text(story.body,Modifier.padding(top=8.dp))}},confirmButton={TextButton(onClick={activeStory=null}){Text("بستن")}})}
