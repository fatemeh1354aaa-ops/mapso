package com.iopo.chat

import android.Manifest
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

import android.media.MediaRecorder
import android.media.MediaPlayer
import android.app.DownloadManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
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
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.viewinterop.AndroidView
import android.view.LayoutInflater
import android.widget.LinearLayout
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.json.JSONObject
import org.webrtc.SurfaceViewRenderer
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.ModeComment
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Person
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import coil.compose.AsyncImage
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.concurrent.Executors
import java.io.File

private val Purple=Color(0xFF2B98F0)
private val TelegramBlue=Color(0xFF2B98F0)
private val PurpleDark=Color(0xFF1976D2)
private val PurpleLight=Color(0xFFE3F2FD)
private val PurpleBg=Color(0xFFF3F4F6)
private val PurpleAccent=Color(0xFF2B98F0)
private val Pale=PurpleLight
private val TgHeader=Color.White
private val TgChatBg=Color(0xFFDCE5EC)
private val TgOutgoing=Color(0xFFEEFFDE)
private val TgIncoming=Color(0xFFFFFFFF)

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
    private var connectionLabel by mutableStateOf("درحال اتصال")
    private var networkCallback:ConnectivityManager.NetworkCallback?=null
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
    private var mediaPreviewUrl by mutableStateOf<String?>(null)
    private var mediaPreviewMime by mutableStateOf("")
    private var mediaPreviewTitle by mutableStateOf("")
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
        hideNavigationBar()
        watchNetworkConnection()
        store=SecureSessionStore(this)
        localDeviceId=getSharedPreferences("iopo_device",MODE_PRIVATE).getString("id",null)?:java.util.UUID.randomUUID().toString().also{getSharedPreferences("iopo_device",MODE_PRIVATE).edit().putString("id",it).apply()}
        session=store.load()
        val isAuthCallback=intent?.data?.let{it.scheme=="vlachat"&&it.host=="login-callback"}==true
        if(isAuthCallback) handleIntent(intent) else {
            if(intent?.data?.host=="group-invite")handleIntent(intent)
            if(session!=null)refreshSession() else startAnonymousSession()
        }
        setContent{
            val scheme=if(appSettings.darkMode) darkColorScheme(primary=Purple) else lightColorScheme(primary=Purple)
            MaterialTheme(colorScheme=scheme){
                Surface(Modifier.fillMaxSize(),color=if(appSettings.darkMode)Color(0xFF17131F) else Color.White){
                    BackHandler(enabled=menuScreen||settingsScreen||notificationsScreen||groupsScreen||showcaseScreen||profileScreen||active!=null){
                        when{
                            menuScreen -> menuScreen=false
                            settingsScreen -> settingsScreen=false
                            notificationsScreen -> notificationsScreen=false
                            groupsScreen -> groupsScreen=false
                            showcaseScreen -> {showcaseScreen=false;selectedShowcasePost=null;showcaseComments=emptyList()}
                            profileScreen -> profileScreen=false
                            active!=null -> {stopRealtime();active=null;replyTarget=null;peerPresence=null;startRealtime(null);status=""}
                        }
                    }
                    val activeScreen=when{
                        callScreen && callManager!=null -> "call"
                        session==null -> "guest"
                        !profileOk -> "profile-setup"
                        settingsScreen -> "settings"
                        notificationsScreen -> "notifications"
                        groupsScreen -> "groups"
                        showcaseScreen -> "showcase"
                        profileScreen -> "profile"
                        active!=null -> "chat"
                        else -> "chats"
                    }
                    when(activeScreen){
                        "call" -> CallView(
                            callManager!!,activeCallType=="video",callStatus,micEnabled,cameraEnabled,speakerEnabled,
                            {micEnabled=!micEnabled;callManager?.setMicrophoneEnabled(micEnabled)},
                            {cameraEnabled=!cameraEnabled;callManager?.setCameraEnabled(cameraEnabled)},
                            {speakerEnabled=!speakerEnabled;callManager?.setSpeakerEnabled(speakerEnabled)},
                            {endCall(true)}
                        )
                        "guest" -> Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                            Text("ساخت حساب مهمان بدون ثبت‌نام")
                            StatusLine(status)
                            Button(onClick=::startAnonymousSession,enabled=!busy){Text("تلاش دوباره")}
                        }
                        "profile-setup" -> ProfileView(status,busy,::saveProfile)
                        "settings" -> Column(Modifier.fillMaxSize()){
                            Box(Modifier.weight(1f).fillMaxWidth()){SettingsView(appSettings,status,busy,profilePhone,profileName,profileAvatar,::updateSettings,::clearAppCache,{settingsScreen=false},{settingsScreen=false;openProfile()},{logout()})}

                        }
                        "notifications" -> NotificationsView(notificationItems,{n->openNotification(n)},{notificationsScreen=false})
                        "groups" -> GroupDirectoryView(publicDirectory,busy,status,::joinDirectoryGroup,{groupsScreen=false})
                        "showcase" -> ShowcaseView(showcaseItems,status,busy,::publishShowcaseItem,::toggleShowcaseLike,::toggleShowcaseSaved,::deleteShowcasePost,::openShowcaseComments,selectedShowcasePost,showcaseComments,::addShowcaseComment,{showcaseScreen=false;showcaseItems=emptyList();selectedShowcasePost=null;showcaseComments=emptyList()},{selectedShowcasePost=null;showcaseComments=emptyList()},session?.userId.orEmpty(),profileName,profileAvatar,{profileScreen=true},{showcaseScreen=false},{showcaseScreen=false;settingsScreen=true})
                        "profile" -> ProfileEditView(profileName,profileAvatar,status,busy,::saveProfileName,::uploadAvatarFromUri,{profileScreen=false})
                        "chat" -> ChatView(active!!,messages,session!!.userId,status,busy,chats,appSettings.chatWallpaper,peerPresence,
                            {stopRealtime();active=null;replyTarget=null;peerPresence=null;startRealtime(null);status=""},::sendMessage,::startAudioCall,::startVideoCall,
                            ::uploadPickedAttachment,::shareLocation,::openAttachment,::downloadAttachment,::resolveAttachmentUrl,::openLocationMessage,replyTarget,
                            ::editMessage,::deleteMessage,::chooseReplyTarget,::forwardMessage,voiceRecording,::toggleVoiceRecording,::cancelVoiceRecording,{runCatching{(voiceRecorder?.maxAmplitude?:0).toFloat()/32767f}.getOrDefault(0f)},
                            reactionSummaries,::scheduleCurrentMessage,
                            ::addGroupMember,::blockCurrentPeer,::reportCurrentPeer,activePeerBlocked,::unblockCurrentPeer,
                            groupMemberItems,::loadGroupMembers,::removeGroupMember,::setGroupMemberRole,::reactToMessage,::createCurrentGroupInvite,::updateCurrentGroupDescription)
                        else -> ChatsView(chats,publicGroupResults,status,connectionLabel,busy,notificationItems.count{!it.read},appSettings.chatFoldersEnabled,customFolders,folderMemberships,::openChat,::newGroup,::newDirect,::searchPublicGroups,::joinPublicGroup,
                            ::createChatFolder,::addChatToFolder,::deleteChatFolder,{showcaseScreen=true;loadShowcase()},
                            {settingsScreen=true},{profileScreen=true},{loadNotifications()},::logout,{menuScreen=true})
                    }
                    IopoSideDrawer(
                        visible=menuScreen,
                        displayName=profileName,
                        phone=profilePhone,
                        avatar=profileAvatar,
                        chatCount=chats.size,
                        onDismiss={menuScreen=false},
                        onProfile={openProfile()},
                        onSettings={menuScreen=false;settingsScreen=true},
                        onNotifications={menuScreen=false;loadNotifications()},
                        onLogout={menuScreen=false;logout()},
                        onGroups={menuScreen=false;loadPublicDirectory()}
                    )
                    mediaPreviewUrl?.let{url->
                        MediaPreviewDialog(url,mediaPreviewMime,mediaPreviewTitle,{mediaPreviewUrl=null;mediaPreviewMime="";mediaPreviewTitle=""})
                    }
                    incomingCall?.let { invite ->
                        AlertDialog(
                            onDismissRequest={},
                            title={Text("تماس ورودی")},
                            text={Text(if(invite.optJSONObject("payload")?.optString("media_type")=="video") "تماس تصویری ورودی" else "تماس صوتی ورودی")},
                            confirmButton={TextButton(onClick={acceptIncomingCall()}){Text("پاسخ")}},
                            dismissButton={TextButton(onClick={rejectIncomingCall()}){Text("رد تماس")}}
                        )
                    }
                }
            }
        }
    }

    private fun watchNetworkConnection(){
        val manager=getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        fun refresh(){
            val capabilities=manager.getNetworkCapabilities(manager.activeNetwork)
            val validated=capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)==true && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            runOnUiThread{connectionLabel=if(validated)"" else "در انتظار شبکه؛ اینترنت را روشن کن یا فیلترشکن را وصل کن"}
        }
        val callback=object:ConnectivityManager.NetworkCallback(){
            override fun onAvailable(network:Network){refresh()}
            override fun onLost(network:Network){refresh()}
            override fun onCapabilitiesChanged(network:Network,capabilities:NetworkCapabilities){refresh()}
        }
        networkCallback=callback
        try{manager.registerDefaultNetworkCallback(callback)}catch(_:Exception){}
        refresh()
    }

    override fun onDestroy(){
        try{networkCallback?.let{(getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager).unregisterNetworkCallback(it)}}catch(_:Exception){}
        networkCallback=null
        lifecycleHandler.removeCallbacks(heartbeatRunnable)
        stopRealtime()
        endCall(false)
        worker.shutdown()
        super.onDestroy()
    }
    override fun onWindowFocusChanged(hasFocus:Boolean){
        super.onWindowFocusChanged(hasFocus)
        if(hasFocus) hideNavigationBar()
    }

    private fun hideNavigationBar(){
        WindowInsetsControllerCompat(window,window.decorView).let { controller ->
            controller.systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        if(Build.VERSION.SDK_INT>=29){
            window.isNavigationBarContrastEnforced=false
            window.isStatusBarContrastEnforced=false
        }
    }

    override fun onNewIntent(intent:Intent){
        super.onNewIntent(intent);setIntent(intent);handleIntent(intent)
    }

    private fun handleIntent(intent:Intent?){
        val uri=intent?.data?:return
        if(uri.scheme!="vlachat")return
        if(uri.host=="group-invite"){
            val token=uri.getQueryParameter("token").orEmpty()
            if(token.isBlank()){status="لینک دعوت معتبر نیست.";return}
            pendingGroupInvite=token
            val current=session
            if(current!=null&&profileOk)processGroupInvite(current,token)
            else status="بعد از ورود، دعوت گروه به‌صورت خودکار بررسی می‌شود."
            return
        }
        if(uri.host!="login-callback")return
        busy=true
        worker.execute{
            try{
                val s=api.callback(uri.toString());store.save(s)
                val callbackType=uri.getQueryParameter("type") ?: uri.fragment?.split("&")?.firstOrNull{it.startsWith("type=")}?.substringAfter("=")
                runOnUiThread{
                    session=s
                    status=if(callbackType=="email_change")"ایمیل جدید با موفقیت تأیید شد." else if(s.emailVerified)"ایمیل تأیید شد و ورود انجام شد." else "ورود انجام شد؛ ایمیل هنوز تأیید نشده است."
                    loadAccount(s)
                }
            }catch(e:Exception){runOnUiThread{busy=false;status=e.message?:"ورود ناموفق بود"}}
        }
    }

    private fun refreshSession(){
        val old=session?:return
        busy=true
        worker.execute{
            try{
                val fresh=api.refresh(old);store.save(fresh)
                runOnUiThread{session=fresh;loadAccount(fresh)}
            }catch(_:Exception){
                store.clear();runOnUiThread{session=null;busy=false}
            }
        }
    }

    private fun loadAccount(s:IopoSession){
        worker.execute{
            try{
                val device=api.registerDevice(s,localDeviceId,(Build.MANUFACTURER+" "+Build.MODEL).trim().take(100))
                if(!device.optBoolean("allowed",false)){
                    rotateLocalDeviceId()
                    store.clear()
                    runOnUiThread{session=null;profileOk=false;busy=false;status="این دستگاه از حساب خارج شده است؛ دوباره وارد شو."}
                    return@execute
                }
                val deviceIsPrimary=device.optBoolean("is_primary",false)
                api.setPresence(s,true)
                val ok=api.hasProfile(s)
                val list=if(ok)api.chats(s)else emptyList()
                val prefs=if(ok)api.getSettings(s)else IopoSettings()
                val notices=if(ok)api.notifications(s)else emptyList()
                val phone=if(ok)api.privatePhone(s)else ""
                val loadedFolders=if(ok)api.folders(s)else emptyList()
                val loadedFolderMembers=if(ok)api.folderMemberships(s)else emptyMap()
                val invite=pendingGroupInvite
                val joinedGroupId=if(ok&&invite!=null)try{api.acceptGroupInvite(s,invite)}catch(_:Exception){null}else null
                val finalChats=if(ok&&invite!=null)api.chats(s)else list
                runOnUiThread{customFolders=loadedFolders;folderMemberships=loadedFolderMembers;pendingGroupInvite=if(invite!=null)null else pendingGroupInvite;activeDeviceIsPrimary=deviceIsPrimary;profilePhone=phone;profileOk=ok;chats=finalChats;appSettings=prefs;notificationItems=notices;busy=false;if(joinedGroupId!=null)finalChats.firstOrNull{it.id==joinedGroupId}?.let{openChat(it)};if(ok){startRealtime(null);startPresenceHeartbeat()};if(!ok)status="پروفایلت را تکمیل کن."}
            }catch(e:Exception){
                val message=e.message?:"خطا در دریافت اطلاعات"
                if(message.contains("قبلاً از حساب خارج شده است")){
                    store.clear()
                    runOnUiThread{session=null;profileOk=false;busy=false;status=message}
                }else runOnUiThread{busy=false;status=message}
            }
        }
    }

    private fun startAnonymousSession(){
        busy=true;status=""
        worker.execute{
            try{
                val fresh=api.signInAnonymously()
                rotateLocalDeviceId()
                store.save(fresh)
                runOnUiThread{session=fresh;loadAccount(fresh)}
            }catch(e:Exception){
                runOnUiThread{busy=false;status="ساخت حساب بدون ثبت‌نام ممکن نشد: "+(e.message?:"خطای ناشناخته")}
            }
        }
    }

    private fun sendLink(email:String){
        if(!email.contains("@")){status="ایمیل معتبر وارد کن.";return}
        busy=true;status=""
        worker.execute{
            try{api.sendMagicLink(email);runOnUiThread{busy=false;status="لینک ورود به ایمیلت ارسال شد. ایمیل را باز کن."}}
            catch(e:Exception){runOnUiThread{busy=false;status=e.message?:"ارسال لینک ناموفق بود"}}
        }
    }

    private fun saveProfile(name:String,user:String,phone:String,bio:String,avatarUri:Uri?){
        val s=session?:return
        if(name.trim().length !in 2..40||user.length !in 3..24||!user.matches(Regex("[A-Za-z0-9_@]+"))||bio.length>160){
            status="نام، نام کاربری ۳ تا ۲۴ حرفی (با امکان @) و بیوگرافی حداکثر ۱۶۰ نویسه را بررسی کن.";return
        }
        if(!phone.matches(Regex("^\\+[1-9][0-9]{7,14}$"))){status="شماره تلفن معتبر را با کد کشور وارد کن.";return}
        busy=true;status=""
        worker.execute{
            try{
                api.saveProfile(s,name,user,bio)
                api.updatePrivatePhone(s,phone.trim())
                if(avatarUri!=null){
                    val mime=contentResolver.getType(avatarUri)?: "image/jpeg"
                    val bytes=contentResolver.openInputStream(avatarUri)?.use{it.readBytes()}?:error("خواندن عکس ممکن نشد.")
                    api.uploadAvatar(s,"profile",mime,bytes)
                }
                val list=api.chats(s)
                val prefs=api.getSettings(s)
                val notices=api.notifications(s)
                runOnUiThread{
                    profileOk=true;chats=list;appSettings=prefs;notificationItems=notices;busy=false
                    status="پروفایل ذخیره شد.";startRealtime(null);startPresenceHeartbeat()
                }
            }
            catch(e:Exception){
                val detail=e.message.orEmpty()
                val duplicate=detail.contains("409")||detail.contains("duplicate key",true)||detail.contains("profiles_username_key",true)
                runOnUiThread{busy=false;status=if(duplicate)"USERNAME_TAKEN" else (detail.ifBlank{"ذخیره پروفایل ناموفق بود"})}
            }
        }
    }

    private fun startRealtime(chatId:String?){
        stopRealtime()
        val s=session?:return
        realtime=SupabaseRealtime(
            s,chatId,
            {
                val current=active?.id
                realtimeWorker.execute{
                    try{
                        val latestMessages=if(current!=null)api.messages(s,current) else null
                        if(current!=null && latestMessages!=null){
                            runOnUiThread{
                                if(active?.id==current){
                                    messages=latestMessages
                                }
                            }
                            if(appVisible && active?.type=="direct"){
                                api.markChatDelivered(s,current)
                                api.markChatRead(s,current)
                            }
                            autoDownloadAttachments(latestMessages,s)
                        }
                    }catch(_:Exception){}
                }
            },
            { signal -> runOnUiThread{handleCallSignal(signal)} },
            { line -> runOnUiThread{if(!callScreen)status=line else callStatus=line} },
            { refreshNotifications() }
        ).also{it.connect()}
    }

    private fun stopRealtime(){
        realtime?.close()
        realtime=null
    }

    private fun openChat(chat:IopoChat){
        active=chat;replyTarget=null;groupMemberItems=emptyList();activePeerBlocked=false;busy=true;messages=emptyList();status="در حال بارگذاری پیام‌ها…"
        startRealtime(chat.id)
        val s=session?:return
        worker.execute{
            try{
                val peer=if(chat.type=="direct")api.chatMemberIds(s,chat.id).firstOrNull{it!=s.userId} else null
                val blocked=peer?.let{api.isBlocked(s,it)}?:false
                if(blocked){
                    runOnUiThread{messages=emptyList();replyTarget=null;activePeerBlocked=true;busy=false;status="این کاربر را مسدود کرده‌ای؛ برای ادامه گفتگو از منو رفع مسدودی کن."}
                }else{
                    if(chat.type=="direct"){
                        api.markChatDelivered(s,chat.id)
                        api.markChatRead(s,chat.id)
                    }
                    val rows=api.messages(s,chat.id)
                    val members=if(chat.type=="group")api.groupMembers(s,chat.id) else emptyList()
                    val presence=peer?.let{api.presence(s,it)}
                    val reactions=api.reactionSummary(s,chat.id)
                    runOnUiThread{messages=rows;reactionSummaries=reactions;peerPresence=presence;groupMemberItems=members;replyTarget=null;activePeerBlocked=false;busy=false;status=""};autoDownloadAttachments(rows,s)
                }
            }catch(e:Exception){runOnUiThread{busy=false;status=e.message?:"دریافت پیام‌ها ناموفق بود"}}
        }
    }

    private fun rotateLocalDeviceId(){
        val fresh=java.util.UUID.randomUUID().toString()
        localDeviceId=fresh
        getSharedPreferences("iopo_device",MODE_PRIVATE).edit().putString("id",fresh).apply()
    }

    private fun startPresenceHeartbeat(){
        lifecycleHandler.removeCallbacks(heartbeatRunnable)
        lifecycleHandler.post(heartbeatRunnable)
    }
    private fun refreshPeerPresence(){
        val s=session?:return
        val chat=active?:return
        if(chat.type!="direct")return
        worker.execute{try{
            val peer=api.chatMemberIds(s,chat.id).firstOrNull{it!=s.userId}?:return@execute
            val value=api.presence(s,peer)
            runOnUiThread{if(active?.id==chat.id)peerPresence=value}
        }catch(_:Exception){}}
    }
    private fun loadDeviceSessions(){
        val s=session?:return
        busy=true
        worker.execute{try{val rows=api.deviceSessions(s);runOnUiThread{deviceSessions=rows;busy=false}}
            catch(e:Exception){runOnUiThread{busy=false;status=e.message?:"دریافت دستگاه‌ها ناموفق بود"}}}
    }
    private fun revokeDevice(targetId:String){
        val s=session?:return
        busy=true
        worker.execute{try{
            api.revokeDevice(s,localDeviceId,targetId)
            val rows=api.deviceSessions(s)
            runOnUiThread{deviceSessions=rows;busy=false;status="دستگاه از حساب خارج شد؛ با بررسی بعدی برنامه، نشست آن بسته می‌شود."}
        }catch(e:Exception){
            val raw=e.message.orEmpty()
            val message=when{
                raw.contains("wait_10_days",true)||raw.contains("۱۰ روز")->"این دستگاه باید ۱۰ روز از زمان ورودش بگذرد تا بتواند دستگاه‌های دیگر را خارج کند."
                raw.contains("primary_device_protected",true)||raw.contains("دستگاه اصلی")->"دستگاه اصلی حساب قابل خارج‌کردن نیست."
                raw.contains("current_device_not_active",true)||raw.contains("نشست این دستگاه")->"نشست این دستگاه فعال نیست؛ دوباره وارد حساب شو."
                raw.contains("target_device_not_found",true)||raw.contains("دستگاه موردنظر")->"دستگاه موردنظر دیگر فعال نیست."
                else->raw.ifBlank{"خروج دستگاه ناموفق بود"}
            }
            runOnUiThread{busy=false;status=message}
        }}
    }

    private fun sendMessage(text:String,silent:Boolean=false){
        val s=session?:return;val chat=active?:return
        if(text.isBlank())return
        busy=true
        worker.execute{
            val reply=replyTarget
            try{
                // The messages INSERT RLS policy checks membership and both block directions.
                // Avoid two extra REST round-trips before every direct message.
                val sent=api.send(s,chat.id,text.trim(),reply?.id,silent).copy(replyBody=reply?.body)
                runOnUiThread{if(active?.id==chat.id)messages=messages+sent;replyTarget=null;busy=false;status=if(silent)"پیام بی‌صدا ارسال شد." else ""}
            }
            catch(e:Exception){runOnUiThread{busy=false;status=e.message?:"ارسال پیام ناموفق بود"}}
        }
    }

    private fun editMessage(item:IopoMessage,newBody:String){
        val s=session?:return
        if(item.senderId!=s.userId||newBody.isBlank())return
        worker.execute{try{api.editMessage(s,item.id,newBody);val chat=active?:return@execute;val rows=api.messages(s,chat.id);runOnUiThread{messages=rows;status="پیام ویرایش شد."}}catch(e:Exception){runOnUiThread{status=e.message?:"ویرایش پیام ناموفق بود"}}}
    }
    private fun deleteMessage(item:IopoMessage){
        val s=session?:return
        if(item.senderId!=s.userId)return
        worker.execute{try{api.deleteMessage(s,item.id);val chat=active?:return@execute;val rows=api.messages(s,chat.id);runOnUiThread{messages=rows;status="پیام برای همه حذف شد."}}catch(e:Exception){runOnUiThread{status=e.message?:"حذف پیام ناموفق بود"}}}
    }
    private fun chooseReplyTarget(item:IopoMessage){replyTarget=if(item.id.isBlank())null else item}
    private fun forwardMessage(item:IopoMessage,target:IopoChat){
        val s=session?:return
        if(item.deleted)return
        worker.execute{try{
            when(item.type){
                "text" -> api.send(s,target.id,"↪ پیام هدایت‌شده:\n"+item.body)
                "image","video","audio","file" -> {
                    val path=item.attachmentPath?:error("مسیر پیوست پیدا نشد.")
                    val url=api.signedAttachmentUrl(s,path)
                    val bytes=java.net.URL(url).openStream().use{it.readBytes()}
                    val extension=when(item.type){"image"->"jpg";"video"->"mp4";"audio"->"m4a";else->"bin"}
                    api.sendAttachment(s,target.id,"forwarded.$extension",item.mimeType?: "application/octet-stream",bytes)
                }
                else -> error("هدایت این نوع پیام پشتیبانی نمی‌شود.")
            }
            val rows=if(active?.id==target.id)api.messages(s,target.id) else null
            runOnUiThread{if(rows!=null)messages=rows;status="پیام به «"+target.title+"» هدایت شد."}
        }catch(e:Exception){runOnUiThread{status=e.message?:"هدایت پیام ناموفق بود"}}}
    }
    private fun toggleVoiceRecording(){
        if(voiceRecording){
            finishVoiceRecording()
            return
        }
        if(ContextCompat.checkSelfPermission(this,Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            ActivityCompat.requestPermissions(this,arrayOf(Manifest.permission.RECORD_AUDIO),745)
            status="برای ضبط پیام صوتی، اجازه میکروفون را بده و دوباره دکمه را بزن."
            return
        }
        try{
            val file=File(cacheDir,"voice-${System.currentTimeMillis()}.m4a")
            val recorder=if(Build.VERSION.SDK_INT>=31)MediaRecorder(this) else MediaRecorder()
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setAudioEncodingBitRate(96000)
            recorder.setAudioSamplingRate(44100)
            recorder.setOutputFile(file.absolutePath)
            recorder.prepare()
            recorder.start()
            voiceRecorder=recorder
            voiceFile=file
            voiceRecording=true
            status="در حال ضبط پیام صوتی… برای پایان، دوباره دکمه میکروفون را بزن."
        }catch(e:Exception){
            voiceRecorder?.release()
            voiceRecorder=null
            voiceFile?.delete()
            voiceFile=null
            voiceRecording=false
            status=e.message?:"شروع ضبط صدا ناموفق بود."
        }
    }

    private fun cancelVoiceRecording(){
        val recorder=voiceRecorder
        val file=voiceFile
        try{recorder?.stop()}catch(_:Exception){}
        try{recorder?.release()}catch(_:Exception){}
        voiceRecorder=null
        voiceFile=null
        voiceRecording=false
        file?.delete()
        status="ضبط پیام صوتی لغو شد."
    }

    private fun finishVoiceRecording(){
        val recorder=voiceRecorder?:return
        val file=voiceFile
        try{
            recorder.stop()
            recorder.release()
            voiceRecorder=null
            voiceFile=null
            voiceRecording=false
            if(file==null||!file.exists()||file.length()==0L){status="صدایی ضبط نشد.";file?.delete();return}
            val s=session?:run{file.delete();return}
            val chat=active?:run{file.delete();return}
            busy=true
            status="در حال ارسال پیام صوتی…"
            worker.execute{
                try{
                    val bytes=file.readBytes()
                    api.sendAttachment(s,chat.id,"voice.m4a","audio/mp4",bytes)
                    val rows=api.messages(s,chat.id)
                    runOnUiThread{if(active?.id==chat.id){messages=rows};busy=false;status="پیام صوتی ارسال شد."}
                }catch(e:Exception){runOnUiThread{busy=false;status=e.message?:"ارسال پیام صوتی ناموفق بود"}}
                finally{file.delete()}
            }
        }catch(e:Exception){
            try{recorder.reset();recorder.release()}catch(_:Exception){}
            voiceRecorder=null;voiceFile?.delete();voiceFile=null;voiceRecording=false
            status="ضبط خیلی کوتاه بود یا پایان آن ناموفق شد."
        }
    }

    private fun loadGroupMembers(){
        val s=session?:return;val chat=active?:return
        if(chat.type!="group")return
        worker.execute{try{val rows=api.groupMembers(s,chat.id);runOnUiThread{groupMemberItems=rows}}catch(e:Exception){runOnUiThread{status=e.message?:"دریافت اعضای گروه ناموفق بود"}}}
    }

    private fun updateCurrentGroupDescription(description:String){
        val s=session?:return
        val chat=active?:return
        if(chat.type!="group")return
        busy=true
        worker.execute{try{
            api.updateGroupDescription(s,chat.id,description)
            runOnUiThread{active=chat.copy(description=description.trim());busy=false;status="معرفی گروه ذخیره شد."}
        }catch(e:Exception){runOnUiThread{busy=false;status=e.message?:"ذخیره معرفی گروه ناموفق بود"}}}
    }

    private fun setGroupMemberRole(userId:String,role:String){
        val s=session?:return;val chat=active?:return
        if(chat.type!="group"||userId==s.userId)return
        worker.execute{try{api.setGroupMemberRole(s,chat.id,userId,role);val rows=api.groupMembers(s,chat.id);runOnUiThread{groupMemberItems=rows;status="نقش عضو به‌روزرسانی شد."}}catch(e:Exception){runOnUiThread{status=e.message?:"تغییر نقش ناموفق بود"}}}
    }
    private fun removeGroupMember(userId:String){
        val s=session?:return;val chat=active?:return
        if(chat.type!="group"||userId==s.userId)return
        worker.execute{try{api.removeGroupMember(s,chat.id,userId);val rows=api.groupMembers(s,chat.id);runOnUiThread{groupMemberItems=rows;status="عضو از گروه حذف شد."}}catch(e:Exception){runOnUiThread{status=e.message?:"حذف عضو ناموفق بود"}}}
    }
    private fun addGroupMember(username:String){
        val s=session?:return;val chat=active?:return
        if(chat.type!="group")return
        worker.execute{try{api.addGroupMember(s,chat.id,username);val rows=api.groupMembers(s,chat.id);runOnUiThread{groupMemberItems=rows;status="عضو به گروه اضافه شد."}}catch(e:Exception){runOnUiThread{status=e.message?:"افزودن عضو ناموفق بود"}}}
    }

    private fun unblockCurrentPeer(){
        val s=session?:return;val chat=active?:return
        if(chat.type!="direct")return
        worker.execute{try{
            val peer=api.chatMemberIds(s,chat.id).firstOrNull{it!=s.userId}?:error("عضو گفتگو پیدا نشد.")
            api.unblockUser(s,peer)
            val rows=api.messages(s,chat.id)
            runOnUiThread{messages=rows;activePeerBlocked=false;status="مسدودی برداشته شد."}
        }catch(e:Exception){runOnUiThread{status=e.message?:"رفع مسدودی ناموفق بود"}}}
    }
    private fun blockCurrentPeer(){
        val s=session?:return;val chat=active?:return
        if(chat.type!="direct")return
        worker.execute{try{val peer=api.chatMemberIds(s,chat.id).firstOrNull{it!=s.userId}?:error("عضو گفتگو پیدا نشد.");api.blockUser(s,peer);runOnUiThread{status="کاربر مسدود شد.";active=null;startRealtime(null)}}catch(e:Exception){runOnUiThread{status=e.message?:"مسدودسازی ناموفق بود"}}}
    }

    private fun reportCurrentPeer(reason:String,details:String){
        val s=session?:return;val chat=active?:return
        if(chat.type!="direct")return
        worker.execute{try{val peer=api.chatMemberIds(s,chat.id).firstOrNull{it!=s.userId}?:error("عضو گفتگو پیدا نشد.");api.reportUser(s,peer,reason,details);runOnUiThread{status="گزارش ارسال شد؛ ممنون که اطلاع دادی."}}catch(e:Exception){runOnUiThread{status=e.message?:"ارسال گزارش ناموفق بود"}}}
    }

    private fun reactToMessage(item:IopoMessage,emoji:String){
        val s=session?:return
        val chat=active?:return
        worker.execute{try{
            api.setReaction(s,item.id,emoji)
            val summary=api.reactionSummary(s,chat.id)
            runOnUiThread{reactionSummaries=summary;status="واکنش ثبت شد."}
        }catch(e:Exception){runOnUiThread{status=e.message?:"ثبت واکنش ناموفق بود"}}}
    }

    private fun refreshReactionSummary(chatId:String){
        val s=session?:return
        worker.execute{try{val summary=api.reactionSummary(s,chatId);runOnUiThread{if(active?.id==chatId)reactionSummaries=summary}}catch(_:Exception){}}
    }

    private fun processGroupInvite(s:IopoSession,token:String){
        worker.execute{try{
            val chatId=api.acceptGroupInvite(s,token)
            val rows=api.chats(s)
            val group=rows.firstOrNull{it.id==chatId}
            runOnUiThread{
                pendingGroupInvite=null;chats=rows
                if(group!=null)openChat(group) else status="عضویت انجام شد؛ فهرست گفتگوها به‌روزرسانی شد."
            }
        }catch(e:Exception){runOnUiThread{pendingGroupInvite=null;status=e.message?:"پذیرش دعوت ناموفق بود"}}}
    }

    private fun createChatFolder(name:String){
        val s=session?:return
        if(name.trim().isEmpty())return
        worker.execute{try{
            api.createFolder(s,name)
            val folders=api.folders(s)
            runOnUiThread{customFolders=folders;status="پوشه ساخته شد."}
        }catch(e:Exception){runOnUiThread{status=e.message?:"ساخت پوشه ناموفق بود"}}}
    }

    private fun deleteChatFolder(folderId:String){
        val s=session?:return
        worker.execute{try{api.deleteFolder(s,folderId);val folders=api.folders(s);val members=api.folderMemberships(s);runOnUiThread{customFolders=folders;folderMemberships=members;status="پوشه حذف شد."}}catch(e:Exception){runOnUiThread{status=e.message?:"حذف پوشه ناموفق بود"}}}
    }

    private fun addChatToFolder(folderId:String,chatId:String){
        val s=session?:return
        worker.execute{try{
            api.addChatToFolder(s,folderId,chatId)
            val members=api.folderMemberships(s)
            runOnUiThread{folderMemberships=members;status="گفتگو به پوشه اضافه شد."}
        }catch(e:Exception){runOnUiThread{status=e.message?:"افزودن به پوشه ناموفق بود"}}}
    }

    private fun loadShowcase(){val s=session?:return;worker.execute{try{val rows=api.showcase(s);runOnUiThread{showcaseItems=rows}}catch(e:Exception){runOnUiThread{status=e.message?:"دریافت ویترین ناموفق بود"}}}}
    private fun publishShowcaseItem(type:String,body:String,uri:Uri?){
        val s=session?:return
        worker.execute{try{val media=uri?.let{u->val mime=contentResolver.getType(u)?: "image/jpeg";val bytes=contentResolver.openInputStream(u)?.use{it.readBytes()}?:error("خواندن تصویر ناموفق بود.");api.uploadShowcaseMedia(s,"showcase",mime,bytes)}
            api.publishShowcase(s,type,body,media);val rows=api.showcase(s);runOnUiThread{showcaseItems=rows;status="در ویترین منتشر شد."}
        }catch(e:Exception){runOnUiThread{status=e.message?:"انتشار ناموفق بود"}}}
    }
    private fun toggleShowcaseLike(post:IopoShowcasePost){val s=session?:return;worker.execute{try{api.toggleShowcaseLike(s,post.id,post.liked);val rows=api.showcase(s);runOnUiThread{showcaseItems=rows}}catch(e:Exception){runOnUiThread{status=e.message?:"ثبت پسند ناموفق بود"}}}}
    private fun toggleShowcaseSaved(post:IopoShowcasePost){val s=session?:return;worker.execute{try{api.toggleShowcaseSaved(s,post.id,post.saved);val rows=api.showcase(s);runOnUiThread{showcaseItems=rows}}catch(e:Exception){runOnUiThread{status=e.message?:"ذخیره پست ناموفق بود"}}}}
    private fun deleteShowcasePost(post:IopoShowcasePost){val s=session?:return;worker.execute{try{api.deleteShowcaseItem(s,post.id);val rows=api.showcase(s);runOnUiThread{showcaseItems=rows;status="پست حذف شد."}}catch(e:Exception){runOnUiThread{status=e.message?:"حذف پست ناموفق بود"}}}}
    private fun openShowcaseComments(post:IopoShowcasePost){val s=session?:return;selectedShowcasePost=post.id;worker.execute{try{val rows=api.showcaseComments(s,post.id);runOnUiThread{showcaseComments=rows}}catch(e:Exception){runOnUiThread{status=e.message?:"دریافت دیدگاه‌ها ناموفق بود"}}}}
    private fun addShowcaseComment(body:String,replyToId:String?){val s=session?:return;val id=selectedShowcasePost?:return;worker.execute{try{api.addShowcaseComment(s,id,body,replyToId);val cs=api.showcaseComments(s,id);val ps=api.showcase(s);runOnUiThread{showcaseComments=cs;showcaseItems=ps;status="دیدگاه ثبت شد."}}catch(e:Exception){runOnUiThread{status=e.message?:"ثبت دیدگاه ناموفق بود"}}}}


    private fun scheduleCurrentMessage(body:String,sendAt:String,silent:Boolean){
        val s=session?:return;val chat=active?:return
        worker.execute{try{
            api.scheduleMessage(s,chat.id,body,sendAt,silent)
            runOnUiThread{status="پیام برای زمان تعیین‌شده ثبت شد."}
        }catch(e:Exception){runOnUiThread{status=e.message?:"زمان‌بندی پیام ناموفق بود"}}}
    }

    private fun createCurrentGroupInvite(){
        val s=session?:return;val chat=active?:return
        if(chat.type!="group")return
        worker.execute{try{
            val link=api.createGroupInvite(s,chat.id)
            runOnUiThread{status="لینک دعوت گروه:\n$link"}
        }catch(e:Exception){runOnUiThread{status=e.message?:"ساخت لینک دعوت ناموفق بود"}}}
    }

    private fun openProfile(){
        val s=session?:return;busy=true
        worker.execute{try{val p=api.profile(s);runOnUiThread{profileName=p.first;profileAvatar=p.second;profileScreen=true;menuScreen=false;busy=false}}catch(e:Exception){runOnUiThread{busy=false;status=e.message?:"دریافت پروفایل ناموفق بود"}}}
    }

    private fun saveProfileName(name:String){
        val s=session?:return;busy=true
        worker.execute{try{api.updateProfile(s,name);runOnUiThread{profileName=name.trim();busy=false;status="پروفایل ذخیره شد."}}catch(e:Exception){runOnUiThread{busy=false;status=e.message?:"ذخیره پروفایل ناموفق بود"}}}
    }

    private fun uploadAvatarFromUri(uri:Uri){
        val s=session?:return;busy=true
        worker.execute{try{
            val mime=contentResolver.getType(uri)?: "image/jpeg"
            val bytes=contentResolver.openInputStream(uri)?.use{it.readBytes()}?:error("خواندن تصویر ناموفق بود.")
            val url=api.uploadAvatar(s,"avatar",mime,bytes)
            runOnUiThread{profileAvatar=url;busy=false;status="عکس پروفایل به‌روزرسانی شد."}
        }catch(e:Exception){runOnUiThread{busy=false;status=e.message?:"بارگذاری عکس ناموفق بود"}}}
    }
    private fun newGroup(title:String,avatarUri:Uri?){
        val s=session?:return
        if(title.isBlank())return
        busy=true
        worker.execute{
            try{
                val group=api.createGroup(s,title)
                avatarUri?.let{uri->
                    val mime=contentResolver.getType(uri)?: "image/jpeg"
                    val bytes=contentResolver.openInputStream(uri)?.use{it.readBytes()}?:error("خواندن عکس گروه ناموفق بود.")
                    api.uploadGroupAvatar(s,group.id,"group-avatar",mime,bytes)
                }
                val list=api.chats(s)
                runOnUiThread{chats=list;busy=false;openChat(group)}
            }catch(e:Exception){runOnUiThread{busy=false;status=groupActionError(e,"ساخت گروه ناموفق بود")}}
        }
    }

    private fun groupActionError(error:Exception,fallback:String):String{
        val raw=error.message.orEmpty()
        return if(raw.contains("GROUP_MEMBERSHIP_LIMIT",true)||raw.contains("حداکثر می‌تواند عضو ۱۵۰ گروه",true))
            "حداکثر می‌توانی عضو ۱۵۰ گروه باشی؛ برای عضویت جدید، اول از یک گروه خارج شو."
        else raw.ifBlank{fallback}
    }



    private fun searchPublicGroups(query:String){
        val s=session?:return
        val videoMode=query.startsWith("video:")
        val term=if(videoMode)query.removePrefix("video:").trim() else query.trim()
        if(term.isBlank()){publicGroupResults=emptyList();return}
        busy=true
        status=if(videoMode)"در حال جست‌وجوی ویدیوها…" else "در حال جست‌وجوی افراد و گروه‌ها…"
        worker.execute{try{
            val rows=if(videoMode)api.searchVideos(s,chats,term) else api.searchDirectory(s,term)
            runOnUiThread{
                publicGroupResults=rows;busy=false
                status=when{
                    rows.isEmpty()&&videoMode->"ویدیویی پیدا نشد."
                    rows.isEmpty()->"فرد یا گروهی با این شناسه پیدا نشد."
                    videoMode->"${rows.size} ویدیو پیدا شد."
                    else->"${rows.size} نتیجه پیدا شد."
                }
            }
        }catch(e:Exception){runOnUiThread{busy=false;status=e.message?:"جست‌وجو ناموفق بود"}}}
    }

    private fun loadPublicDirectory(){
        val s=session?:return
        groupsScreen=true
        busy=true
        worker.execute{try{
            val rows=api.publicGroups(s)
            runOnUiThread{publicDirectory=rows;busy=false;status=""}
        }catch(e:Exception){runOnUiThread{busy=false;status=e.message?:"دریافت فهرست گروه‌ها ناموفق بود"}}}
    }

    private fun joinDirectoryGroup(group:IopoPublicGroup){
        val s=session?:return
        if(group.isMember){val chat=IopoChat(group.id,group.title,"group");groupsScreen=false;openChat(chat);return}
        busy=true
        worker.execute{try{
            api.joinPublicGroup(s,group.id)
            val list=api.chats(s)
            val directory=api.publicGroups(s)
            runOnUiThread{chats=list;publicDirectory=directory;busy=false;groupsScreen=false;openChat(IopoChat(group.id,group.title,"group"))}
        }catch(e:Exception){runOnUiThread{busy=false;status=groupActionError(e,"عضویت در گروه ناموفق بود")}}}
    }

    private fun joinPublicGroup(group:IopoChat){
        val s=session?:return
        busy=true
        worker.execute{try{
            api.joinPublicGroup(s,group.id)
            val list=api.chats(s)
            runOnUiThread{chats=list;publicGroupResults=publicGroupResults.filterNot{it.id==group.id};busy=false;openChat(group)}
        }catch(e:Exception){runOnUiThread{busy=false;status=groupActionError(e,"عضویت در گروه ناموفق بود")}}}
    }

    private fun newDirect(username:String){
        val s=session?:return
        if(username.isBlank())return
        busy=true
        worker.execute{
            try{
                val chat=api.createDirectChat(s,username)
                val list=api.chats(s)
                runOnUiThread{chats=list;busy=false;openChat(chat)}
            }catch(e:Exception){runOnUiThread{busy=false;status=e.message?:"ساخت گفتگوی خصوصی ناموفق بود"}}
        }
    }


    private fun updatePhone(next:String){
        val s=session?:return
        if(!next.matches(Regex("^\\+[1-9][0-9]{7,14}$"))){status="شماره را با کد کشور وارد کن؛ مثل +4915123456789.";return}
        if(next==profilePhone){status="شماره جدید با شماره فعلی یکسان است.";return}
        busy=true
        worker.execute{
            try{
                api.updatePrivatePhone(s,next)
                runOnUiThread{profilePhone=next;busy=false;status="شماره تلفن ذخیره شد. پیامک ارسال نشد؛ شماره جدید تأیید مالکیت نشده است."}
            }catch(e:Exception){runOnUiThread{busy=false;status=e.message?:"تغییر شماره ناموفق بود"}}
        }
    }

    private fun updateEmail(next:String){
        val s=session?:return
        if(!next.matches(Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"))){status="ایمیل معتبر وارد کن.";return}
        if(next.equals(s.email.orEmpty(),ignoreCase=true)){status="این ایمیل همین حالا روی حساب ثبت شده است.";return}
        busy=true
        worker.execute{try{
            api.updateEmail(s,next)
            val updated=s.copy(pendingEmail=next.trim())
            store.save(updated)
            runOnUiThread{session=updated;busy=false;status="لینک تأیید برای تغییر ایمیل ارسال شد. ایمیل قبلی تا زمان تأیید همچنان فعال می‌ماند."}
        }catch(e:Exception){runOnUiThread{busy=false;status=e.message?:"درخواست تغییر ایمیل ناموفق بود"}}}
    }

    private fun resendEmailVerification(){
        val s=session?:return
        if(s.emailVerified){status="ایمیل حسابت از قبل تأیید شده است.";return}
        val currentEmail=s.email?:run{status="ایمیلی برای تأیید پیدا نشد.";return}
        busy=true
        worker.execute{try{
            api.resendEmailVerification(s,currentEmail)
            runOnUiThread{busy=false;status="لینک تأیید دوباره به $currentEmail ارسال شد. پوشه هرزنامه را هم بررسی کن."}
        }catch(e:Exception){runOnUiThread{busy=false;status=e.message?:"ارسال دوباره لینک تأیید ناموفق بود"}}}
    }

    private fun revokeOtherSessions(){
        val s=session?:return
        busy=true
        worker.execute{try{api.revokeOtherSessions(s);runOnUiThread{busy=false;status="درخواست خروج از نشست‌های دیگر ارسال شد. توکن‌های دسترسی ممکن است تا پایان اعتبارشان کار کنند."}}catch(e:Exception){runOnUiThread{busy=false;status=e.message?:"بستن نشست‌های دیگر ناموفق بود"}}}
    }

    private fun updateSettings(next:IopoSettings){
        val s=session?:return
        appSettings=next
        busy=true
        worker.execute{
            try{api.saveSettings(s,next);runOnUiThread{busy=false;status="تنظیمات ذخیره شد."}}
            catch(e:Exception){runOnUiThread{busy=false;status=e.message?:"ذخیره تنظیمات ناموفق بود"}}
        }
    }


    private fun refreshNotifications(){
        val s=session?:return
        worker.execute{
            try{
                val latest=api.notifications(s)
                runOnUiThread{notificationItems=latest}
            }catch(_:Exception){}
        }
    }

    private fun loadNotifications(){
        val s=session?:return
        worker.execute{
            try{val list=api.notifications(s);runOnUiThread{notificationItems=list;menuScreen=false;notificationsScreen=true}}
            catch(e:Exception){runOnUiThread{status=e.message?:"دریافت اعلان‌ها ناموفق بود"}}
        }
    }

    private fun openNotification(n:IopoNotification){
        val s=session?:return
        worker.execute{
            try{
                api.markNotificationRead(s,n.id)
                val latest=api.notifications(s)
                val refreshed=api.chats(s)
                runOnUiThread{
                    notificationItems=latest;chats=refreshed;notificationsScreen=false
                    n.chatId?.let{id->chats.firstOrNull{it.id==id}?.let{openChat(it)}}
                }
            }catch(e:Exception){runOnUiThread{status=e.message?:"بازکردن اعلان ناموفق بود"}}
        }
    }

    private fun uploadPickedAttachment(uri:Uri,caption:String=""){
        val s=session?:return
        val chat=active?:return
        busy=true
        status="در حال آماده‌سازی و ارسال فایل…"
        worker.execute{
            try{
                val mime=contentResolver.getType(uri)?: "application/octet-stream"
                val name=contentResolver.query(uri,null,null,null,null)?.use{cur->
                    val ix=cur.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if(ix>=0 && cur.moveToFirst())cur.getString(ix) else "file"
                }?: "file"
                val input=contentResolver.openInputStream(uri)?:error("خواندن فایل ممکن نشد.")
                val output=ByteArrayOutputStream()
                input.use{stream->
                    val buffer=ByteArray(8192)
                    var total=0
                    while(true){
                        val count=stream.read(buffer)
                        if(count<0)break
                        total+=count
                        if(total>20*1024*1024)error("حداکثر حجم فایل ۲۰ مگابایت است.")
                        output.write(buffer,0,count)
                    }
                }
                api.sendAttachment(s,chat.id,name,mime,output.toByteArray(),caption)
                val rows=api.messages(s,chat.id)
                runOnUiThread{if(active?.id==chat.id)messages=rows;busy=false;status="فایل ارسال شد."}
            }catch(e:Exception){runOnUiThread{busy=false;status=e.message?:"ارسال فایل ناموفق بود"}}
        }
    }

    private fun openLocationMessage(item:IopoMessage){
        val shareId=item.body.removePrefix("share:")
        if(shareId==item.body)return
        val s=session?:return
        worker.execute{
            try{
                val location=api.sharedLocation(s,shareId)
                val uri=Uri.parse("https://www.google.com/maps/search/?api=1&query=${location.first},${location.second}")
                runOnUiThread{
                    try{startActivity(Intent(Intent.ACTION_VIEW,uri))}
                    catch(_:Exception){status="نقشه در دسترس نیست."}
                }
            }catch(e:Exception){runOnUiThread{status=e.message?:"این موقعیت دیگر در دسترس نیست."}}
        }
    }

    private fun downloadAttachment(item:IopoMessage){
        val s=session?:return
        val path=item.attachmentPath?:return
        busy=true
        worker.execute{
            try{
                val url=api.signedAttachmentUrl(s,path)
                val safeName=item.body.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"),"_").take(100).ifBlank{"iopo-file"}
                File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),"vlachat").mkdirs()
                val request=DownloadManager.Request(Uri.parse(url))
                    .setTitle(safeName).setDescription("دانلود از گفتگوی vlachat")
                    .setMimeType(item.mimeType?: "application/octet-stream")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,"vlachat/$safeName")
                    .setAllowedOverMetered(true).setAllowedOverRoaming(false)
                (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
                runOnUiThread{busy=false;status="دانلود شروع شد؛ فایل در پوشه Downloads/vlachat ذخیره می‌شود."}
            }catch(e:Exception){runOnUiThread{busy=false;status=e.message?:"شروع دانلود ناموفق بود"}}
        }
    }

    private fun autoDownloadAttachments(rows:List<IopoMessage>,s:IopoSession){
        if(!appSettings.autoDownload)return
        val prefs=getSharedPreferences("iopo_downloads",MODE_PRIVATE)
        rows.filter{it.attachmentPath!=null && !it.deleted && it.senderId!=s.userId}.forEach{item->
            val path=item.attachmentPath?:return@forEach
            if(prefs.getBoolean(path,false))return@forEach
            try{
                val url=api.signedAttachmentUrl(s,path)
                val name=item.body.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"),"_").take(100).ifBlank{"iopo-file"}
                File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),"vlachat").mkdirs()
                val request=DownloadManager.Request(Uri.parse(url))
                    .setTitle(name).setDescription("دانلود خودکار از vlachat")
                    .setMimeType(item.mimeType?: "application/octet-stream")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,"vlachat/$name")
                    .setAllowedOverMetered(true).setAllowedOverRoaming(false)
                (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
                prefs.edit().putBoolean(path,true).apply()
            }catch(_:Exception){}
        }
    }

    private fun clearAppCache(){
        try{
            cacheDir.listFiles()?.forEach{it.deleteRecursively()}
            externalCacheDir?.listFiles()?.forEach{it.deleteRecursively()}
            status="حافظه موقت vlachat پاک شد؛ فایل‌های دانلودشده در Downloads باقی می‌مانند."
        }catch(e:Exception){status=e.message?:"پاک‌کردن حافظه موقت ناموفق بود"}
    }

    private fun resolveAttachmentUrl(item:IopoMessage,callback:(String?)->Unit){
        val current=session
        val path=item.attachmentPath
        if(current==null||path.isNullOrBlank()){callback(null);return}
        worker.execute{
            val result=try{api.signedAttachmentUrl(current,path)}catch(_:Exception){null}
            runOnUiThread{callback(result)}
        }
    }

    private fun openAttachment(item:IopoMessage){
        val s=session?:return
        val path=item.attachmentPath?:return
        worker.execute{
            try{
                val url=api.signedAttachmentUrl(s,path)
                runOnUiThread{
                    if(item.type in listOf("image","video","audio")){
                        mediaPreviewUrl=url
                        mediaPreviewMime=item.mimeType?:when(item.type){"image"->"image/*";"video"->"video/*";else->"audio/*"}
                        mediaPreviewTitle=item.body.ifBlank{"رسانه"}
                    }else{
                        val intent=Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(url),item.mimeType?: "*/*")
                        try{startActivity(Intent.createChooser(intent,"بازکردن فایل"))}
                        catch(_:Exception){status="برنامه‌ای برای بازکردن این فایل پیدا نشد."}
                    }
                }
            }catch(e:Exception){runOnUiThread{status=e.message?:"بازکردن فایل ناموفق بود"}}
        }
    }

    private fun shareLocation(){
        val fine=ContextCompat.checkSelfPermission(this,Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
        val coarse=ContextCompat.checkSelfPermission(this,Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED
        if(!fine&&!coarse){
            pendingLocationPermission=true
            ActivityCompat.requestPermissions(this,arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION),743)
            return
        }
        fetchAndShareLocation()
    }

    private fun fetchAndShareLocation(){
        val manager=getSystemService(LOCATION_SERVICE) as LocationManager
        val providers=listOf(LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER,LocationManager.PASSIVE_PROVIDER)
        val loc=providers.mapNotNull{provider->
            try{if(manager.isProviderEnabled(provider))manager.getLastKnownLocation(provider)else null}catch(_:SecurityException){null}catch(_:Exception){null}
        }.maxByOrNull{it.time}
        if(loc!=null){sendLocationToChat(loc);return}
        try{
            val provider=if(manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER))LocationManager.NETWORK_PROVIDER else LocationManager.GPS_PROVIDER
            manager.requestSingleUpdate(provider,object:LocationListener{
                override fun onLocationChanged(location:Location){sendLocationToChat(location)}
                @Deprecated("Deprecated in Android")
                override fun onStatusChanged(provider:String?,status:Int,extras:android.os.Bundle?){}
                override fun onProviderEnabled(provider:String){}
                override fun onProviderDisabled(provider:String){}
            },Looper.getMainLooper())
            status="در حال دریافت موقعیت…"
        }catch(e:Exception){status="موقعیت در دسترس نیست؛ مکان‌یابی را روشن کن."}
    }

    private fun sendLocationToChat(location:Location){
        val s=session?:return
        val chat=active?:return
        worker.execute{
            try{
                api.sendLocation(s,chat.id,location.latitude,location.longitude,location.accuracy)
                val rows=api.messages(s,chat.id)
                runOnUiThread{if(active?.id==chat.id)messages=rows;status="موقعیت برای این گفتگو فرستاده شد."}
            }catch(e:Exception){runOnUiThread{status=e.message?:"ارسال موقعیت ناموفق بود"}}
        }
    }

    private fun startAudioCall(){ requestCallPermissions(false,false) }
    private fun startVideoCall(){ requestCallPermissions(true,false) }

    private fun requestCallPermissions(video:Boolean,incoming:Boolean){
        val required=mutableListOf(Manifest.permission.RECORD_AUDIO)
        if(video) required.add(Manifest.permission.CAMERA)
        val missing=required.filter{ContextCompat.checkSelfPermission(this,it)!=PackageManager.PERMISSION_GRANTED}
        if(missing.isEmpty()){
            if(incoming) acceptIncomingCallNow() else beginOutgoingCall(video)
            return
        }
        pendingPermissionVideo=video
        pendingPermissionIncoming=incoming
        ActivityCompat.requestPermissions(this,missing.toTypedArray(),742)
    }

    override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<String>,grantResults:IntArray){
        super.onRequestPermissionsResult(requestCode,permissions,grantResults)
        if(requestCode==743){
            if(grantResults.any{it==PackageManager.PERMISSION_GRANTED})fetchAndShareLocation()
            else status="برای ارسال موقعیت باید اجازهٔ مکان بدهی."
            pendingLocationPermission=false
        }
        if(requestCode==742){
            if(grantResults.isNotEmpty() && grantResults.all{it==PackageManager.PERMISSION_GRANTED}){
                if(pendingPermissionIncoming) acceptIncomingCallNow() else beginOutgoingCall(pendingPermissionVideo)
            }else{
                status="برای تماس، اجازهٔ میکروفون و در تماس تصویری دوربین لازم است."
                callStatus=status
            }
            pendingPermissionIncoming=false
        }
    }

    private var pendingPermissionIncoming=false

    private fun beginOutgoingCall(video:Boolean){
        val s=session?:return
        val chat=active?:return
        busy=true
        worker.execute{
            try{
                if(chat.type!="direct") error("تماس فقط در گفتگوی خصوصی دونفره فعال است.")
                val peers=api.chatMemberIds(s,chat.id).filter{it!=s.userId}
                if(peers.size!=1) error("تماس فقط بین دو نفر قابل استفاده است.")
                val peerId=peers.first()
                val callId=api.createCall(s,chat.id,if(video)"video" else "audio")
                runOnUiThread{
                    busy=false
                    activeCallId=callId
                    activePeerId=peerId
                    activeCallChatId=chat.id
                    activeCallType=if(video)"video" else "audio"
                    activeCallIsCaller=true
                    callScreen=true
                    lifecycleHandler.removeCallbacks(callTimeoutRunnable);lifecycleHandler.postDelayed(callTimeoutRunnable,45_000)
                    speakerEnabled=true
                    micEnabled=true
                    cameraEnabled=true
                    try{
                        createCallManager(video)
                        callManager?.createOffer(
                            {_,sdp->sendCallSignal("offer",JSONObject().put("sdp",sdp).put("media_type",activeCallType))},
                            {error->runOnUiThread{callStatus="ساخت تماس ناموفق بود: "+error}}
                        )
                        callStatus="در حال تماس با عضو گفتگو…"
                    }catch(e:Exception){
                        endCall(false)
                        status=e.message?:"راه‌اندازی تماس ناموفق بود"
                    }
                }
            }catch(e:Exception){runOnUiThread{busy=false;status=e.message?:"شروع تماس ناموفق بود"}}
        }
    }

    private fun createCallManager(video:Boolean){
        callManager?.close()
        callManager=WebRtcCallManager(
            this,video,
            {candidate->sendCallSignal("ice",candidate)},
            {track->runOnUiThread{if(track!=null)callStatus="ویدیوی طرف مقابل وصل شد."}},
            {state->runOnUiThread{callStatus=state;if(state=="تماس وصل شد")lifecycleHandler.removeCallbacks(callTimeoutRunnable)}}
        )
    }

    private fun sendCallSignal(type:String,payload:JSONObject=JSONObject()){
        val s=session?:return
        val callId=activeCallId?:return
        val chatId=activeCallChatId?:return
        val peerId=activePeerId?:return
        worker.execute{
            try{api.sendCallSignal(s,callId,chatId,peerId,type,payload)}
            catch(e:Exception){runOnUiThread{callStatus=e.message?:"ارسال سیگنال تماس ناموفق بود"}}
        }
    }

    private fun handleCallSignal(row:JSONObject){
        val type=row.optString("signal_type")
        val callId=row.optString("call_id")
        val payload=row.optJSONObject("payload")?:JSONObject()
        when(type){
            "offer"->{
                val s=session
                val chatId=row.optString("chat_id")
                val sender=row.optString("sender_id")
                if(!appSettings.allowCalls || !appSettings.notifyCalls || activeCallId!=null || incomingCall!=null || s==null){
                    if(s!=null)worker.execute{try{api.sendCallSignal(s,callId,chatId,sender,"reject")}catch(_:Exception){}}
                }else{
                    // Incoming calls are accepted only from a real two-member direct chat.
                    worker.execute{
                        val valid=try{
                            val members=api.chatMemberIds(s,chatId).toSet()
                            val direct=api.chats(s).any{it.id==chatId && it.type=="direct"}
                            direct && members.size==2 && s.userId in members && sender in members && sender!=s.userId
                        }catch(_:Exception){false}
                        runOnUiThread{
                            if(valid && activeCallId==null && incomingCall==null && appSettings.allowCalls) incomingCall=row
                            else worker.execute{try{api.sendCallSignal(s,callId,chatId,sender,"reject")}catch(_:Exception){}}
                        }
                    }
                }
            }
            "answer"->if(callId==activeCallId)callManager?.applyAnswer(payload.optString("sdp")){error->runOnUiThread{callStatus=error}}
            "ice"->{
                if(callManager!=null && callId==activeCallId) callManager?.addRemoteIce(payload)
                else if(activeCallId==null) pendingIce.add(callId to payload)
            }
            "accept"->if(callId==activeCallId){lifecycleHandler.removeCallbacks(callTimeoutRunnable);callStatus="تماس پذیرفته شد؛ در حال اتصال…"}
            "reject"->if(callId==activeCallId){callStatus="تماس رد شد.";endCall(false)}
            "end"->if(callId==activeCallId){callStatus="تماس پایان یافت.";endCall(false)}
        }
    }

    private fun acceptIncomingCall(){
        val invite=incomingCall?:return
        val video=invite.optJSONObject("payload")?.optString("media_type")=="video"
        requestCallPermissions(video,true)
    }

    private fun acceptIncomingCallNow(){
        val invite=incomingCall?:return
        val payload=invite.optJSONObject("payload")?:JSONObject()
        activeCallId=invite.optString("call_id")
        activePeerId=invite.optString("sender_id")
        activeCallChatId=invite.optString("chat_id")
        activeCallType=if(payload.optString("media_type")=="video")"video" else "audio"
        activeCallIsCaller=false
        incomingCall=null
        callScreen=true
        lifecycleHandler.removeCallbacks(callTimeoutRunnable)
        speakerEnabled=true
        micEnabled=true
        cameraEnabled=true
        val video=activeCallType=="video"
        try{
            createCallManager(video)
            sendCallSignal("accept")
            callManager?.acceptOffer(
                payload.optString("sdp"),
                {_,sdp->sendCallSignal("answer",JSONObject().put("sdp",sdp))},
                {error->runOnUiThread{callStatus="پاسخ به تماس ناموفق بود: "+error}}
            )
            pendingIce.filter{it.first==activeCallId}.forEach{callManager?.addRemoteIce(it.second)}
            pendingIce.removeAll{it.first==activeCallId}
            callStatus="در حال اتصال تماس…"
        }catch(e:Exception){endCall(false);callStatus=e.message?:"راه‌اندازی تماس ناموفق بود"}
    }

    private fun rejectIncomingCall(){
        val invite=incomingCall?:return
        val s=session
        if(s!=null)worker.execute{
            try{api.sendCallSignal(s,invite.optString("call_id"),invite.optString("chat_id"),invite.optString("sender_id"),"reject")}
            catch(_:Exception){}
        }
        incomingCall=null
    }

    private fun endCall(sendRemote:Boolean){
        lifecycleHandler.removeCallbacks(callTimeoutRunnable)
        val s=session
        val callId=activeCallId
        if(sendRemote && s!=null && callId!=null)sendCallSignal("end")
        if(activeCallIsCaller && s!=null && callId!=null)worker.execute{try{api.finishCall(s,callId)}catch(_:Exception){}}
        callManager?.close()
        callManager=null
        activeCallId=null
        activePeerId=null
        activeCallChatId=null
        callScreen=false
        activeCallIsCaller=false
        pendingIce.clear()
        incomingCall=null
    }

    private fun logout(){
        appVisible=false
        lifecycleHandler.removeCallbacks(heartbeatRunnable)
        session?.let{old->worker.execute{
            try{api.setPresence(old,false)}catch(_:Exception){}
            try{api.logoutDevice(old,localDeviceId)}catch(_:Exception){}
        }}
        menuScreen=false
        stopRealtime()
        endCall(false)
        store.clear();session=null;profileOk=false;active=null;chats=emptyList();messages=emptyList()
        status="از حساب خارج شدی."
    }

    override fun onStop(){
        appVisible=false
        lifecycleHandler.removeCallbacks(heartbeatRunnable)
        session?.let{old->worker.execute{try{api.setPresence(old,false)}catch(_:Exception){}}}
        if(appSettings.batterySaver) stopRealtime()
        super.onStop()
    }

    override fun onStart(){
        super.onStart()
        appVisible=true
        if(session!=null && profileOk && !isFinishing){
            worker.execute{
                try{
                    val current=session?:return@execute
                    val allowed=api.touchDevice(current,localDeviceId)
                    if(!allowed){
                        rotateLocalDeviceId()
                        runOnUiThread{status="این دستگاه از نشست‌های فعال خارج شده است.";logout()}
                    }else{
                        api.setPresence(current,true)
                        runOnUiThread{startPresenceHeartbeat()}
                    }
                }catch(_:Exception){}
            }
            if(appSettings.batterySaver && !callScreen)startRealtime(active?.id)
        }
    }

}

@Composable
private fun LoginView(status:String,busy:Boolean,onSend:(String)->Unit){
    var email by remember{mutableStateOf("")}
    Column(Modifier.fillMaxSize().padding(24.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
        Text("vlachat",color=Purple,fontWeight=FontWeight.Bold,fontSize=18.sp)
        Text("به vlachat خوش آمدی",fontSize=25.sp,fontWeight=FontWeight.Bold)
        Text("برای ورود و تأیید ایمیل، لینک یک‌بارمصرف به ایمیلت می‌فرستیم.",color=Color.Gray)
        Spacer(Modifier.height(22.dp))
        OutlinedTextField(email,{email=it},Modifier.fillMaxWidth(),label={Text("ایمیل")},singleLine=true)
        Spacer(Modifier.height(10.dp))
        Button(onClick={onSend(email)},enabled=!busy,modifier=Modifier.fillMaxWidth()){
            Text(if(busy)"در حال ارسال..." else "ارسال لینک ورود")
        }
        StatusLine(status)
    }
}

@Composable
private fun EmailVerificationView(email:String,status:String,busy:Boolean,onResend:()->Unit,onLogout:()->Unit){
    Column(Modifier.fillMaxSize().padding(24.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
        Text("vlachat",color=Purple,fontWeight=FontWeight.Bold,fontSize=20.sp)
        Spacer(Modifier.height(18.dp))
        Text("تأیید ایمیل",fontSize=25.sp,fontWeight=FontWeight.Bold)
        Text("برای ادامه استفاده از vlachat باید ایمیلت تأیید شود.",color=Color.Gray)
        Spacer(Modifier.height(12.dp))
        Text(email,fontWeight=FontWeight.SemiBold,color=Purple)
        Spacer(Modifier.height(16.dp))
        Button(onClick=onResend,enabled=!busy,modifier=Modifier.fillMaxWidth()){
            Text(if(busy)"در حال ارسال…" else "ارسال دوباره لینک تأیید")
        }
        Text("صندوق ورودی و پوشه هرزنامه را بررسی کن. بعد از زدن لینک، به برنامه برمی‌گردی.",fontSize=12.sp,color=Color.Gray)
        StatusLine(status)
        Spacer(Modifier.height(8.dp))
        TextButton(onClick=onLogout){Text("خروج از حساب")}
    }
}

private data class PhoneCountry(val name:String,val flag:String,val dialCode:String)

private val phoneCountries=listOf(
    PhoneCountry("ایران","🇮🇷","+98"),
    PhoneCountry("آلمان","🇩🇪","+49"),
    PhoneCountry("آذربایجان","🇦🇿","+994"),
    PhoneCountry("ترکیه","🇹🇷","+90"),
    PhoneCountry("افغانستان","🇦🇫","+93"),
    PhoneCountry("امارات","🇦🇪","+971"),
    PhoneCountry("عراق","🇮🇶","+964"),
    PhoneCountry("بریتانیا","🇬🇧","+44"),
    PhoneCountry("آمریکا / کانادا","🇺🇸","+1"),
    PhoneCountry("فرانسه","🇫🇷","+33"),
    PhoneCountry("هلند","🇳🇱","+31"),
    PhoneCountry("سوئد","🇸🇪","+46"),
    PhoneCountry("روسیه","🇷🇺","+7"),
    PhoneCountry("هند","🇮🇳","+91"),
    PhoneCountry("پاکستان","🇵🇰","+92")
)

private fun toE164(countryCode:String,nationalNumber:String):String{
    val digits=nationalNumber.filter{it.isDigit()}.trimStart('0')
    return countryCode+digits
}

@Composable
private fun PhoneNumberInput(
    nationalNumber:String,
    onNationalNumberChange:(String)->Unit,
    countryCode:String,
    onCountryCodeChange:(String)->Unit,
    modifier:Modifier=Modifier
){
    var expanded by remember{mutableStateOf(false)}
    val selected=phoneCountries.firstOrNull{it.dialCode==countryCode}?:phoneCountries.first()
    Column(modifier){
        Text("شماره تلفن",fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
            Box{
                OutlinedButton(onClick={expanded=true},modifier=Modifier.height(56.dp)){
                    Text(selected.flag+" "+selected.dialCode,fontWeight=FontWeight.SemiBold)
                    Text(" ▾")
                }
                DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}){
                    phoneCountries.forEach{country->
                        DropdownMenuItem(
                            text={Text(country.flag+"  "+country.name+"  "+country.dialCode)},
                            onClick={onCountryCodeChange(country.dialCode);expanded=false}
                        )
                    }
                }
            }
            OutlinedTextField(
                value=nationalNumber,
                onValueChange={value->onNationalNumberChange(value.filter{it.isDigit()}.take(15))},
                modifier=Modifier.weight(1f),
                placeholder={Text("شماره بدون صفر اول")},
                singleLine=true,
                keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Phone),
                supportingText={Text("کد کشور جداگانه اضافه می‌شود؛ صفر ابتدای شماره را وارد نکن.",fontSize=10.sp)}
            )
        }
    }
}

@Composable
private fun ProfileView(status:String,busy:Boolean,onSave:(String,String,String,String,Uri?)->Unit){
    var name by remember{mutableStateOf("")}
    var phone by remember{mutableStateOf("")}
    var countryCode by remember{mutableStateOf("+98")}
    var username by remember{mutableStateOf("")}
    var bio by remember{mutableStateOf("")}
    var avatar by remember{mutableStateOf<Uri?>(null)}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){avatar=it}
    val e164=toE164(countryCode,phone)
    val validPhone=e164.matches(Regex("^\\+[1-9][0-9]{7,14}$"))
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
        Text("پروفایل خودت رو بساز",fontSize=25.sp,color=Purple,fontWeight=FontWeight.Bold)
        Text("برای ساخت پروفایل، شماره تلفن با کد کشور الزامی است.")
        Spacer(Modifier.height(18.dp))
        if(avatar!=null)AsyncImage(model=avatar,contentDescription="عکس پروفایل",modifier=Modifier.size(104.dp).clip(CircleShape))
        else Surface(Modifier.size(104.dp),shape=CircleShape,color=Pale){Box(contentAlignment=Alignment.Center){Text("＋",fontSize=40.sp,color=Purple)}}
        TextButton(onClick={picker.launch(arrayOf("image/jpeg","image/png","image/webp"))},enabled=!busy){Text("انتخاب عکس پروفایل")}
        OutlinedTextField(name,{name=it},Modifier.fillMaxWidth(),label={Text("نام نمایشی")},singleLine=true)
        Spacer(Modifier.height(12.dp))
        PhoneNumberInput(phone,{phone=it},countryCode,{countryCode=it},Modifier.fillMaxWidth())
        Text(if(validPhone)"شماره نهایی: $e164" else "کشور را انتخاب کن و شماره موبایل را بدون صفر اول وارد کن.",fontSize=11.sp,color=if(validPhone)Color(0xFF16834A) else Color.Gray,modifier=Modifier.fillMaxWidth().padding(top=3.dp))
        Spacer(Modifier.height(8.dp))
        var usernameErrorDismissed by remember{mutableStateOf(false)}
        val usernameTaken=status=="USERNAME_TAKEN" && !usernameErrorDismissed
        OutlinedTextField(
            value=username,
            onValueChange={username=it;usernameErrorDismissed=true},
            modifier=Modifier.fillMaxWidth(),
            label={Text("نام کاربری انگلیسی")},
            singleLine=true,
            isError=usernameTaken,
            supportingText={if(usernameTaken) Text("این نام کاربری تکراری شده است.",color=MaterialTheme.colorScheme.error)}
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(bio,{bio=it},Modifier.fillMaxWidth(),label={Text("بیوگرافی")},minLines=2,maxLines=4,supportingText={Text("${bio.length}/160")})
        Spacer(Modifier.height(12.dp))
        Button(onClick={onSave(name,username,e164,bio,avatar)},enabled=!busy&&validPhone,modifier=Modifier.fillMaxWidth()){
            Text(if(busy)"در حال ذخیره..." else "ورود به vlachat")
        }
        if(status!="USERNAME_TAKEN") StatusLine(status)
    }
}

@Composable
private fun ChatsView(
    chats:List<IopoChat>,publicGroups:List<IopoChat>,status:String,connectionLabel:String,busy:Boolean,unread:Int,foldersEnabled:Boolean,
    customFolders:List<IopoChatFolder>,folderMemberships:Map<String,Set<String>>,
    onOpen:(IopoChat)->Unit,onCreate:(String,Uri?)->Unit,onCreateDirect:(String)->Unit,onSearchGroups:(String)->Unit,onJoinGroup:(IopoChat)->Unit,
    onCreateFolder:(String)->Unit,onAddToFolder:(String,String)->Unit,onDeleteFolder:(String)->Unit,onShowcase:()->Unit,
    onSettings:()->Unit,onProfile:()->Unit,onNotifications:()->Unit,onLogout:()->Unit,onMenu:()->Unit
){
    var title by remember{mutableStateOf("")}
    var groupAvatar by remember{mutableStateOf<Uri?>(null)}
    val groupImagePicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->groupAvatar=uri}
    var showCreateGroup by remember{mutableStateOf(false)}
    var showNewMenu by remember{mutableStateOf(false)}
    var showDirectDialog by remember{mutableStateOf(false)}
    var username by remember{mutableStateOf("")}
    var groupQuery by remember{mutableStateOf("")}
    var videoSearchMode by remember{mutableStateOf(false)}
    var selectedSearchResult by remember{mutableStateOf<IopoChat?>(null)}
    var showSearchDialog by remember{mutableStateOf(false)}
    var selectedFolder by remember{mutableStateOf("همه")}
    var folderName by remember{mutableStateOf("")}
    var showFolderDialog by remember{mutableStateOf(false)}
    var folderMenuChat by remember{mutableStateOf<String?>(null)}
    var folderMenuExpanded by remember{mutableStateOf(false)}
    val activeCustomFolder=customFolders.firstOrNull{it.name==selectedFolder}
    val visibleChats=when(selectedFolder){
        "خصوصی"->chats.filter{it.type=="direct"}
        "گروه‌ها"->chats.filter{it.type=="group"}
        else->if(activeCustomFolder!=null)chats.filter{it.id in (folderMemberships[activeCustomFolder.id]?:emptySet())} else chats
    }
    Box(Modifier.fillMaxSize()){
        Column(Modifier.fillMaxSize().background(Color.White)){
            Row(Modifier.fillMaxWidth().height(56.dp).background(Color.White).padding(horizontal=6.dp),verticalAlignment=Alignment.CenterVertically){
                IconButton(onClick=onMenu){Icon(Icons.Default.Menu,"منوی اصلی",tint=Color(0xFF202124))}
                Text("vlachat",Modifier.weight(1f),fontSize=20.sp,fontWeight=FontWeight.SemiBold,color=Color(0xFF202124))
                TextButton(onClick=onShowcase){Text("ویترین",color=TelegramBlue,fontWeight=FontWeight.SemiBold)}
                IconButton(onClick={showSearchDialog=true}){Icon(Icons.Default.Search,"جست‌وجو",tint=Color(0xFF202124))}
                IconButton(onClick=onNotifications){Icon(Icons.Default.NotificationsNone,"اعلان‌ها",tint=Color(0xFF202124))}
            }
            if(connectionLabel.isNotBlank())Text(connectionLabel,Modifier.fillMaxWidth().background(Color.White).padding(start=14.dp,bottom=5.dp),fontSize=9.sp,color=Color.Gray,maxLines=1)

            if(publicGroups.isNotEmpty()){
                Text(if(publicGroups.first().type=="video")"ویدیوهای پیدا شده" else "نتایج جست‌وجو",Modifier.padding(start=16.dp,top=8.dp,bottom=4.dp),fontWeight=FontWeight.Bold,color=TelegramBlue)
                publicGroups.forEach{group->
                    Card(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=4.dp).clickable{selectedSearchResult=group},shape=RoundedCornerShape(16.dp),colors=CardDefaults.cardColors(containerColor=Color.White)){
                        Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically){
                            Surface(shape=CircleShape,color=PurpleBg,modifier=Modifier.size(42.dp)){Box(contentAlignment=Alignment.Center){Text(if(group.type=="user")"@" else if(group.type=="video")"▶" else "👥",color=TelegramBlue,fontWeight=FontWeight.Bold)}}
                            Column(Modifier.weight(1f).padding(horizontal=10.dp)){
                                Text(group.title,fontWeight=FontWeight.Bold,color=Color(0xFF2D2140))
                            }
                            TextButton(onClick={selectedSearchResult=group},enabled=!busy){Text("مشاهده")}
                        }
                    }
                }
            }

            if(foldersEnabled){
                Row(Modifier.fillMaxWidth().background(Color.White).horizontalScroll(rememberScrollState()).padding(horizontal=10.dp, vertical=3.dp),horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically){
                    (listOf("همه","خصوصی","گروه‌ها")+customFolders.map{it.name}).forEach{folder->
                        val selected=selectedFolder==folder
                        Surface(onClick={selectedFolder=folder},shape=RoundedCornerShape(18.dp),color=if(selected)Color(0xFFE7F1FA) else Color.Transparent){
                            Text(folder,Modifier.padding(horizontal=14.dp,vertical=7.dp),color=if(selected)TelegramBlue else Color(0xFF707579),fontWeight=if(selected)FontWeight.SemiBold else FontWeight.Normal,fontSize=13.sp)
                        }
                    }
                    Surface(onClick={showFolderDialog=true},shape=CircleShape,color=Color(0xFFF1F3F5)){
                        Text("+",Modifier.padding(horizontal=11.dp,vertical=5.dp),color=TelegramBlue,fontSize=18.sp)
                    }
                }
            }
            if(chats.isEmpty())Text("هنوز گفتگویی نداری. یک گروه یا گفتگوی خصوصی بساز.",Modifier.padding(18.dp),color=Color(0xFFB39DDB))
            else if(visibleChats.isEmpty())Text("در این پوشه گفتگویی نیست.",Modifier.padding(18.dp),color=Color(0xFFB39DDB))
            else Box(Modifier.weight(1f).fillMaxWidth()) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    LazyColumn(
                        modifier=Modifier.fillMaxSize(),
                        contentPadding=PaddingValues(bottom=88.dp)
                    ) {
                        items(visibleChats,key={it.id}) { chat ->
                            Column {
                                Row(
                                    Modifier.fillMaxWidth()
                                        .heightIn(min=72.dp)
                                        .clickable { onOpen(chat) }
                                        .padding(start=12.dp,end=16.dp,top=8.dp,bottom=8.dp),
                                    verticalAlignment=Alignment.CenterVertically
                                ) {
                                    Box(
                                        Modifier.size(54.dp).clip(CircleShape)
                                            .background(Color(0xFFE7F1FA)),
                                        contentAlignment=Alignment.Center
                                    ) {
                                        if (!chat.avatarUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model=chat.avatarUrl,
                                                contentDescription="تصویر گفتگو",
                                                modifier=Modifier.fillMaxSize().clip(CircleShape),
                                                contentScale=androidx.compose.ui.layout.ContentScale.Crop
                                            )
                                        } else {
                                            Text(
                                                if(chat.type=="group") "👥" else chat.title.trim().take(1).uppercase().ifBlank{"?"},
                                                color=TelegramBlue,
                                                fontSize=if(chat.type=="group")22.sp else 23.sp,
                                                fontWeight=FontWeight.SemiBold
                                            )
                                        }
                                    }
                                    Column(
                                        Modifier.weight(1f).padding(start=12.dp),
                                        verticalArrangement=Arrangement.Center
                                    ) {
                                        Text(
                                            chat.title,
                                            color=Color(0xFF222222),
                                            fontSize=16.sp,
                                            fontWeight=FontWeight.SemiBold,
                                            maxLines=1
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            if(chat.type=="group") "گروه" else "گفتگوی خصوصی",
                                            color=Color(0xFF707579),
                                            fontSize=14.sp,
                                            maxLines=1
                                        )
                                    }
                                }
                                Divider(
                                    Modifier.padding(start=80.dp),
                                    color=Color(0xFFEFEFF0),
                                    thickness=0.6.dp
                                )
                            }
                        }
                    }
                }
                FloatingActionButton(
                    onClick={showNewMenu=true},
                    modifier=Modifier.align(Alignment.BottomEnd).padding(18.dp),
                    containerColor=TelegramBlue,
                    contentColor=Color.White,
                    shape=CircleShape
                ) {
                    Icon(Icons.Default.Edit,contentDescription="گفتگوی جدید")
                }
            }
            StatusLine(status)
            Divider(color=Color(0xFFE7EBEF),thickness=0.7.dp)
            ChatActivityChannelButtonsLayout(
                onShowcase=onShowcase,
                onContacts={showDirectDialog=true},
                onSettings=onSettings,
                onProfile=onProfile
            )
        }
        DropdownMenu(expanded=showNewMenu,onDismissRequest={showNewMenu=false}){
            DropdownMenuItem(text={Text("گفتگوی خصوصی جدید")},onClick={showNewMenu=false;showDirectDialog=true})
            DropdownMenuItem(text={Text("گروه جدید")},onClick={showNewMenu=false;showCreateGroup=true})
        }

    }
    if(showDirectDialog){
        AlertDialog(
            onDismissRequest={showDirectDialog=false},
            title={Text("گفتگوی خصوصی جدید")},
            text={OutlinedTextField(username,{username=it},singleLine=true,placeholder={Text("نام کاربری")})},
            confirmButton={TextButton(enabled=username.isNotBlank()&&!busy,onClick={onCreateDirect(username.trim());username="";showDirectDialog=false}){Text("شروع گفتگو")}},
            dismissButton={TextButton(onClick={showDirectDialog=false}){Text("لغو")}}
        )
    }
    if(showSearchDialog){
        AlertDialog(
            onDismissRequest={showSearchDialog=false},
            title={Text("جست‌وجو")},
            text={Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    FilterChip(selected=!videoSearchMode,onClick={videoSearchMode=false},label={Text("افراد و گروه‌ها")})
                    FilterChip(selected=videoSearchMode,onClick={videoSearchMode=true},label={Text("ویدیوها")})
                }
                OutlinedTextField(groupQuery,{groupQuery=it},singleLine=true,modifier=Modifier.fillMaxWidth(),placeholder={Text(if(videoSearchMode)"عنوان یا کپشن ویدیو" else "شناسه گروه یا @نام‌کاربری")},leadingIcon={Icon(Icons.Default.Search,null,tint=TelegramBlue)})
                Text(if(videoSearchMode)"ویدیوهای گفتگوهای موجود جست‌وجو می‌شوند." else "نام کاربری یا شماره تلفن را وارد کن؛ جست‌وجوی شماره فقط بین مخاطبان گفتگوی دونفره انجام می‌شود که نمایش شماره را روشن کرده‌اند.",fontSize=12.sp,color=Color.Gray)
                if(busy)Row(verticalAlignment=Alignment.CenterVertically){CircularProgressIndicator(Modifier.size(18.dp),strokeWidth=2.dp);Text("  دارم می‌گردم…",color=TelegramBlue,fontSize=13.sp)}
            }},
            confirmButton={TextButton(enabled=groupQuery.isNotBlank()&&!busy,onClick={onSearchGroups((if(videoSearchMode)"video:" else "")+groupQuery.trim());showSearchDialog=false}){Text("جست‌وجو")}},
            dismissButton={TextButton(onClick={showSearchDialog=false}){Text("لغو")}}
        )
    }
    selectedSearchResult?.let{result->
        AlertDialog(
            onDismissRequest={selectedSearchResult=null},
            title={Text(result.title,fontWeight=FontWeight.Bold,color=TelegramBlue)},
            text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text(when(result.type){
                    "user"->"نام کاربری: @${result.description}"+(result.phone?.let{"\nشماره تلفن: $it"}?:"")
                    "video"->"ویدیویی از گفتگوی «${result.title}»"
                    else->"گروه عمومی"
                },color=Color.Gray)
                if(result.type=="group"&&result.description.isNotBlank())Text(result.description)
                if(result.type=="video"&&result.description.isNotBlank())Text(result.description)
                if(result.type=="group")Text("برای دیدن پیام‌های گروه، اول باید عضو شوی.",fontSize=12.sp,color=TelegramBlue)
            }},
            confirmButton={TextButton(enabled=!busy,onClick={
                selectedSearchResult=null
                when(result.type){
                    "user"->onCreateDirect(result.description)
                    "video"->onOpen(chats.firstOrNull{it.id==result.id}?:result.copy(type="group"))
                    else->onJoinGroup(result)
                }
            }){Text(when(result.type){"user"->"شروع گفتگو";"video"->"بازکردن گفتگو";else->"پیوستن به گروه"})}},
            dismissButton={TextButton(onClick={selectedSearchResult=null}){Text("بستن")}}
        )
    }
    if(showFolderDialog){
        AlertDialog(
            onDismissRequest={showFolderDialog=false},title={Text("ساخت پوشه گفتگو")},
            text={OutlinedTextField(folderName,{folderName=it},singleLine=true,label={Text("نام پوشه")})},
            confirmButton={TextButton(enabled=folderName.isNotBlank()&&!busy,onClick={onCreateFolder(folderName.trim());folderName="";showFolderDialog=false}){Text("ساخت پوشه")}},
            dismissButton={TextButton(onClick={showFolderDialog=false}){Text("لغو")}}
        )
    }
    if(showCreateGroup){
        AlertDialog(
            onDismissRequest={showCreateGroup=false},
            title={Text("ساخت گروه جدید")},
            text={Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
                Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center){
                    if(groupAvatar!=null) AsyncImage(model=groupAvatar,contentDescription="عکس گروه",modifier=Modifier.size(76.dp).clip(CircleShape))
                    else Box(Modifier.size(76.dp).clip(CircleShape).background(Color(0xFFEAF3FC)),contentAlignment=Alignment.Center){Text("👥",fontSize=30.sp)}
                }
                OutlinedButton(onClick={groupImagePicker.launch(arrayOf("image/jpeg","image/png","image/webp"))},modifier=Modifier.fillMaxWidth()){Text(if(groupAvatar==null)"انتخاب عکس گروه" else "تغییر عکس گروه")}
                OutlinedTextField(value=title,onValueChange={title=it},label={Text("نام گروه")},singleLine=true,modifier=Modifier.fillMaxWidth())
            }},
            confirmButton={TextButton(onClick={val value=title.trim();if(value.isNotEmpty()&&!busy){onCreate(value,groupAvatar);title="";groupAvatar=null;showCreateGroup=false}},enabled=title.isNotBlank()&&!busy){Text("ساخت گروه")}},
            dismissButton={TextButton(onClick={showCreateGroup=false}){Text("لغو")}}
        )
    }
}

@Composable
private fun IopoSideDrawer(
    visible:Boolean,displayName:String,phone:String,avatar:String,chatCount:Int,
    onDismiss:()->Unit,onProfile:()->Unit,onSettings:()->Unit,onNotifications:()->Unit,onLogout:()->Unit,onGroups:()->Unit
){
    if(visible){
        Box(Modifier.fillMaxSize(),contentAlignment=Alignment.CenterStart){
            Box(
                Modifier.fillMaxSize()
                    .background(Color.Black.copy(alpha=.42f))
                    .clickable(onClick=onDismiss)
            )
            Surface(
                modifier=Modifier.fillMaxHeight().fillMaxWidth(.84f).widthIn(max=340.dp),
                shape=RoundedCornerShape(0.dp),
                color=Color.White,
                shadowElevation=18.dp
            ){
                Column(Modifier.fillMaxSize()){
                    Column(
                        Modifier.fillMaxWidth()
                            .background(TelegramBlue)
                            .padding(start=18.dp,end=18.dp,top=30.dp,bottom=18.dp)
                    ){
                        Box(
                            Modifier.size(66.dp).clip(CircleShape).background(Color.White.copy(alpha=.22f)),
                            contentAlignment=Alignment.Center
                        ){
                            if(avatar.isNotBlank()){
                                AsyncImage(model=avatar,contentDescription="عکس پروفایل",modifier=Modifier.fillMaxSize().clip(CircleShape),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
                            }else{
                                Text(displayName.trim().firstOrNull()?.uppercase()?: "V",color=Color.White,fontSize=28.sp,fontWeight=FontWeight.Bold)
                            }
                        }
                        Spacer(Modifier.height(13.dp))
                        Text(displayName.ifBlank{"کاربر vlachat"},color=Color.White,fontSize=17.sp,fontWeight=FontWeight.SemiBold,maxLines=1)
                        Text(phone.ifBlank{"شماره تلفن ثبت نشده"},color=Color.White.copy(alpha=.86f),fontSize=13.sp,maxLines=1)
                        Spacer(Modifier.height(13.dp))
                        Text("$chatCount گفتگو",color=Color.White.copy(alpha=.9f),fontSize=12.sp)
                    }
                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(top=8.dp),
                        verticalArrangement=Arrangement.spacedBy(1.dp)
                    ){
                        @Composable
                        fun MenuRow(icon:String,label:String,onClick:()->Unit){
                            Row(
                                Modifier.fillMaxWidth().height(52.dp).clickable(onClick=onClick).padding(horizontal=18.dp),
                                verticalAlignment=Alignment.CenterVertically
                            ){
                                Box(Modifier.width(38.dp),contentAlignment=Alignment.CenterStart){
                                    Text(icon,fontSize=21.sp,color=TelegramBlue)
                                }
                                Text(label,color=Color(0xFF202A35),fontSize=15.sp,fontWeight=FontWeight.Medium)
                            }
                        }
                        MenuRow("👥","گروه‌های عمومی",onGroups)
                        MenuRow("👤","پروفایل من",onProfile)
                        MenuRow("🔔","اعلان‌ها",onNotifications)
                        Divider(Modifier.padding(vertical=7.dp),color=Color(0xFFE7EBEF))
                        MenuRow("⚙","تنظیمات",onSettings)
                    }
                    Divider(color=Color(0xFFE7EBEF))
                    Row(
                        Modifier.fillMaxWidth().height(54.dp).clickable(onClick=onLogout).padding(horizontal=18.dp),
                        verticalAlignment=Alignment.CenterVertically
                    ){
                        Box(Modifier.width(38.dp),contentAlignment=Alignment.CenterStart){Text("↪",fontSize=22.sp,color=Color(0xFFE05252))}
                        Text("خروج از حساب",color=Color(0xFFE05252),fontSize=15.sp,fontWeight=FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupDirectoryView(
    groups:List<IopoPublicGroup>,busy:Boolean,status:String,onJoin:(IopoPublicGroup)->Unit,onBack:()->Unit
){
    var query by remember{mutableStateOf("")}
    val visibleGroups=groups.filter{it.title.contains(query.trim(),ignoreCase=true)}
    Column(Modifier.fillMaxSize()){
        Row(Modifier.fillMaxWidth().background(Purple).padding(16.dp),verticalAlignment=Alignment.CenterVertically){
            TextButton(onClick=onBack){Text("بازگشت",color=Color.White)}
            Text("گروه‌ها",color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Bold)
        }
        Text("برای دیدن پیام‌های هر گروه، اول باید عضو آن شوی.",Modifier.padding(16.dp),color=Color.Gray)
        OutlinedTextField(query,{query=it},Modifier.fillMaxWidth().padding(horizontal=12.dp),singleLine=true,label={Text("جست‌وجو در گروه‌های عمومی")})
        if(visibleGroups.isEmpty()&&!busy)Text(if(query.isBlank())"گروه عمومی‌ای پیدا نشد." else "گروهی با این نام پیدا نشد.",Modifier.padding(18.dp),color=Color.Gray)
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal=12.dp)){
            items(visibleGroups,key={it.id}){group->
                Card(Modifier.fillMaxWidth().padding(vertical=5.dp),shape=RoundedCornerShape(16.dp)){
                    Column(Modifier.fillMaxWidth().padding(14.dp)){
                        Text(group.title,fontWeight=FontWeight.Bold,fontSize=17.sp)
                        Spacer(Modifier.height(6.dp))
                        Text("👥 ${group.memberCount} عضو    🟢 ${group.onlineCount} آنلاین",color=Color.Gray,fontSize=13.sp)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick={onJoin(group)},enabled=!busy,modifier=Modifier.align(Alignment.End)){
                            Text(if(group.isMember)"ورود به گروه" else "پیوستن")
                        }
                    }
                }
            }
        }
        StatusLine(status)
    }
}

@Composable
private fun DrawerMenuItem(icon:String,title:String,subtitle:String,onClick:()->Unit){
    Surface(modifier=Modifier.fillMaxWidth().clickable(onClick=onClick),color=Color.Transparent){
        Row(Modifier.fillMaxWidth().heightIn(min=54.dp).padding(horizontal=20.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically){
            Text(icon,fontSize=21.sp,color=TelegramBlue,modifier=Modifier.width(38.dp),textAlign=TextAlign.Center)
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.Center){
                Text(title,fontWeight=FontWeight.Medium,fontSize=15.sp,color=MaterialTheme.colorScheme.onSurface)
                if(subtitle.isNotBlank()) Text(subtitle,color=Color(0xFF87949E),fontSize=11.sp,maxLines=1)
            }
        }
    }
}
@Composable
private fun ProfileEditView(
    currentName:String,avatarUrl:String,status:String,busy:Boolean,
    onSave:(String)->Unit,onAvatar:(Uri)->Unit,onBack:()->Unit
){
    var name by remember(currentName){mutableStateOf(currentName)}
    val imagePicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->uri?.let(onAvatar)}
    Column(Modifier.fillMaxSize()){
        Row(Modifier.fillMaxWidth().background(Purple).padding(16.dp),verticalAlignment=Alignment.CenterVertically){
            TextButton(onClick=onBack){Text("بازگشت",color=Color.White)}
            Text("پروفایل من",color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Bold)
        }
        Column(Modifier.fillMaxWidth().padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally){
            if(avatarUrl.isNotBlank())AsyncImage(model=avatarUrl,contentDescription="عکس پروفایل",modifier=Modifier.size(104.dp).clip(CircleShape))
            else Surface(Modifier.size(104.dp),shape=CircleShape,color=Pale){Box(contentAlignment=Alignment.Center){Text(name.take(1).ifBlank{"I"},fontSize=38.sp,color=Purple,fontWeight=FontWeight.Bold)}}
            TextButton(onClick={imagePicker.launch(arrayOf("image/jpeg","image/png","image/webp"))},enabled=!busy){Text("تغییر عکس پروفایل")}
            Spacer(Modifier.height(18.dp))
            OutlinedTextField(name,{name=it},Modifier.fillMaxWidth(),label={Text("نام نمایشی")},singleLine=true)
            Spacer(Modifier.height(12.dp))
            Button(onClick={onSave(name)},enabled=!busy&&name.trim().length in 2..40,modifier=Modifier.fillMaxWidth()){Text("ذخیره تغییرات")}
            StatusLine(if(busy)"در حال ذخیره…" else status)
            Text("عکس فقط برای پروفایل عمومی استفاده می‌شود. از بارگذاری اطلاعات خصوصی خودداری کن.",fontSize=12.sp,color=Color.Gray)
        }
    }
}
@OptIn(ExperimentalFoundationApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun ChatView(
    chat:IopoChat,items:List<IopoMessage>,myId:String,status:String,busy:Boolean,availableChats:List<IopoChat>,wallpaper:String,presence:IopoPresence?,
    onBack:()->Unit,onSend:(String,Boolean)->Unit,onAudioCall:()->Unit,onVideoCall:()->Unit,
    onUpload:(Uri,String)->Unit,onShareLocation:()->Unit,onOpenAttachment:(IopoMessage)->Unit,onDownloadAttachment:(IopoMessage)->Unit,onResolveAttachmentUrl:(IopoMessage,(String?)->Unit)->Unit,
    onOpenLocation:(IopoMessage)->Unit,replyTarget:IopoMessage?,
    onEdit:(IopoMessage,String)->Unit,onDelete:(IopoMessage)->Unit,onReply:(IopoMessage)->Unit,onForward:(IopoMessage,IopoChat)->Unit,isRecording:Boolean,onToggleRecording:()->Unit,onCancelRecording:()->Unit,onVoiceAmplitude:()->Float,
    reactionSummaries:Map<String,String>,onSchedule:(String,String,Boolean)->Unit,
    onAddGroupMember:(String)->Unit,onBlockPeer:()->Unit,onReportPeer:(String,String)->Unit,
    peerBlocked:Boolean,onUnblockPeer:()->Unit,groupMembers:List<IopoGroupMember>,onLoadGroupMembers:()->Unit,onRemoveGroupMember:(String)->Unit,onSetGroupMemberRole:(String,String)->Unit,
    onReact:(IopoMessage,String)->Unit,onCreateInvite:()->Unit,onUpdateGroupDescription:(String)->Unit
){
    var draft by remember{mutableStateOf("")}
    var attachmentPreviewUrls by remember(chat.id){mutableStateOf<Map<String,String>>(emptyMap())}
    LaunchedEffect(items){
        items.filter{!it.deleted && it.type in listOf("image","video") && !it.attachmentPath.isNullOrBlank()}.forEach{message->
            if(!attachmentPreviewUrls.containsKey(message.id))onResolveAttachmentUrl(message){url->if(url!=null)attachmentPreviewUrls=attachmentPreviewUrls+(message.id to url)}
        }
    }
    var chatMenu by remember{mutableStateOf(false)}
    var memberDialog by remember{mutableStateOf(false)}
    var groupDialog by remember{mutableStateOf(false)}
    var groupInfoVisible by remember{mutableStateOf(false)}
    var editingGroupBio by remember{mutableStateOf(false)}
    var groupBioDraft by remember(chat.id){mutableStateOf(chat.description)}
    var expandedText by remember{mutableStateOf<IopoMessage?>(null)}
    var memberUsername by remember{mutableStateOf("")}
    var reportDialog by remember{mutableStateOf(false)}
    var forwardingItem by remember{mutableStateOf<IopoMessage?>(null)}
    var reportDetails by remember{mutableStateOf("")}
    var reportReason by remember{mutableStateOf("رفتار نامناسب")}
    var translatingItem by remember{mutableStateOf<IopoMessage?>(null)}
    var targetLanguage by remember{mutableStateOf("en")}
    var translatedText by remember{mutableStateOf("")}
    var translationBusy by remember{mutableStateOf(false)}
    var translationError by remember{mutableStateOf("")}

    var searchQuery by remember{mutableStateOf("")}
    var editing by remember{mutableStateOf<IopoMessage?>(null)}
    var editDraft by remember{mutableStateOf("")}
    var attachmentMenu by remember{mutableStateOf(false)}
    var emojiPickerVisible by remember{mutableStateOf(false)}
    var silentSend by remember{mutableStateOf(false)}
    var scheduleDialog by remember{mutableStateOf(false)}
    var scheduleDate by remember{mutableStateOf(java.time.LocalDate.now().plusDays(1).toString())}
    var scheduleTime by remember{mutableStateOf("19:00")}
    val visibleItems=if(searchQuery.trim().isEmpty())items else items.filter{it.body.contains(searchQuery.trim(),true)}
    var pendingAttachment by remember{mutableStateOf<Uri?>(null)}
    var attachmentCaption by remember{mutableStateOf("")}
    var voiceLocked by remember{mutableStateOf(false)}
    val latestRecording by rememberUpdatedState(isRecording)
    val latestVoiceLocked by rememberUpdatedState(voiceLocked)
    var voiceDragX by remember{mutableFloatStateOf(0f)}
    var voiceDragY by remember{mutableFloatStateOf(0f)}
    var voiceDurationSeconds by remember{mutableIntStateOf(0)}
    var voiceAmplitude by remember{mutableFloatStateOf(0f)}
    LaunchedEffect(isRecording){
        if(isRecording){
            voiceDurationSeconds=0
            while(isRecording){delay(1000);voiceDurationSeconds++}
        }else{voiceDurationSeconds=0;voiceAmplitude=0f}
    }
    LaunchedEffect(isRecording){
        while(isRecording){
            voiceAmplitude=runCatching{onVoiceAmplitude().coerceIn(0f,1f)}.getOrDefault(0f)
            delay(75)
        }
    }
    val imagePicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null){pendingAttachment=uri;attachmentCaption=""}}
    val videoPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null){pendingAttachment=uri;attachmentCaption=""}}
    val musicPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null){pendingAttachment=uri;attachmentCaption=""}}
    val filePicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null){pendingAttachment=uri;attachmentCaption=""}}
    val chatContext=LocalContext.current
    var speechStatus by remember{mutableStateOf("")}
    val speechLauncher=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()){result->
        if(result.resultCode==android.app.Activity.RESULT_OK){
            val spoken=result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if(spoken.isNotBlank()){draft=if(draft.isBlank())spoken else draft.trimEnd()+" "+spoken;speechStatus="متن تشخیص داده شد؛ می‌تونی ویرایشش کنی."}
            else speechStatus="گفتاری تشخیص داده نشد؛ دوباره امتحان کن."
        }else speechStatus="تبدیل گفتار لغو شد."
    }
    val startSpeech={try{
        val intent=Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply{
            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE,"fa-IR")
            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,"fa-IR")
            putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT,"حالا فارسی صحبت کن")
            putExtra(android.speech.RecognizerIntent.EXTRA_MAX_RESULTS,1)
        }
        speechLauncher.launch(intent)
    }catch(_:Exception){speechStatus="سرویس تشخیص گفتار روی این دستگاه در دسترس نیست."}}
    val speechPermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->
        if(granted)startSpeech() else speechStatus="برای تبدیل گفتار به متن، اجازه میکروفون لازمه."
    }
    val chatBackground=when(wallpaper){"white"->Color.White;"dark"->Color(0xFF17212B);else->TgChatBg}
    Column(Modifier.fillMaxSize().background(chatBackground)){
        Row(Modifier.fillMaxWidth().height(56.dp).background(TgHeader).padding(horizontal=4.dp),verticalAlignment=Alignment.CenterVertically){
            IconButton(onClick=onBack){Icon(Icons.Default.ArrowBack,null,tint=TelegramBlue)}
            if(searchQuery.isNotEmpty()){
                OutlinedTextField(searchQuery,{searchQuery=it},Modifier.weight(1f),singleLine=true,placeholder={Text("جست‌وجو در پیام‌ها")})
                TextButton(onClick={searchQuery=""}){Text("بستن",color=TelegramBlue)}
            }else{
                Box(Modifier.size(42.dp).clip(CircleShape).background(TelegramBlue.copy(alpha=.10f)),contentAlignment=Alignment.Center){
                    if(!chat.avatarUrl.isNullOrBlank()){
                        AsyncImage(model=chat.avatarUrl,contentDescription="تصویر گفتگو",modifier=Modifier.fillMaxSize().clip(CircleShape),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
                    }else{
                        Text(if(chat.type=="group")"👥" else chat.title.trim().take(1).uppercase().ifBlank{"?"},color=TelegramBlue,fontWeight=FontWeight.Bold,fontSize=if(chat.type=="group")19.sp else 17.sp)
                    }
                }
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f).clickable(enabled=chat.type=="group"){groupInfoVisible=true;groupBioDraft=chat.description;onLoadGroupMembers()}){
                    Text(chat.title,color=Color(0xFF202124),fontWeight=FontWeight.Bold,fontSize=17.sp,maxLines=1)
                    if(chat.type=="group")Text("👥 ${groupMembers.size} عضو  ·  🟢 ${groupMembers.count{it.online}} آنلاین",color=Color.Gray,fontSize=10.sp)
                    if(chat.type=="direct")Text(when{
                        presence==null -> "در حال بررسی وضعیت…"
                        presence.online -> "آنلاین"
                        presence.lastSeenAt==null -> "آفلاین"
                        else -> try{"آخرین بازدید: "+java.text.SimpleDateFormat("yyyy/MM/dd HH:mm",java.util.Locale.getDefault()).format(java.util.Date(java.time.Instant.parse(presence.lastSeenAt).toEpochMilli()))}catch(_:Exception){"آفلاین"}
                    },color=Color.Gray,fontSize=10.sp)
                }
                IconButton(onClick={searchQuery=" "}){Icon(Icons.Default.Search,"جست‌وجو",tint=TelegramBlue)}
            }
            if(chat.type=="direct"){
                IconButton(onClick=onAudioCall){Icon(Icons.Default.Call,"تماس صوتی دونفره",tint=TelegramBlue)}
                IconButton(onClick=onVideoCall){Icon(Icons.Default.Videocam,"تماس تصویری دونفره",tint=TelegramBlue)}
            }
            Box{
                IconButton(onClick={chatMenu=true}){Text("⋮",color=TelegramBlue,fontSize=22.sp)}
                DropdownMenu(expanded=chatMenu,onDismissRequest={chatMenu=false}){
                    if(chat.type=="group"){
                        if(groupMembers.any{it.userId==myId && (it.role=="admin" || it.role=="owner")} ){
                            DropdownMenuItem(text={Text("مشاهده اعضای گروه")},onClick={chatMenu=false;onLoadGroupMembers();groupDialog=true})
                            DropdownMenuItem(text={Text("افزودن عضو")},onClick={chatMenu=false;memberDialog=true})
                            DropdownMenuItem(text={Text("ساخت لینک دعوت")},onClick={chatMenu=false;onCreateInvite()})
                        }
                    }else{
                        DropdownMenuItem(text={Text("گزارش کاربر")},onClick={chatMenu=false;reportDialog=true})
                        if(peerBlocked)DropdownMenuItem(text={Text("رفع مسدودی")},onClick={chatMenu=false;onUnblockPeer()})
                        else DropdownMenuItem(text={Text("مسدود کردن کاربر")},onClick={chatMenu=false;onBlockPeer()})
                    }
                }
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal=6.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
            items(visibleItems,key={it.id}){item->
                var menuExpanded by remember(item.id){mutableStateOf(false)}
                val targetBubbleColor=when(wallpaper){
                    "dark" -> if(item.senderId==myId) Color(0xFF2B5278) else Color(0xFF182533)
                    "white" -> if(item.senderId==myId) Color(0xFFE5F3DC) else Color.White
                    else -> if(item.senderId==myId) TgOutgoing else TgIncoming
                }
                val bubbleColor by animateColorAsState(
                    targetValue=targetBubbleColor,
                    animationSpec=tween(durationMillis=180),
                    label="messageBubbleColor"
                )
                val bubbleScale by animateFloatAsState(
                    targetValue=if(menuExpanded) 0.985f else 1f,
                    animationSpec=spring(dampingRatio=Spring.DampingRatioNoBouncy,stiffness=Spring.StiffnessMedium),
                    label="messageBubbleScale"
                )
                AnimatedVisibility(
                    visible=true,
                    enter=fadeIn(tween(180))+slideInHorizontally(
                        animationSpec=tween(220),
                        initialOffsetX={fullWidth->if(item.senderId==myId) fullWidth/7 else -fullWidth/7}
                    )
                ){
                Row(Modifier.fillMaxWidth().padding(horizontal=3.dp),horizontalArrangement=if(item.senderId==myId)Arrangement.End else Arrangement.Start,verticalAlignment=Alignment.CenterVertically){
                    Box {
                    Surface(
                        modifier=Modifier
                            .graphicsLayer { scaleX=bubbleScale; scaleY=bubbleScale }
                            .combinedClickable(onClick={},onLongClick={menuExpanded=true}),
                        color=bubbleColor,
                        contentColor=if(wallpaper=="dark") Color.White else MaterialTheme.colorScheme.onSurface,
                        shape=RoundedCornerShape(topStart=16.dp,topEnd=16.dp,bottomStart=if(item.senderId==myId)16.dp else 5.dp,bottomEnd=if(item.senderId==myId)5.dp else 16.dp)
                    ){
                        Column(Modifier.widthIn(max=310.dp).animateContentSize(animationSpec=spring(dampingRatio=Spring.DampingRatioNoBouncy,stiffness=Spring.StiffnessMediumLow)).padding(horizontal=12.dp,vertical=7.dp)){
                            if(chat.type=="group" && item.senderId!=myId){
                                val sender=groupMembers.firstOrNull{it.userId==item.senderId}
                                Text(
                                    sender?.displayName?.ifBlank{sender.username}?.ifBlank{"کاربر"} ?: "کاربر",
                                    color=TelegramBlue,
                                    fontSize=12.sp,
                                    fontWeight=FontWeight.SemiBold,
                                    modifier=Modifier.padding(bottom=3.dp)
                                )
                            }
                            if(item.replyBody!=null)Text("در پاسخ به: "+item.replyBody.take(80),fontSize=11.sp,color=TelegramBlue)
                            when{
                                item.deleted -> Text("این پیام حذف شده است",color=Color.Gray,fontSize=13.sp)
                                item.type=="location" -> {
                                    Text("📍 موقعیت مکانی",fontWeight=FontWeight.Bold)
                                    Text("موقعیت اشتراک‌گذاری‌شده؛ برای بازکردن نقشه لمس کن.",fontSize=12.sp,color=Color.Gray)
                                    TextButton(onClick={onOpenLocation(item)}){Text("نمایش روی نقشه")}
                                }
                                item.type in listOf("image","video","audio","file") -> {
                                    when(item.type){
                                        "image" -> {
                                            val imageUrl=attachmentPreviewUrls[item.id]
                                            Column(Modifier.width(258.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFE9EEF2))){
                                                Box(Modifier.fillMaxWidth().heightIn(min=150.dp,max=290.dp).clickable{onOpenAttachment(item)},contentAlignment=Alignment.Center){
                                                    if(imageUrl!=null){
                                                        AsyncImage(model=imageUrl,contentDescription=if(item.body.isBlank())"تصویر ارسال‌شده" else item.body,modifier=Modifier.fillMaxWidth().heightIn(min=150.dp,max=290.dp),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
                                                    }else CircularProgressIndicator(color=TelegramBlue,modifier=Modifier.size(25.dp),strokeWidth=2.dp)
                                                }
                                                if(item.body.isNotBlank())Text(item.body,fontSize=14.sp,lineHeight=19.sp,color=Color(0xFF263746),modifier=Modifier.fillMaxWidth().background(if(wallpaper=="dark")Color(0xFF182533) else Color.White.copy(alpha=.72f)).padding(horizontal=9.dp,vertical=6.dp))
                                            }
                                        }
                                        "video" -> {
                                            val videoUrl=attachmentPreviewUrls[item.id]
                                            Box(Modifier.width(258.dp).height(166.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF202A33)).clickable{onOpenAttachment(item)},contentAlignment=Alignment.Center){
                                                if(videoUrl!=null)AsyncImage(model=videoUrl,contentDescription=if(item.body.isBlank())"ویدیوی ارسال‌شده" else item.body,modifier=Modifier.fillMaxSize(),contentScale=androidx.compose.ui.layout.ContentScale.Crop,alpha=.82f)
                                                Box(Modifier.size(52.dp).clip(CircleShape).background(Color.Black.copy(alpha=.48f)),contentAlignment=Alignment.Center){
                                                    Icon(Icons.Filled.PlayArrow,"پخش ویدیو",tint=Color.White,modifier=Modifier.size(37.dp))
                                                }
                                                Row(Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Color.Black.copy(alpha=.48f)).padding(horizontal=9.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically){
                                                    Icon(Icons.Default.Videocam,null,tint=Color.White,modifier=Modifier.size(15.dp))
                                                    Text(" ویدیو",color=Color.White,fontSize=11.sp,fontWeight=FontWeight.Medium)
                                                }
                                            }
                                            if(item.body.isNotBlank())Text(item.body,fontSize=14.sp,lineHeight=19.sp,modifier=Modifier.padding(top=5.dp))
                                        }
                                        "audio" -> {
                                            Row(Modifier.width(258.dp).clip(RoundedCornerShape(14.dp)).background(if(wallpaper=="dark")Color(0xFF23394B) else Color(0xFFEAF3FC)).clickable{onOpenAttachment(item)}.padding(horizontal=9.dp,vertical=9.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)){
                                                Surface(shape=CircleShape,color=TelegramBlue,modifier=Modifier.size(42.dp)){Box(contentAlignment=Alignment.Center){Icon(Icons.Filled.PlayArrow,"پخش پیام صوتی",tint=Color.White,modifier=Modifier.size(25.dp))}}
                                                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                                                    Text(if(item.mimeType?.startsWith("audio/")==true)"پیام صوتی" else "فایل صوتی",fontWeight=FontWeight.SemiBold,fontSize=13.sp,color=if(wallpaper=="dark")Color.White else Color(0xFF263746))
                                                    Canvas(Modifier.fillMaxWidth().height(29.dp)){
                                                        val heights=listOf(7,12,17,10,20,14,8,18,23,12,16,9,21,14,7,18,12,22,10,16,8,19,13,7,15,21,11,17,9,14)
                                                        val gap=3.dp.toPx()
                                                        val barWidth=2.2.dp.toPx()
                                                        val total=heights.size*(barWidth+gap)-gap
                                                        heights.forEachIndexed{index,h->
                                                            val x=index*(barWidth+gap)
                                                            val half=(h.dp.toPx())/2f
                                                            drawLine(TelegramBlue.copy(alpha=if(index<12)1f else .38f),androidx.compose.ui.geometry.Offset(x,size.height/2-half),androidx.compose.ui.geometry.Offset(x,size.height/2+half),strokeWidth=barWidth,cap=StrokeCap.Round)
                                                        }
                                                    }
                                                    Text("برای پخش لمس کن",fontSize=10.sp,color=if(wallpaper=="dark")Color(0xFFB7C7D5) else Color(0xFF71808B))
                                                }
                                            }
                                            if(item.body.isNotBlank())Text(item.body,fontSize=13.sp,modifier=Modifier.padding(top=4.dp))
                                        }
                                        else -> {
                                            Row(Modifier.width(258.dp).clip(RoundedCornerShape(13.dp)).background(if(wallpaper=="dark")Color(0xFF23394B) else Color(0xFFF1F3F5)).clickable{onOpenAttachment(item)}.padding(horizontal=10.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                                                Surface(shape=RoundedCornerShape(10.dp),color=TelegramBlue.copy(alpha=.14f),modifier=Modifier.size(44.dp)){Box(contentAlignment=Alignment.Center){Icon(Icons.Default.InsertDriveFile,"فایل",tint=TelegramBlue,modifier=Modifier.size(24.dp))}}
                                                Column(Modifier.weight(1f)){
                                                    Text(item.body.ifBlank{"فایل پیوست"},fontWeight=FontWeight.SemiBold,fontSize=13.sp,color=if(wallpaper=="dark")Color.White else Color(0xFF263746),maxLines=2)
                                                    Text(item.mimeType?: "فایل",fontSize=10.sp,color=Color.Gray,maxLines=1)
                                                }
                                                IconButton(onClick={onDownloadAttachment(item)},modifier=Modifier.size(34.dp)){Icon(Icons.Default.Download,"دانلود",tint=TelegramBlue,modifier=Modifier.size(20.dp))}
                                            }
                                        }
                                    }
                                }
                                else -> {
                                    Text(item.body,fontSize=15.sp,lineHeight=20.sp)
                                    if(item.edited)Text("ویرایش‌شده",fontSize=10.sp,color=Color.Gray)
                                }
                            }
                            AnimatedVisibility(
                                visible=!reactionSummaries[item.id].isNullOrBlank(),
                                enter=fadeIn(tween(150))+expandVertically(tween(180)),
                                exit=fadeOut(tween(100))+shrinkVertically(tween(140))
                            ){
                                Text(reactionSummaries[item.id].orEmpty(),fontSize=11.sp,color=TelegramBlue,modifier=Modifier.padding(top=5.dp))
                            }
                            if(item.senderId==myId && chat.type=="direct"){
                                Row(Modifier.align(Alignment.End),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(3.dp)){
                                    Text(if(item.edited)"ویرایش شد" else "",fontSize=9.sp,color=Color.Gray)
                                    Text(if(item.readByPeer||item.delivered)"✓✓" else "✓",fontSize=11.sp,fontWeight=FontWeight.SemiBold,color=if(item.readByPeer)TelegramBlue else Color.Gray)
                                }
                            }
                        }
                    }
                        DropdownMenu(
                            expanded=menuExpanded,
                            onDismissRequest={menuExpanded=false},
                            modifier=Modifier.width(244.dp),
                            containerColor=Color.White,
                            tonalElevation=5.dp,
                            shadowElevation=12.dp,
                            shape=RoundedCornerShape(15.dp)
                        ){
                            Column(Modifier.fillMaxWidth().padding(top=5.dp,bottom=5.dp)){
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal=7.dp,vertical=5.dp),
                                    horizontalArrangement=Arrangement.SpaceEvenly,
                                    verticalAlignment=Alignment.CenterVertically
                                ){
                                    listOf("👍","❤️","😂","😮","😢","👏","🔥").forEach{emoji->
                                        Box(
                                            Modifier.size(32.dp).clip(CircleShape)
                                                .clickable{menuExpanded=false;onReact(item,emoji)},
                                            contentAlignment=Alignment.Center
                                        ){Text(emoji,fontSize=20.sp)}
                                    }
                                }
                                Divider(Modifier.padding(horizontal=10.dp),color=Color(0xFFE9EDF0),thickness=.7.dp)
                                @Composable fun MessageAction(icon:String,label:String,danger:Boolean=false,onClick:()->Unit){
                                    DropdownMenuItem(
                                        text={Text(label,fontSize=14.sp,color=if(danger)Color(0xFFE05252) else Color(0xFF263746),fontWeight=FontWeight.Medium)},
                                        leadingIcon={Text(icon,fontSize=18.sp,color=if(danger)Color(0xFFE05252) else Color(0xFF71808B))},
                                        onClick=onClick,
                                        contentPadding=PaddingValues(horizontal=15.dp,vertical=1.dp)
                                    )
                                }
                                if(item.type=="text"&&!item.deleted){
                                    MessageAction("▢","کپی"){
                                        menuExpanded=false
                                        chatContext.getSystemService(android.content.ClipboardManager::class.java)
                                            ?.setPrimaryClip(android.content.ClipData.newPlainText("message",item.body))
                                    }
                                    MessageAction("文","ترجمه"){menuExpanded=false;translatingItem=item;translationError="";translatedText=""}
                                }
                                MessageAction("↩","پاسخ"){menuExpanded=false;onReply(item)}
                                if(item.type=="text"&&!item.deleted)MessageAction("➦","هدایت"){menuExpanded=false;forwardingItem=item}
                                if(item.senderId==myId&&!item.deleted){
                                    Divider(Modifier.padding(horizontal=10.dp),color=Color(0xFFE9EDF0),thickness=.7.dp)
                                    MessageAction("✎","ویرایش"){menuExpanded=false;editing=item;editDraft=item.body}
                                    MessageAction("⌫","حذف برای همه",true){menuExpanded=false;onDelete(item)}
                                }
                            }
                        }
                    }
                }
            }
        }
        }
        StatusLine(status)
        Surface(
            modifier=Modifier.fillMaxWidth(),
            color=Color.White,
            shadowElevation=2.dp
        ){
            Column(
                Modifier.fillMaxWidth()
                    .animateContentSize(animationSpec=spring(dampingRatio=Spring.DampingRatioNoBouncy,stiffness=Spring.StiffnessMediumLow))
                    .padding(start=5.dp,end=5.dp,top=5.dp,bottom=4.dp)
            ){
                if(replyTarget!=null){
                    Row(
                        Modifier.fillMaxWidth().padding(start=7.dp,end=5.dp,bottom=7.dp),
                        verticalAlignment=Alignment.CenterVertically
                    ){
                        Box(Modifier.width(3.dp).height(36.dp).clip(RoundedCornerShape(3.dp)).background(TelegramBlue))
                        Column(Modifier.weight(1f).padding(start=9.dp)){
                            Text("پاسخ به",fontSize=12.sp,color=TelegramBlue,fontWeight=FontWeight.SemiBold)
                            Text(replyTarget.body.ifBlank{"پیام"} .take(90),fontSize=13.sp,color=Color(0xFF687782),maxLines=1)
                        }
                        IconButton(onClick={onReply(IopoMessage("","",""))},modifier=Modifier.size(32.dp)){
                            Icon(Icons.Default.Close,"لغو پاسخ",tint=Color(0xFF8A969F),modifier=Modifier.size(18.dp))
                        }
                    }
                }
                if(emojiPickerVisible){
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=8.dp, vertical=5.dp),
                        horizontalArrangement=Arrangement.spacedBy(8.dp),
                        verticalAlignment=Alignment.CenterVertically
                    ){
                        listOf("😀","😂","🥰","😍","😉","😊","😭","😎","👍","👎","❤️","🔥","👏","🎉","🙏","🤔","😮","😢").forEach{emoji->
                            Text(emoji,modifier=Modifier.clickable{draft += emoji}.padding(horizontal=3.dp,vertical=5.dp),fontSize=25.sp)
                        }
                    }
                }
                if(pendingAttachment!=null){
                    Surface(
                        Modifier.fillMaxWidth().padding(bottom=8.dp),
                        shape=RoundedCornerShape(15.dp),
                        color=Color(0xFFF1F3F5)
                    ){
                        Column(Modifier.padding(10.dp)){
                            Row(verticalAlignment=Alignment.CenterVertically){
                                Text("پیش‌نمایش پیوست",Modifier.weight(1f),fontWeight=FontWeight.SemiBold,color=Color(0xFF27343D))
                                IconButton(onClick={pendingAttachment=null;attachmentCaption=""},modifier=Modifier.size(34.dp)){Icon(Icons.Default.Close,"حذف")}
                            }
                            val previewMime=chatContext.contentResolver.getType(pendingAttachment!!)
                            when{
                                previewMime?.startsWith("image/")==true -> AsyncImage(model=pendingAttachment,contentDescription="پیش‌نمایش تصویر",modifier=Modifier.fillMaxWidth().heightIn(max=230.dp).clip(RoundedCornerShape(12.dp)),contentScale=androidx.compose.ui.layout.ContentScale.Fit)
                                previewMime?.startsWith("video/")==true -> AndroidView(factory={ctx->android.widget.VideoView(ctx).apply{
                                    setVideoURI(pendingAttachment)
                                    setMediaController(android.widget.MediaController(ctx).also{it.setAnchorView(this)})
                                    setOnPreparedListener{it.start()}
                                }},modifier=Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(12.dp)))
                                previewMime?.startsWith("audio/")==true -> Row(Modifier.fillMaxWidth().padding(vertical=18.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                                    Box(Modifier.size(52.dp).clip(CircleShape).background(Color(0xFFEAF3FC)),contentAlignment=Alignment.Center){Text("♫",fontSize=26.sp,color=TelegramBlue)}
                                    Column{Text("فایل صوتی آماده ارسال",fontWeight=FontWeight.SemiBold);Text(previewMime,fontSize=11.sp,color=Color.Gray)}
                                }
                                else -> Row(Modifier.fillMaxWidth().padding(vertical=14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                                    Text("📎",fontSize=28.sp);Column{Text("فایل آماده ارسال",fontWeight=FontWeight.SemiBold);Text(previewMime?: "نوع فایل نامشخص",fontSize=11.sp,color=Color.Gray)}
                                }
                            }
                            OutlinedTextField(value=attachmentCaption,onValueChange={attachmentCaption=it},modifier=Modifier.fillMaxWidth(),placeholder={Text("افزودن توضیح...")},maxLines=3)
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){
                                TextButton(onClick={pendingAttachment=null;attachmentCaption=""}){Text("لغو")}
                                TextButton(onClick={pendingAttachment?.let{onUpload(it,attachmentCaption)};pendingAttachment=null;attachmentCaption=""},enabled=!busy){Text("ارسال")}
                            }
                        }
                    }
                }
                if(isRecording){
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal=9.dp,vertical=5.dp),
                        verticalAlignment=Alignment.CenterVertically
                    ){
                        Text(
                            when{
                                voiceLocked -> "🔒 ضبط قفل شد"
                                voiceDragX < -70f -> "🗑 رها کن تا حذف شود"
                                voiceDragX > 70f -> "➤ رها کن تا ارسال شود"
                                else -> "● ${String.format(java.util.Locale.US,"%02d:%02d",voiceDurationSeconds/60,voiceDurationSeconds%60)}"
                            },
                            color=if(voiceDragX < -70f)MaterialTheme.colorScheme.error else TelegramBlue,
                            fontSize=12.sp,
                            fontWeight=FontWeight.SemiBold
                        )
                        AndroidView(factory={context->AudioWaveView(context).apply{setRecording(true);setLevel(voiceAmplitude)}},update={it.setRecording(isRecording);it.setLevel(voiceAmplitude)},modifier=Modifier.weight(1f).height(32.dp).padding(horizontal=8.dp))
                        if(voiceLocked){
                            TextButton(onClick={onCancelRecording();voiceLocked=false;voiceDragX=0f;voiceDragY=0f}){Text("🗑",color=MaterialTheme.colorScheme.error)}
                            TextButton(onClick={onToggleRecording();voiceLocked=false;voiceDragX=0f;voiceDragY=0f}){Text("➤ ارسال",color=TelegramBlue)}
                        }else TextButton(onClick={onCancelRecording();voiceLocked=false;voiceDragX=0f;voiceDragY=0f}){Text("لغو",color=TelegramBlue)}
                    }
                }
                Row(
                    Modifier.fillMaxWidth().heightIn(min=48.dp),
                    verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(3.dp)
                ){
                    Box{
                        IconButton(onClick={attachmentMenu=true},enabled=!busy,modifier=Modifier.size(42.dp)){
                            Icon(Icons.Default.AttachFile,"پیوست",tint=Color(0xFF707D87),modifier=Modifier.size(25.dp))
                        }

                    }
                    Row(
                        Modifier.weight(1f).defaultMinSize(minHeight=43.dp)
                            .clip(RoundedCornerShape(23.dp))
                            .background(Color(0xFFF1F3F5))
                            .padding(start=13.dp,end=5.dp),
                        verticalAlignment=Alignment.CenterVertically
                    ){
                        BasicTextField(
                            value=draft,
                            onValueChange={draft=it},
                            modifier=Modifier.weight(1f).padding(vertical=11.dp),
                            textStyle=LocalTextStyle.current.copy(fontSize=16.sp,color=Color(0xFF202124)),
                            cursorBrush=SolidColor(TelegramBlue),
                            minLines=1,
                            maxLines=5,
                            decorationBox={inner->
                                Box{
                                    if(draft.isEmpty())Text("پیام",fontSize=16.sp,color=Color(0xFF8A969F))
                                    inner()
                                }
                            }
                        )
                        Text(
                            "☺",
                            modifier=Modifier.clickable{emojiPickerVisible=!emojiPickerVisible}.padding(horizontal=7.dp,vertical=5.dp),
                            fontSize=23.sp,
                            color=if(emojiPickerVisible)TelegramBlue else Color(0xFF8A969F)
                        )
                    }
                    IconButton(
                        onClick={
                            if(draft.isNotBlank()){onSend(draft,silentSend);draft=""}
                            else if(voiceLocked){onToggleRecording();voiceLocked=false;voiceDragX=0f;voiceDragY=0f}
                        },
                        enabled=!busy,
                        modifier=Modifier.size(46.dp).pointerInput(draft,busy){
                            detectDragGesturesAfterLongPress(
                                onDragStart={if(!busy&&draft.isBlank()&&!isRecording){voiceLocked=false;voiceDragX=0f;voiceDragY=0f;onToggleRecording()}},
                                onDragEnd={if(latestRecording&&!latestVoiceLocked){if(voiceDragX < -90f)onCancelRecording() else onToggleRecording()};voiceDragX=0f;voiceDragY=0f},
                                onDragCancel={if(latestRecording&&!latestVoiceLocked)onCancelRecording();voiceDragX=0f;voiceDragY=0f},
                                onDrag={change,amount->change.consume();voiceDragX+=amount.x;voiceDragY+=amount.y;if(voiceDragY < -85f)voiceLocked=true}
                            )
                        }
                    ){
                        Surface(
                            shape=CircleShape,
                            color=if(voiceLocked)Color(0xFF20A56B) else TelegramBlue,
                            modifier=Modifier.size(43.dp)
                        ){
                            Box(contentAlignment=Alignment.Center){
                                Icon(
                                    if(draft.isNotBlank())Icons.Filled.Send else Icons.Default.Mic,
                                    contentDescription=if(draft.isNotBlank())"ارسال پیام" else "برای ضبط نگه دار",
                                    tint=Color.White
                                )
                            }
                        }
                    }
                }
                if(speechStatus.isNotBlank())Text(speechStatus,Modifier.fillMaxWidth().padding(horizontal=8.dp).padding(top=3.dp),fontSize=11.sp,color=TelegramBlue)
            }
        }
    }
    if(attachmentMenu){
        ModalBottomSheet(
            onDismissRequest={attachmentMenu=false},
            sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),
            containerColor=Color.White,
            dragHandle={BottomSheetDefaults.DragHandle(color=Color(0xFFD5DDE3))}
        ){
            Column(Modifier.fillMaxWidth().padding(start=18.dp,end=18.dp,bottom=28.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
                Text("ارسال پیوست",fontSize=19.sp,fontWeight=FontWeight.Bold,color=Color(0xFF202124))
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(Color(0xFFEAF3FC)).clickable{attachmentMenu=false;imagePicker.launch(arrayOf("image/*","video/*"))}.padding(14.dp),horizontalAlignment=Alignment.CenterHorizontally){
                        Text("▧",fontSize=30.sp,color=TelegramBlue);Text("گالری",fontWeight=FontWeight.SemiBold,color=Color(0xFF202124));Text("عکس و ویدیو",fontSize=11.sp,color=Color.Gray)
                    }
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(Color(0xFFEAF3FC)).clickable{attachmentMenu=false;musicPicker.launch(arrayOf("audio/*"))}.padding(14.dp),horizontalAlignment=Alignment.CenterHorizontally){
                        Text("♫",fontSize=30.sp,color=TelegramBlue);Text("موسیقی",fontWeight=FontWeight.SemiBold,color=Color(0xFF202124));Text("فایل صوتی",fontSize=11.sp,color=Color.Gray)
                    }
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(Color(0xFFF1F3F5)).clickable{attachmentMenu=false;filePicker.launch(arrayOf("*/*"))}.padding(14.dp),horizontalAlignment=Alignment.CenterHorizontally){
                        Text("📎",fontSize=30.sp);Text("فایل",fontWeight=FontWeight.SemiBold,color=Color(0xFF202124));Text("سند و سایر فایل‌ها",fontSize=11.sp,color=Color.Gray)
                    }
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(Color(0xFFF1F3F5)).clickable{attachmentMenu=false;onShareLocation()}.padding(14.dp),horizontalAlignment=Alignment.CenterHorizontally){
                        Text("⌖",fontSize=30.sp,color=TelegramBlue);Text("موقعیت",fontWeight=FontWeight.SemiBold,color=Color(0xFF202124));Text("ارسال مکان",fontSize=11.sp,color=Color.Gray)
                    }
                }
            }
        }
    }
    if(groupInfoVisible && chat.type=="group"){
        AlertDialog(
            onDismissRequest={groupInfoVisible=false},
            title={Text("اطلاعات گروه",fontWeight=FontWeight.Bold,color=TelegramBlue)},
            text={Column(Modifier.heightIn(max=430.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text(chat.title,fontSize=18.sp,fontWeight=FontWeight.Bold)
                Text(if(chat.description.isBlank())"هنوز معرفی‌ای برای این گروه نوشته نشده." else chat.description,color=Color.DarkGray)
                Text("اعضا: ${groupMembers.size}",color=TelegramBlue,fontWeight=FontWeight.SemiBold)
                groupMembers.forEach{member->
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        Text(member.displayName.ifBlank{member.username.ifBlank{"کاربر"}},Modifier.weight(1f))
                        Text(when(member.role){"owner"->"سازنده";"admin"->"مدیر";else->"عضو"},fontSize=11.sp,color=TelegramBlue)
                        if(member.online)Text("  آنلاین",fontSize=10.sp,color=Color(0xFF168A55))
                    }
                }
                if(groupMembers.any{it.userId==myId&&(it.role=="owner"||it.role=="admin")}){
                    OutlinedButton(onClick={groupInfoVisible=false;editingGroupBio=true},modifier=Modifier.fillMaxWidth()){Text("ویرایش معرفی گروه")}
                }
            }},
            confirmButton={TextButton(onClick={groupInfoVisible=false}){Text("بستن")}}
        )
    }
    if(editingGroupBio){
        AlertDialog(
            onDismissRequest={editingGroupBio=false},
            title={Text("معرفی گروه")},
            text={OutlinedTextField(value=groupBioDraft,onValueChange={if(it.length<=500)groupBioDraft=it},label={Text("دربارهٔ گروه")},minLines=3,maxLines=5,supportingText={Text("${groupBioDraft.length}/500")})},
            confirmButton={TextButton(enabled=!busy,onClick={onUpdateGroupDescription(groupBioDraft);editingGroupBio=false}){Text("ذخیره")}},
            dismissButton={TextButton(onClick={editingGroupBio=false}){Text("لغو")}}
        )
    }
    if(expandedText!=null){
        AlertDialog(
            onDismissRequest={expandedText=null},
            title={Text("متن پیام")},
            text={Text(expandedText!!.body)},
            confirmButton={TextButton(onClick={expandedText=null}){Text("بستن")}}
        )
    }
    if(scheduleDialog){
        AlertDialog(
            onDismissRequest={scheduleDialog=false},title={Text("زمان‌بندی پیام")},
            text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("تاریخ و ساعت را به وقت دستگاه وارد کن.")
                OutlinedTextField(scheduleDate,{scheduleDate=it},singleLine=true,label={Text("تاریخ (YYYY-MM-DD)")})
                OutlinedTextField(scheduleTime,{scheduleTime=it},singleLine=true,label={Text("ساعت (HH:MM)")})
                Row(verticalAlignment=Alignment.CenterVertically){Checkbox(checked=silentSend,onCheckedChange={silentSend=it});Text("ارسال بی‌صدا")}
            }},
            confirmButton={TextButton(onClick={try{
                val local=java.time.LocalDateTime.parse("${scheduleDate}T${scheduleTime}:00")
                onSchedule(draft,local.atZone(java.time.ZoneId.systemDefault()).toInstant().toString(),silentSend)
                draft="";scheduleDialog=false
            }catch(_:Exception){translationError="تاریخ یا ساعت معتبر نیست."}},enabled=draft.isNotBlank()&&!busy){Text("ثبت زمان‌بندی")}},
            dismissButton={TextButton(onClick={scheduleDialog=false}){Text("لغو")}}
        )
    }
    if(translatingItem!=null){
        AlertDialog(
            onDismissRequest={if(!translationBusy)translatingItem=null},
            title={Text("ترجمه پیام")},
            text={
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text("کد زبان مقصد را وارد کن؛ مثل fa، en، de، tr یا ar.")
                    OutlinedTextField(targetLanguage,{targetLanguage=it.trim().lowercase()},singleLine=true,label={Text("کد زبان مقصد")})
                    if(translationBusy)Text("در حال آماده‌سازی زبان و ترجمه…")
                    if(translationError.isNotBlank())Text(translationError,color=MaterialTheme.colorScheme.error)
                    if(translatedText.isNotBlank())Text(translatedText)
                }
            },
            confirmButton={
                TextButton(enabled=!translationBusy&&targetLanguage.matches(Regex("[a-z]{2,3}")),onClick={
                    val sourceText=translatingItem?.body.orEmpty()
                    translationBusy=true;translationError=""
                    LanguageIdentification.getClient().identifyLanguage(sourceText)
                        .addOnSuccessListener{source->
                            if(source=="und"){
                                translationBusy=false;translationError="زبان پیام تشخیص داده نشد."
                            }else{
                                val translator=Translation.getClient(
                                    TranslatorOptions.Builder().setSourceLanguage(source).setTargetLanguage(targetLanguage).build()
                                )
                                translator.downloadModelIfNeeded()
                                    .addOnSuccessListener{
                                        translator.translate(sourceText).addOnSuccessListener{result->
                                            translatedText=result;translationBusy=false;translator.close()
                                        }.addOnFailureListener{err->
                                            translationError=err.localizedMessage?: "ترجمه ناموفق بود";translationBusy=false;translator.close()
                                        }
                                    }.addOnFailureListener{err->
                                        translationError="دریافت بسته زبان ناموفق بود: "+(err.localizedMessage?: "خطا")
                                        translationBusy=false;translator.close()
                                    }
                            }
                        }.addOnFailureListener{err->
                            translationError=err.localizedMessage?: "تشخیص زبان ناموفق بود";translationBusy=false
                        }
                }){Text("ترجمه")}
            },
            dismissButton={TextButton(enabled=!translationBusy,onClick={translatingItem=null}){Text("بستن")}}
        )
    }
    if(editing!=null){
        AlertDialog(
            onDismissRequest={editing=null},
            title={Text("ویرایش پیام")},
            text={OutlinedTextField(editDraft,{editDraft=it},label={Text("متن پیام")})},
            confirmButton={TextButton(onClick={editing?.let{onEdit(it,editDraft)};editing=null}){Text("ذخیره")}},
            dismissButton={TextButton(onClick={editing=null}){Text("لغو")}}
        )
    }
    if(memberDialog){
        AlertDialog(
            onDismissRequest={memberDialog=false},
            title={Text("افزودن عضو به گروه")},
            text={OutlinedTextField(memberUsername,{memberUsername=it},singleLine=true,label={Text("نام کاربری")})},
            confirmButton={TextButton(onClick={onAddGroupMember(memberUsername);memberUsername="";memberDialog=false}){Text("افزودن")}},
            dismissButton={TextButton(onClick={memberDialog=false}){Text("لغو")}}
        )
    }
    if(reportDialog){
        AlertDialog(
            onDismissRequest={reportDialog=false},
            title={Text("گزارش کاربر")},
            text={
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                    OutlinedTextField(reportReason,{reportReason=it},singleLine=true,label={Text("دلیل گزارش")})
                    OutlinedTextField(reportDetails,{reportDetails=it},label={Text("توضیحات (اختیاری)")},minLines=2)
                }
            },
            confirmButton={TextButton(onClick={onReportPeer(reportReason,reportDetails);reportDetails="";reportDialog=false}){Text("ارسال گزارش")}},
            dismissButton={TextButton(onClick={reportDialog=false}){Text("لغو")}}
        )
    }
    if(forwardingItem!=null){
        AlertDialog(
            onDismissRequest={forwardingItem=null},
            title={Text("انتخاب گفتگو برای هدایت")},
            text={
                LazyColumn(Modifier.heightIn(max=360.dp)){
                    items(availableChats.filter{it.id!=chat.id},key={it.id}){target->
                        TextButton(onClick={forwardingItem?.let{onForward(it,target)};forwardingItem=null},modifier=Modifier.fillMaxWidth()){
                            Text(target.title,modifier=Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton={TextButton(onClick={forwardingItem=null}){Text("لغو")}}
        )
    }
    if(groupDialog){
        val role=groupMembers.firstOrNull{it.userId==myId}?.role.orEmpty()
        val canManage=role=="owner"||role=="admin"
        AlertDialog(
            onDismissRequest={groupDialog=false},
            title={Text("اعضای گروه ("+groupMembers.size+")")},
            text={
                LazyColumn(Modifier.heightIn(max=360.dp)){
                    items(groupMembers,key={it.userId}){member->
                        Row(Modifier.fillMaxWidth().padding(vertical=7.dp),verticalAlignment=Alignment.CenterVertically){
                            Column(Modifier.weight(1f)){
                                Text(member.displayName.ifBlank{member.username},fontWeight=FontWeight.SemiBold)
                                Text("@"+member.username+" · "+member.role+" · "+if(member.online)"آنلاین" else "آفلاین",fontSize=11.sp,color=if(member.online)Color(0xFF16834A) else Color.Gray)
                            }
                            if(canManage&&member.userId!=myId&&member.role!="owner"){
                                Column(horizontalAlignment=Alignment.End){
                                    TextButton(onClick={onSetGroupMemberRole(member.userId,if(member.role=="admin")"member" else "admin")}){
                                        Text(if(member.role=="admin")"برداشتن مدیریت" else "مدیر کردن")
                                    }
                                    TextButton(onClick={onRemoveGroupMember(member.userId)}){Text("حذف")}
                                }
                            }
                        }
                    }
                }
            },
            confirmButton={TextButton(onClick={groupDialog=false}){Text("بستن")}}
        )
    }
}

@Composable
private fun SettingsView(
    settings:IopoSettings,status:String,busy:Boolean,phone:String,displayName:String,avatar:String,
    onSave:(IopoSettings)->Unit,onClearCache:()->Unit,onBack:()->Unit,onOpenProfile:()->Unit,onLogout:()->Unit
){
    var page by remember{mutableStateOf("")}
    val context=LocalContext.current
    val ink=Color(0xFF222222)
    val muted=Color(0xFF707579)
    val blue=Color(0xFF3390EC)
    val groups=listOf(
        "حساب کاربری" to listOf(Triple("👤","اطلاعات حساب","پروفایل و شماره تلفن")),
        "تنظیمات" to listOf(
            Triple("🔔","اعلان‌ها","پیام‌ها و تماس‌ها"),
            Triple("🔒","حریم خصوصی","نمایش شماره و اطلاعات حساب"),
            Triple("🎨","ظاهر برنامه","حالت روشن و تاریک")
        ),
        "گفتگوها" to listOf(
            Triple("🗂","پوشه گفتگوها","مرتب‌سازی گفتگوها"),
            Triple("🖼","پس‌زمینه گفتگوها","پس‌زمینه صفحه چت")
        ),
        "داده‌ها و ذخیره‌سازی" to listOf(
            Triple("💾","داده‌ها و ذخیره‌سازی","دانلود خودکار و حافظه موقت"),
            Triple("🔋","ذخیره باتری","فعالیت‌های پس‌زمینه")
        )
    )
    Column(Modifier.fillMaxSize().background(Color(0xFFF0F1F4))){
        Row(Modifier.fillMaxWidth().height(54.dp).background(Color(0xFFF0F1F4)).padding(horizontal=4.dp),verticalAlignment=Alignment.CenterVertically){
            IconButton(onClick={if(page.isNotBlank())page="" else onBack()}){
                Icon(Icons.Default.ArrowBack,contentDescription="بازگشت",tint=ink)
            }
            Text(if(page.isBlank())"تنظیمات" else page,color=ink,fontSize=20.sp,fontWeight=FontWeight.SemiBold)
        }
        if(page.isBlank()){
            LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=24.dp)){
                item{
                    Column(Modifier.fillMaxWidth().padding(top=10.dp,bottom=8.dp).clickable(onClick=onOpenProfile).padding(vertical=10.dp),
                        horizontalAlignment=Alignment.CenterHorizontally){
                        Box(Modifier.size(104.dp).clip(CircleShape).background(Color(0xFFE7DDF8)),contentAlignment=Alignment.Center){
                            if(avatar.isNotBlank()) AsyncImage(model=avatar,contentDescription="عکس پروفایل",modifier=Modifier.fillMaxSize().clip(CircleShape),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
                            else Text(displayName.trim().firstOrNull()?.uppercase()?: "V",fontSize=38.sp,fontWeight=FontWeight.SemiBold,color=blue)
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(displayName.ifBlank{"حساب کاربری"},fontSize=21.sp,fontWeight=FontWeight.Bold,color=ink)
                        Text(phone.ifBlank{"ویرایش نام، شماره و تصویر پروفایل"},fontSize=14.sp,color=muted)
                    }
                }
                item{
                    Text("تنظیمات vlachat",Modifier.fillMaxWidth().padding(start=16.dp,top=10.dp,bottom=8.dp),fontSize=17.sp,fontWeight=FontWeight.Bold,color=ink)
                }
                groups.drop(1).forEach{(heading,entries)->
                    item{
                        Text(heading,Modifier.fillMaxWidth().padding(start=16.dp,top=17.dp,bottom=7.dp),fontSize=14.sp,color=blue,fontWeight=FontWeight.Medium)
                    }
                    items(entries){entry->
                        Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=2.dp).clip(RoundedCornerShape(17.dp)).background(Color.White).clickable{page=entry.second}
                            .padding(horizontal=16.dp,vertical=13.dp),verticalAlignment=Alignment.CenterVertically){
                            Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(when(entry.second){ "حریم خصوصی"->Color(0xFFE2F5E8); "اعلان‌ها"->Color(0xFFFFE6E9); "ظاهر برنامه"->Color(0xFFFFF0D8); "داده‌ها و ذخیره‌سازی"->Color(0xFFE4F0FF); "ذخیره باتری"->Color(0xFFE5F5E7); else->Color(0xFFEAF3FC) }),contentAlignment=Alignment.Center){
                                Text(entry.first,fontSize=19.sp)
                            }
                            Column(Modifier.weight(1f).padding(start=14.dp)){
                                Text(entry.second,fontSize=16.sp,color=ink)
                                Text(entry.third,fontSize=12.sp,color=muted)
                            }
                            Text("›",fontSize=25.sp,color=Color(0xFF9AA5AF))
                        }
                        Divider(color=Color(0xFFECEFF1),thickness=.7.dp,modifier=Modifier.padding(start=68.dp))
                    }
                }
                item{
                    Spacer(Modifier.height(9.dp))
                    Row(Modifier.fillMaxWidth().background(Color.White).clickable{page="خروج از حساب"}.padding(horizontal=16.dp,vertical=15.dp),verticalAlignment=Alignment.CenterVertically){
                        Text("↪",fontSize=22.sp,color=Color(0xFFE05252),modifier=Modifier.width(38.dp))
                        Text("خروج از حساب",fontSize=16.sp,color=Color(0xFFE05252),modifier=Modifier.weight(1f))
                        Text("›",fontSize=25.sp,color=muted)
                    }
                    StatusLine(if(busy)"در حال ذخیره…" else status)
                }
            }
        }else{
            Column(Modifier.fillMaxSize().background(Color.White).verticalScroll(rememberScrollState()).padding(horizontal=16.dp,vertical=16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                when(page){
                    "حریم خصوصی"->{
                        Text("شماره تلفن",fontWeight=FontWeight.SemiBold,color=blue)
                        Text("شماره تلفن به‌صورت پیش‌فرض خصوصی است. با فعال‌کردن این گزینه، فقط افرادی که از قبل گفتگوی دونفره با تو دارند می‌توانند شماره‌ات را ببینند.",color=muted,fontSize=13.sp)
                        SettingSwitch("نمایش شماره برای مخاطبان گفتگوی دونفره",settings.phonePublic){onSave(settings.copy(phonePublic=it))}
                        Text("شماره در فهرست عمومی نمایش داده نمی‌شود.",fontSize=12.sp,color=muted)
                    }
                    "اعلان‌ها"->{
                        Text("اعلان‌ها و صداها",fontWeight=FontWeight.SemiBold,color=blue)
                        SettingSwitch("اعلان پیام‌های جدید",settings.notifyMessages){onSave(settings.copy(notifyMessages=it))}
                        SettingSwitch("اعلان تماس‌ها",settings.notifyCalls){onSave(settings.copy(notifyCalls=it))}
                        SettingSwitch("اجازه دریافت تماس",settings.allowCalls){onSave(settings.copy(allowCalls=it))}
                        Text("اعلان سیستمی در پس‌زمینه به سرویس اعلان پوش نیاز دارد.",fontSize=12.sp,color=muted)
                    }
                    "ظاهر برنامه"->{
                        Text("ظاهر",fontWeight=FontWeight.SemiBold,color=blue)
                        SettingSwitch("حالت تیره",settings.darkMode){onSave(settings.copy(darkMode=it))}
                    }
                    "پوشه گفتگوها"->{
                        Text("پوشه‌ها",fontWeight=FontWeight.SemiBold,color=blue)
                        SettingSwitch("نمایش دسته‌بندی گفتگوها",settings.chatFoldersEnabled){onSave(settings.copy(chatFoldersEnabled=it))}
                        Text("فیلترهای خصوصی و گروه‌ها در فهرست گفتگوها در دسترس‌اند.",fontSize=12.sp,color=muted)
                    }
                    "داده‌ها و ذخیره‌سازی"->{
                        Text("مصرف داده",fontWeight=FontWeight.SemiBold,color=blue)
                        SettingSwitch("دانلود خودکار با اینترنت همراه و وای‌فای",settings.autoDownload){onSave(settings.copy(autoDownload=it))}
                        val cacheBytes=(context.cacheDir.walkTopDown().filter{it.isFile}.sumOf{it.length()}+(context.externalCacheDir?.walkTopDown()?.filter{it.isFile}?.sumOf{it.length()}?:0L))
                        Text("حافظه موقت: "+android.text.format.Formatter.formatShortFileSize(context,cacheBytes),fontWeight=FontWeight.SemiBold,color=ink)
                        OutlinedButton(onClick=onClearCache,modifier=Modifier.fillMaxWidth()){Text("پاک‌کردن حافظه موقت")}
                        Text("فایل‌های دانلودشده در پوشه Downloads/vlachat با پاک‌کردن حافظه موقت حذف نمی‌شوند.",fontSize=12.sp,color=muted)
                    }
                    "پس‌زمینه گفتگوها"->{
                        Text("پس‌زمینه گفتگو",fontWeight=FontWeight.SemiBold,color=blue)
                        listOf("white" to "سفید ساده","dark" to "تیره","purple" to "پیش‌فرض").forEach{(key,label)->
                            Row(Modifier.fillMaxWidth().clickable{onSave(settings.copy(chatWallpaper=key))}.padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically){
                                RadioButton(selected=settings.chatWallpaper==key,onClick={onSave(settings.copy(chatWallpaper=key))})
                                Text(label,color=ink)
                            }
                        }
                    }
                    "ذخیره باتری"->{
                        Text("ذخیره باتری",fontWeight=FontWeight.SemiBold,color=blue)
                        SettingSwitch("حالت ذخیره باتری",settings.batterySaver){onSave(settings.copy(batterySaver=it))}
                        Text("با روشن‌شدن این گزینه، اتصال لحظه‌ای هنگام خارج‌شدن از برنامه متوقف می‌شود و با برگشتن دوباره وصل می‌شود.",fontSize=12.sp,color=muted)
                    }
                    "خروج از حساب"->{
                        Text("از حساب vlachat خارج می‌شوی و نشست این دستگاه پاک می‌شود.",color=ink)
                        Button(onClick=onLogout,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Color(0xFFE05252))){Text("خروج از حساب")}
                    }
                }
                StatusLine(if(busy)"در حال ذخیره…" else status)
            }
        }
    }
}
@Composable
private fun SettingSwitch(label:String,checked:Boolean,onChange:(Boolean)->Unit){
    Row(Modifier.fillMaxWidth().padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically){
        Text(label,Modifier.weight(1f),color=Color(0xFF27313B),fontSize=14.sp)
        Switch(checked=checked,onCheckedChange=onChange)
    }
}

@Composable
private fun NotificationsView(
    items:List<IopoNotification>,onOpen:(IopoNotification)->Unit,onBack:()->Unit
){
    Column(Modifier.fillMaxSize()){
        Row(Modifier.fillMaxWidth().background(Purple).padding(16.dp),verticalAlignment=Alignment.CenterVertically){
            TextButton(onClick=onBack){Text("بازگشت",color=Color.White)}
            Text("اعلان‌ها",color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Bold)
        }
        if(items.isEmpty())Text("فعلاً اعلانی نداری.",Modifier.padding(20.dp),color=Color.Gray)
        LazyColumn(Modifier.fillMaxSize().padding(12.dp)){
            items(items){notice->
                Card(Modifier.fillMaxWidth().padding(vertical=5.dp).clickable{onOpen(notice)},
                    colors=CardDefaults.cardColors(containerColor=if(notice.read)Color.White else Pale)){
                    Column(Modifier.padding(14.dp)){
                        Text(notice.type.replace("_"," "),fontWeight=FontWeight.Bold)
                        Text(notice.preview)
                        Text(if(notice.read)"خوانده‌شده" else "جدید",fontSize=11.sp,color=Purple)
                    }
                }
            }
        }
    }
}

@Composable
private fun CallView(
    manager:WebRtcCallManager,video:Boolean,status:String,micEnabled:Boolean,cameraEnabled:Boolean,speakerEnabled:Boolean,
    onToggleMic:()->Unit,onToggleCamera:()->Unit,onToggleSpeaker:()->Unit,onEnd:()->Unit
){
    val panel=Color(0xFF17212B)
    val muted=Color(0xFF8A9AA8)
    Column(Modifier.fillMaxSize().background(if(video)Color.Black else panel)){
        Box(Modifier.weight(1f).fillMaxWidth()){
            if(video){
                AndroidView(
                    factory={context->
                        SurfaceViewRenderer(context).apply{
                            init(manager.eglBase.eglBaseContext,null)
                            setEnableHardwareScaler(true)
                            manager.attachRemoteRenderer(this)
                        }
                    },
                    modifier=Modifier.fillMaxSize(),
                    onRelease={it.release()}
                )
                AndroidView(
                    factory={context->
                        SurfaceViewRenderer(context).apply{
                            init(manager.eglBase.eglBaseContext,null)
                            setEnableHardwareScaler(true)
                            setMirror(true)
                            manager.attachLocalRenderer(this)
                        }
                    },
                    modifier=Modifier.align(Alignment.TopEnd).padding(14.dp).size(width=104.dp,height=148.dp).clip(RoundedCornerShape(16.dp)),
                    onRelease={it.release()}
                )
                Surface(
                    modifier=Modifier.align(Alignment.TopStart).padding(14.dp),
                    color=Color.Black.copy(alpha=.42f),shape=RoundedCornerShape(18.dp)
                ){
                    Row(Modifier.padding(horizontal=13.dp,vertical=9.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        Box(Modifier.size(7.dp).background(Color(0xFF4CAF50),CircleShape))
                        Text(status, color=Color.White,fontSize=12.sp,maxLines=2)
                    }
                }
            }else{
                Column(
                    Modifier.fillMaxSize().padding(horizontal=28.dp),
                    horizontalAlignment=Alignment.CenterHorizontally,
                    verticalArrangement=Arrangement.Center
                ){
                    Surface(
                        modifier=Modifier.size(124.dp),
                        shape=CircleShape,
                        color=Color(0xFF2B5278)
                    ){
                        Box(contentAlignment=Alignment.Center){
                            Text("v",color=Color.White,fontSize=66.sp,fontWeight=FontWeight.Light)
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                    Text("تماس صوتی",color=Color.White,fontSize=23.sp,fontWeight=FontWeight.SemiBold)
                    Spacer(Modifier.height(9.dp))
                    Text(status,color=muted,fontSize=14.sp,textAlign=TextAlign.Center)
                }
            }
            if(video){
                Row(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .background(Color.Black.copy(alpha=.42f))
                        .padding(horizontal=12.dp,vertical=9.dp),
                    horizontalArrangement=Arrangement.SpaceEvenly,
                    verticalAlignment=Alignment.CenterVertically
                ){
                    CallControl(if(micEnabled)"🎙" else "🔇",if(micEnabled)"میکروفون" else "بی‌صدا",onToggleMic)
                    CallControl(if(speakerEnabled)"🔊" else "🔈","بلندگو",onToggleSpeaker)
                    CallControl(if(cameraEnabled)"▣" else "⊘","دوربین",onToggleCamera)
                    CallControl("✕","پایان",onEnd,Color(0xFFE53935))
                }
            }
        }
        if(!video){
            Column(
                Modifier.fillMaxWidth().background(panel).padding(start=20.dp,end=20.dp,top=18.dp,bottom=28.dp),
                horizontalAlignment=Alignment.CenterHorizontally,
                verticalArrangement=Arrangement.spacedBy(18.dp)
            ){
                Text("vlachat",color=Color.White.copy(alpha=.55f),fontSize=12.sp)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically){
                    CallControl(if(micEnabled)"🎙" else "🔇",if(micEnabled)"میکروفون" else "بی‌صدا",onToggleMic)
                    CallControl(if(speakerEnabled)"🔊" else "🔈","بلندگو",onToggleSpeaker)
                    CallControl("✕","پایان",onEnd,Color(0xFFE53935))
                }
            }
        }
    }
}

@Composable
private fun CallControl(symbol:String,label:String,onClick:()->Unit,color:Color=Color(0xFF263746)){
    Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(7.dp)){
        Surface(
            modifier=Modifier.size(58.dp).clickable(onClick=onClick),
            shape=CircleShape,color=color
        ){
            Box(contentAlignment=Alignment.Center){
                Text(symbol,color=Color.White,fontSize=23.sp,fontWeight=FontWeight.Medium)
            }
        }
        Text(label,color=Color.White.copy(alpha=.88f),fontSize=11.sp,maxLines=1)
    }
}

@Composable
private fun MediaPreviewDialog(url:String,mime:String,title:String,onDismiss:()->Unit){
    val isAudio=mime.startsWith("audio/")
    val isVideo=mime.startsWith("video/")
    if(isAudio){
        val player=remember(url){MediaPlayer()}
        var ready by remember(url){mutableStateOf(false)}
        var playing by remember(url){mutableStateOf(false)}
        var duration by remember(url){mutableIntStateOf(0)}
        var position by remember(url){mutableIntStateOf(0)}
        var failed by remember(url){mutableStateOf(false)}
        var speed by remember(url){mutableFloatStateOf(1f)}
        DisposableEffect(url){
            try{
                player.setDataSource(url)
                player.setOnPreparedListener{mp->duration=mp.duration.coerceAtLeast(0);ready=true}
                player.setOnCompletionListener{playing=false;position=duration}
                player.setOnErrorListener{_,_,_->failed=true;true}
                player.prepareAsync()
            }catch(_:Exception){failed=true}
            onDispose{try{player.stop()}catch(_:Exception){};try{player.release()}catch(_:Exception){}}
        }
        LaunchedEffect(playing,ready){
            while(playing&&ready){
                position=player.currentPosition.coerceAtLeast(0)
                delay(250)
            }
        }
        AlertDialog(
            onDismissRequest=onDismiss,
            title={Text(title.ifBlank{"پیام صوتی"},fontWeight=FontWeight.Bold,color=Purple)},
            text={Column(
                Modifier.fillMaxWidth().padding(vertical=4.dp),
                verticalArrangement=Arrangement.spacedBy(13.dp),
                horizontalAlignment=Alignment.CenterHorizontally
            ){
                Text(if(failed)"پخش این فایل ممکن نشد." else if(!ready)"در حال آماده‌سازی صدا…" else "پیام صوتی",color=Color(0xFF657786),fontSize=13.sp)
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                    Surface(
                        modifier=Modifier.size(54.dp).clickable(enabled=ready&&!failed){
                            if(playing){player.pause();playing=false}
                            else{if(position>=duration&&duration>0)player.seekTo(0);player.start();playing=true}
                        },
                        shape=CircleShape,color=TelegramBlue
                    ){
                        Box(contentAlignment=Alignment.Center){
                            Text(if(playing)"Ⅱ" else "▶",color=Color.White,fontSize=24.sp,fontWeight=FontWeight.Bold)
                        }
                    }
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(7.dp)){
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                            Text(String.format(java.util.Locale.US,"%02d:%02d",position/60000,(position/1000)%60),fontSize=12.sp,color=Color(0xFF657786))
                            Text(String.format(java.util.Locale.US,"%02d:%02d",duration/60000,(duration/1000)%60),fontSize=12.sp,color=Color(0xFF657786))
                        }
                        LinearProgressIndicator(
                            progress={if(duration>0)(position.toFloat()/duration).coerceIn(0f,1f) else 0f},
                            modifier=Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(8.dp)),
                            color=TelegramBlue,trackColor=Color(0xFFDCE5EC)
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End,verticalAlignment=Alignment.CenterVertically){
                    TextButton(onClick={
                        speed=when(speed){1f->1.5f;1.5f->2f;else->1f}
                        if(Build.VERSION.SDK_INT>=23)runCatching{player.playbackParams=player.playbackParams.setSpeed(speed)}
                    },enabled=ready&&!failed){
                        Text("${speed}x",color=TelegramBlue,fontWeight=FontWeight.SemiBold)
                    }
                }
            }},
            confirmButton={TextButton(onClick=onDismiss){Text("بستن")}}
        )
    }else{
        Dialog(onDismissRequest=onDismiss,properties=DialogProperties(usePlatformDefaultWidth=false)){
            Column(Modifier.fillMaxSize().background(Color.Black),verticalArrangement=Arrangement.Center){
                Row(Modifier.fillMaxWidth().padding(8.dp),verticalAlignment=Alignment.CenterVertically){
                    Text(title,Modifier.weight(1f),color=Color.White,maxLines=1)
                    TextButton(onClick=onDismiss){Text("بستن",color=Color.White)}
                }
                if(isVideo){
                    AndroidView(factory={ctx->android.widget.VideoView(ctx).apply{
                        setVideoURI(Uri.parse(url))
                        setMediaController(android.widget.MediaController(ctx).also{it.setAnchorView(this)})
                        setOnPreparedListener{it.start()}
                    }},modifier=Modifier.fillMaxWidth().weight(1f))
                }else{
                    AsyncImage(model=url,contentDescription=title,modifier=Modifier.fillMaxWidth().weight(1f),contentScale=androidx.compose.ui.layout.ContentScale.Fit)
                }
            }
        }
    }
}

@Composable
private fun StatusLine(text:String){
    if(text.isNotBlank())Surface(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=6.dp),shape=RoundedCornerShape(14.dp),color=PurpleBg){
        Text(text,Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=11.dp),color=PurpleDark,fontSize=14.sp,fontWeight=FontWeight.Medium)
    }
}

@Composable
private fun CenterText(text:String){
    Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){
        Column(horizontalAlignment=Alignment.CenterHorizontally){
            CircularProgressIndicator(color=Purple)
            Spacer(Modifier.height(12.dp))
            Text(text)
        }
    }
}


@Composable
private fun VlaBottomBar(selected:String,onChats:()->Unit,onShowcase:()->Unit,onSettings:()->Unit){
    AndroidView(
        modifier=Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=12.dp).height(68.dp),
        factory={context->
            LayoutInflater.from(context).inflate(R.layout.view_glass_bottom_nav,null,false).also { view ->
                GlassBottomNavigation.bind(view,selected,object:GlassBottomNavigation.Actions{
                    override fun onChats()=onChats()
                    override fun onShowcase()=onShowcase()
                    override fun onSettings()=onSettings()
                })
            }
        },
        update={view->
            GlassBottomNavigation.bind(view,selected,object:GlassBottomNavigation.Actions{
                override fun onChats()=onChats()
                override fun onShowcase()=onShowcase()
                override fun onSettings()=onSettings()
            })
        }
    )
}

@Composable
private fun ShowcaseView(
    posts:List<IopoShowcasePost>,status:String,busy:Boolean,
    onPublish:(String,String,Uri?)->Unit,onLike:(IopoShowcasePost)->Unit,onSave:(IopoShowcasePost)->Unit,
    onDelete:(IopoShowcasePost)->Unit,onComments:(IopoShowcasePost)->Unit,
    selected:String?,comments:List<IopoShowcaseComment>,onAddComment:(String,String?)->Unit,
    onBack:()->Unit,onCloseComments:()->Unit,myUserId:String,displayName:String,avatar:String,
    onEditProfile:()->Unit,onChats:()->Unit,onSettings:()->Unit
){
    var compose by remember{mutableStateOf(false)}
    var showSaved by remember{mutableStateOf(false)}
    var menuPost by remember{mutableStateOf<String?>(null)}
    var activeStory by remember{mutableStateOf<IopoShowcasePost?>(null)}
    var selectedPost by remember{mutableStateOf<IopoShowcasePost?>(null)}
    var replyTo by remember{mutableStateOf<String?>(null)}
    var tab by remember{mutableStateOf("خانه")}
    var type by remember{mutableStateOf("post")}
    var body by remember{mutableStateOf("")}
    var picked by remember{mutableStateOf<Uri?>(null)}
    var draft by remember{mutableStateOf("")}
    val imagePicker=androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()){picked=it}
    val videoPicker=androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()){picked=it}
    val context=LocalContext.current
    val ordinaryPosts=posts.filter{it.type=="post"}
    val storyPosts=posts.filter{it.type=="story"}
    val myPosts=ordinaryPosts.filter{it.userId==myUserId}
    val videoPosts=ordinaryPosts.filter{it.mediaPath?.substringAfterLast(".")?.lowercase() in listOf("mp4","webm")}
    val visiblePosts=if(showSaved)ordinaryPosts.filter{it.saved} else ordinaryPosts

    @Composable
    fun PostCard(p:IopoShowcasePost){
        Card(
            Modifier.fillMaxWidth().padding(horizontal=10.dp,vertical=7.dp),
            shape=RoundedCornerShape(18.dp),
            colors=CardDefaults.cardColors(containerColor=Color.White)
        ){
            Column(Modifier.fillMaxWidth()){
                Row(Modifier.fillMaxWidth().padding(horizontal=13.dp,vertical=11.dp),verticalAlignment=Alignment.CenterVertically){
                    if(p.avatarUrl!=null)AsyncImage(model=p.avatarUrl,contentDescription="تصویر پروفایل",modifier=Modifier.size(42.dp).clip(CircleShape),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
                    else Box(Modifier.size(42.dp).background(Color(0xFFE7DDF8),CircleShape),contentAlignment=Alignment.Center){Text(p.username.take(1),color=Color(0xFF7C3AED),fontWeight=FontWeight.Bold)}
                    Column(Modifier.weight(1f).padding(start=10.dp)){
                        Text(p.displayName.ifBlank{p.username},fontWeight=FontWeight.Bold,fontSize=14.sp,color=Color(0xFF202124))
                        Text("@"+p.username,fontSize=11.sp,color=Color.Gray)
                    }
                    Box{
                        IconButton(onClick={menuPost=if(menuPost==p.id)null else p.id}){Icon(Icons.Default.MoreHoriz,"بیشتر")}
                        DropdownMenu(expanded=menuPost==p.id,onDismissRequest={menuPost=null}){
                            if(p.userId==myUserId)DropdownMenuItem(text={Text("حذف پست")},onClick={menuPost=null;onDelete(p)})
                            DropdownMenuItem(text={Text("اشتراک‌گذاری")},onClick={
                                menuPost=null
                                val send=android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT,p.body)
                                context.startActivity(android.content.Intent.createChooser(send,"اشتراک‌گذاری پست"))
                            })
                        }
                    }
                }
                val isVideo=p.mediaPath?.substringAfterLast(".")?.lowercase() in listOf("mp4","webm")
                when{
                    p.mediaUrl!=null&&isVideo->androidx.compose.ui.viewinterop.AndroidView(
                        factory={ctx->android.widget.VideoView(ctx).apply{setVideoURI(Uri.parse(p.mediaUrl));setOnPreparedListener{it.isLooping=true;start()}}},
                        modifier=Modifier.fillMaxWidth().height(390.dp)
                    )
                    p.mediaUrl!=null->AsyncImage(model=p.mediaUrl,contentDescription="رسانه پست",modifier=Modifier.fillMaxWidth().aspectRatio(1f),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
                    else->Box(Modifier.fillMaxWidth().aspectRatio(1f).background(Brush.linearGradient(listOf(Color(0xFFEDE7F6),Color(0xFFFCE4EC),Color(0xFFE3F2FD)))),contentAlignment=Alignment.Center){
                        Text(p.body,Modifier.padding(24.dp),fontSize=21.sp,color=Color(0xFF34264B),textAlign=TextAlign.Center)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal=6.dp),verticalAlignment=Alignment.CenterVertically){
                    IconButton(onClick={onLike(p)}){Icon(if(p.liked)Icons.Default.Favorite else Icons.Default.FavoriteBorder,"پسند",tint=if(p.liked)Color(0xFFE53950) else Color(0xFF252525))}
                    IconButton(onClick={onComments(p)}){Icon(Icons.Default.ModeComment,"دیدگاه",tint=Color(0xFF252525))}
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick={onSave(p)}){Icon(if(p.saved)Icons.Default.Bookmark else Icons.Default.BookmarkBorder,"ذخیره",tint=if(p.saved)Color(0xFF7C3AED) else Color(0xFF252525))}
                }
                Text(p.likeCount.toString()+" پسند",Modifier.padding(horizontal=14.dp),fontWeight=FontWeight.Bold,fontSize=12.sp,color=Color(0xFF222222))
                if(p.body.isNotBlank())Text(p.username+"  "+p.body,Modifier.padding(horizontal=14.dp,vertical=5.dp),fontSize=13.sp,color=Color(0xFF333333))
                Text("دیدن "+p.commentCount+" دیدگاه",Modifier.clickable{onComments(p)}.padding(start=14.dp,end=14.dp,bottom=13.dp,top=4.dp),fontSize=12.sp,color=Color.Gray)
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFFF0F1F4))){
        Row(Modifier.fillMaxWidth().background(Color.White).height(54.dp).padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically){
            IconButton(onClick=onBack){Icon(Icons.Default.ArrowBack,"بازگشت",tint=Color(0xFF222222))}
            Text("ویترین",Modifier.weight(1f),fontSize=21.sp,fontWeight=FontWeight.Bold,color=Color(0xFF222222))
            TextButton(onClick=onSettings){Text("تنظیمات",color=Color(0xFF707579),fontSize=12.sp)}
            IconButton(onClick={compose=true}){Icon(Icons.Default.AddBox,"انتشار",tint=Color(0xFF222222))}
        }

        when(tab){
            "خانه"->{
                if(storyPosts.isNotEmpty()||true){
                    Row(Modifier.fillMaxWidth().background(Color.White).horizontalScroll(rememberScrollState()).padding(horizontal=12.dp,vertical=10.dp),horizontalArrangement=Arrangement.spacedBy(14.dp)){
                        Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.clickable{compose=true}){
                            Box(Modifier.size(62.dp).border(2.dp,Color(0xFFD8D8DE),CircleShape),contentAlignment=Alignment.Center){Text("＋",fontSize=27.sp,color=Color(0xFF7C3AED))}
                            Text("داستان شما",fontSize=10.sp,color=Color(0xFF555555))
                        }
                        storyPosts.forEach{p->
                            Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.clickable{activeStory=p}){
                                Box(Modifier.size(62.dp).border(3.dp,Brush.sweepGradient(listOf(Color(0xFF7C3AED),Color(0xFFEC4899),Color(0xFFF59E0B),Color(0xFF7C3AED))),CircleShape).padding(4.dp),contentAlignment=Alignment.Center){
                                    if(p.mediaUrl!=null)AsyncImage(model=p.mediaUrl,contentDescription="استوری",modifier=Modifier.fillMaxSize().clip(CircleShape),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
                                    else Box(Modifier.fillMaxSize().background(Color(0xFFEDE7F6),CircleShape),contentAlignment=Alignment.Center){Text(p.username.take(1),color=Color(0xFF7C3AED),fontWeight=FontWeight.Bold)}
                                }
                                Text(p.username.take(10),fontSize=10.sp,color=Color(0xFF555555))
                            }
                        }
                    }
                }
                LazyColumn(Modifier.weight(1f).fillMaxWidth()){
                    items(visiblePosts,key={it.id}){p->PostCard(p)}
                    if(visiblePosts.isEmpty())item{Text(if(showSaved)"هنوز پستی ذخیره نکردی." else "هنوز پستی در ویترین منتشر نشده.",Modifier.fillMaxWidth().padding(28.dp),textAlign=TextAlign.Center,color=Color.Gray)}
                }
            }
            "ریلز"->{
                if(videoPosts.isEmpty())Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){Text("هنوز ویدیویی برای ریلز منتشر نشده.\nبرای ساخت ریلز، یک ویدیو منتشر کن.",color=Color.Gray,textAlign=TextAlign.Center)}
                else LazyColumn(Modifier.weight(1f).fillMaxWidth(),contentPadding=PaddingValues(bottom=10.dp)){
                    items(videoPosts,key={it.id}){p->
                        Card(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=7.dp),shape=RoundedCornerShape(18.dp),colors=CardDefaults.cardColors(containerColor=Color.Black)){
                            Box(Modifier.fillMaxWidth().height(510.dp)){
                                if(p.mediaUrl!=null)androidx.compose.ui.viewinterop.AndroidView(
                                    factory={ctx->android.widget.VideoView(ctx).apply{setVideoURI(Uri.parse(p.mediaUrl));setOnPreparedListener{it.isLooping=true;start()}}},
                                    modifier=Modifier.fillMaxSize()
                                )
                                Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent,Color.Black.copy(alpha=.78f)))).padding(16.dp)){
                                    Text(p.displayName.ifBlank{p.username},color=Color.White,fontWeight=FontWeight.Bold)
                                    if(p.body.isNotBlank())Text(p.body,color=Color.White,fontSize=13.sp)
                                    Row(verticalAlignment=Alignment.CenterVertically){
                                        TextButton(onClick={onLike(p)}){Text(if(p.liked)"♥ "+p.likeCount else "♡ "+p.likeCount,color=Color.White)}
                                        TextButton(onClick={onComments(p)}){Text("دیدگاه‌ها "+p.commentCount,color=Color.White)}
                                        Spacer(Modifier.weight(1f))
                                        IconButton(onClick={onSave(p)}){Icon(if(p.saved)Icons.Default.Bookmark else Icons.Default.BookmarkBorder,"ذخیره",tint=Color.White)}
                                    }
                                }
                            }
                        }
                    }
                }
            }
            "شبکه"->{
                val gridPosts=if(showSaved)ordinaryPosts.filter{it.saved} else ordinaryPosts
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=2.dp,vertical=4.dp)){
                    gridPosts.chunked(3).forEach{rowPosts->
                        Row(Modifier.fillMaxWidth()){
                            rowPosts.forEach{p->
                                Box(Modifier.weight(1f).aspectRatio(1f).padding(1.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xFFE8E8EE)).clickable{selectedPost=p}){
                                    when{
                                        p.mediaUrl!=null&&p.mediaPath?.substringAfterLast(".")?.lowercase() !in listOf("mp4","webm")->AsyncImage(model=p.mediaUrl,contentDescription="پست",modifier=Modifier.fillMaxSize(),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
                                        else->Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFFDDD6F3),Color(0xFFF8DDE9)))),contentAlignment=Alignment.Center){Text(if(p.mediaPath?.substringAfterLast(".")?.lowercase() in listOf("mp4","webm"))"▶" else p.body.take(36),fontSize=13.sp,color=Color(0xFF3B3150),textAlign=TextAlign.Center)}
                                    }
                                }
                            }
                            repeat(3-rowPosts.size){Spacer(Modifier.weight(1f))}
                        }
                    }
                    if(gridPosts.isEmpty())Text("هنوز پستی برای نمایش وجود ندارد.",Modifier.fillMaxWidth().padding(24.dp),textAlign=TextAlign.Center,color=Color.Gray)
                }
            }
            "پروفایل"->{
                LazyColumn(Modifier.weight(1f).fillMaxWidth(),contentPadding=PaddingValues(bottom=12.dp)){
                    item{
                        Column(Modifier.fillMaxWidth().background(Color(0xFFF0F1F4)).padding(horizontal=18.dp,vertical=18.dp),horizontalAlignment=Alignment.CenterHorizontally){
                            Box(Modifier.size(106.dp).clip(CircleShape).background(Color(0xFFE7DDF8)),contentAlignment=Alignment.Center){
                                if(avatar.isNotBlank())AsyncImage(model=avatar,contentDescription="عکس پروفایل",modifier=Modifier.fillMaxSize().clip(CircleShape),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
                                else Text(displayName.trim().firstOrNull()?.uppercase()?: "V",fontSize=39.sp,color=Color(0xFF7C3AED),fontWeight=FontWeight.Bold)
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(displayName.ifBlank{"پروفایل من"},fontSize=21.sp,fontWeight=FontWeight.Bold,color=Color(0xFF222222))
                            Text("پروفایل ویترین",fontSize=13.sp,color=Color.Gray)
                            Row(Modifier.fillMaxWidth().padding(top=19.dp,bottom=15.dp),horizontalArrangement=Arrangement.SpaceEvenly){
                                Column(horizontalAlignment=Alignment.CenterHorizontally){Text(myPosts.size.toString(),fontWeight=FontWeight.Bold,fontSize=17.sp);Text("پست",fontSize=12.sp,color=Color.Gray)}
                                Column(horizontalAlignment=Alignment.CenterHorizontally){Text(videoPosts.count{it.userId==myUserId}.toString(),fontWeight=FontWeight.Bold,fontSize=17.sp);Text("ریلز",fontSize=12.sp,color=Color.Gray)}
                                Column(horizontalAlignment=Alignment.CenterHorizontally){Text(myPosts.sumOf{it.likeCount}.toString(),fontWeight=FontWeight.Bold,fontSize=17.sp);Text("پسندها",fontSize=12.sp,color=Color.Gray)}
                            }
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(9.dp)){
                                OutlinedButton(onClick=onEditProfile,modifier=Modifier.weight(1f),shape=RoundedCornerShape(12.dp)){Text("ویرایش پروفایل")}
                                OutlinedButton(onClick={showSaved=!showSaved;tab="خانه"},modifier=Modifier.weight(1f),shape=RoundedCornerShape(12.dp)){Text("ذخیره‌ها")}
                            }
                        }
                    }
                    item{
                        Row(Modifier.fillMaxWidth().background(Color.White).padding(vertical=10.dp),horizontalArrangement=Arrangement.Center){
                            Text("پست‌های من",fontWeight=FontWeight.Bold,color=Color(0xFF222222))
                        }
                    }
                    items(myPosts.chunked(3)){rowPosts->
                        Row(Modifier.fillMaxWidth()){
                            rowPosts.forEach{p->
                                Box(Modifier.weight(1f).aspectRatio(1f).padding(1.dp).clickable{selectedPost=p}.background(Color(0xFFE8E8EE))){
                                    if(p.mediaUrl!=null&&p.mediaPath?.substringAfterLast(".")?.lowercase() !in listOf("mp4","webm"))AsyncImage(model=p.mediaUrl,contentDescription="پست من",modifier=Modifier.fillMaxSize(),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
                                    else Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){Text(if(p.mediaPath?.substringAfterLast(".")?.lowercase() in listOf("mp4","webm"))"▶" else p.body.take(36),color=Color(0xFF3B3150),textAlign=TextAlign.Center)}
                                }
                            }
                            repeat(3-rowPosts.size){Spacer(Modifier.weight(1f))}
                        }
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=7.dp).height(62.dp).clip(RoundedCornerShape(24.dp)).background(Color.White),verticalAlignment=Alignment.CenterVertically){
            listOf("خانه","ریلز","شبکه","پروفایل").forEach{item->
                Column(Modifier.weight(1f).fillMaxHeight().clickable{tab=item}.padding(top=6.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                    Text(when(item){"خانه"->"⌂";"ریلز"->"▷";"شبکه"->"▦";else->"○"},fontSize=21.sp,color=if(tab==item)Color(0xFF3390EC) else Color(0xFF707579))
                    Text(item,fontSize=10.sp,color=if(tab==item)Color(0xFF3390EC) else Color(0xFF707579),fontWeight=if(tab==item)FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
        StatusLine(status)
    }

    if(compose)AlertDialog(
        onDismissRequest={compose=false},
        title={Text("انتشار در ویترین")},
        text={Column(verticalArrangement=Arrangement.spacedBy(9.dp)){
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                FilterChip(type=="post",{type="post"},{Text("پست")})
                FilterChip(type=="story",{type="story"},{Text("استوری")})
            }
            OutlinedTextField(body,{body=it},label={Text("متن یا کپشن")})
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                OutlinedButton(onClick={imagePicker.launch("image/*")}){Text("انتخاب عکس")}
                OutlinedButton(onClick={videoPicker.launch("video/*")}){Text("انتخاب ویدیو")}
            }
            if(picked!=null){
                val previewMime=context.contentResolver.getType(picked!!)
                if(previewMime?.startsWith("image/")==true)AsyncImage(model=picked,contentDescription="پیش‌نمایش پست",modifier=Modifier.fillMaxWidth().heightIn(max=180.dp).clip(RoundedCornerShape(12.dp)),contentScale=androidx.compose.ui.layout.ContentScale.Fit)
                else Text("ویدیوی انتخاب‌شده برای انتشار و نمایش در ریلز آماده است.",fontSize=12.sp,color=Color(0xFF3390EC))
            }
        }},
        confirmButton={TextButton(enabled=(body.isNotBlank()||picked!=null)&&!busy,onClick={onPublish(type,body,picked);compose=false;body="";picked=null}){Text("انتشار")}},
        dismissButton={TextButton(onClick={compose=false}){Text("لغو")}}
    )

    if(selectedPost!=null){
        val p=selectedPost!!
        AlertDialog(
            onDismissRequest={selectedPost=null},
            title={Text(p.displayName.ifBlank{p.username})},
            text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                if(p.mediaUrl!=null&&p.mediaPath?.substringAfterLast(".")?.lowercase() !in listOf("mp4","webm"))AsyncImage(model=p.mediaUrl,contentDescription="پست انتخاب‌شده",modifier=Modifier.fillMaxWidth().heightIn(max=300.dp),contentScale=androidx.compose.ui.layout.ContentScale.Fit)
                Text(p.body,color=Color(0xFF333333))
                Text(p.likeCount.toString()+" پسند  •  "+p.commentCount+" دیدگاه",fontSize=12.sp,color=Color.Gray)
            }},
            confirmButton={TextButton(onClick={onLike(p)}){Text(if(p.liked)"پسندیده‌شده" else "پسند")}},
            dismissButton={TextButton(onClick={selectedPost=null;onComments(p)}){Text("دیدگاه‌ها")}}
        )
    }

    if(selected!=null)AlertDialog(
        onDismissRequest={onCloseComments},
        title={Text("دیدگاه‌ها")},
        text={Column(Modifier.heightIn(max=420.dp)){
            LazyColumn(Modifier.weight(1f,false)){
                items(comments,key={it.id}){item->
                    Column(Modifier.padding(vertical=5.dp)){
                        Text(item.displayName.ifBlank{item.username},fontWeight=FontWeight.Bold)
                        if(item.replyToId!=null)Text("پاسخ به دیدگاه",fontSize=10.sp,color=Color(0xFF7C3AED))
                        Text(item.body)
                        TextButton(onClick={replyTo=item.id}){Text("پاسخ",fontSize=11.sp)}
                    }
                }
            }
            if(replyTo!=null)Row(verticalAlignment=Alignment.CenterVertically){
                Text("در حال پاسخ به دیدگاه",Modifier.weight(1f),fontSize=11.sp,color=Color(0xFF7C3AED))
                TextButton(onClick={replyTo=null}){Text("لغو")}
            }
            OutlinedTextField(draft,{draft=it},placeholder={Text("دیدگاهت را بنویس...")})
        }},
        confirmButton={TextButton(enabled=draft.isNotBlank()&&!busy,onClick={onAddComment(draft,replyTo);draft="";replyTo=null}){Text("ارسال")}},
        dismissButton={TextButton(onClick={onCloseComments;draft="";replyTo=null}){Text("بستن")}}
    )

    BackHandler(enabled=activeStory!=null||compose||selected!=null||selectedPost!=null){
        when{activeStory!=null->activeStory=null;compose->compose=false;selected!=null->onCloseComments();selectedPost!=null->selectedPost=null}
    }

    if(activeStory!=null){
        val story=activeStory!!
        Dialog(onDismissRequest={activeStory=null},properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=false)){
            Box(Modifier.fillMaxSize().background(Color.Black)){
                if(story.mediaUrl!=null){
                    if(story.mediaPath?.substringAfterLast(".")?.lowercase() in listOf("mp4","webm"))
                        androidx.compose.ui.viewinterop.AndroidView(factory={ctx->android.widget.VideoView(ctx).apply{setVideoURI(Uri.parse(story.mediaUrl));setOnPreparedListener{it.isLooping=true;start()}}},modifier=Modifier.fillMaxSize())
                    else AsyncImage(model=story.mediaUrl,contentDescription="استوری",modifier=Modifier.fillMaxSize(),contentScale=androidx.compose.ui.layout.ContentScale.Fit)
                }else Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF7C3AED),Color(0xFF291A40)))),contentAlignment=Alignment.Center){Text(story.body,color=Color.White,fontSize=28.sp,textAlign=TextAlign.Center,modifier=Modifier.padding(28.dp))}
                Column(Modifier.fillMaxWidth().align(Alignment.TopCenter).background(Brush.verticalGradient(listOf(Color.Black.copy(alpha=.65f),Color.Transparent))).padding(horizontal=14.dp,vertical=18.dp)){
                    LinearProgressIndicator(progress={1f},modifier=Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(8.dp)),color=Color.White,trackColor=Color.White.copy(alpha=.3f))
                    Row(Modifier.fillMaxWidth().padding(top=12.dp),verticalAlignment=Alignment.CenterVertically){
                        Text(story.username,color=Color.White,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
                        IconButton(onClick={activeStory=null}){Icon(Icons.Default.Close,"بستن استوری",tint=Color.White)}
                    }
                }
                if(story.body.isNotBlank())Text(story.body,color=Color.White,fontSize=16.sp,modifier=Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha=.4f)).padding(18.dp))
            }
        }
    }
}

/**
 * Compose adaptation of Telegram's ChatActivityChannelButtonsLayout.
 * The Telegram-only drawing/blur classes are replaced with native Compose
 * surfaces and animated button holders, while this app keeps its own tabs.
 */
@Composable
private fun ChatActivityChannelButtonsLayout(
    onShowcase:()->Unit,
    onContacts:()->Unit,
    onSettings:()->Unit,
    onProfile:()->Unit
){
    val items=listOf(
        Triple("▤","گفتگوها",true),
        Triple("▣","ویترین",false),
        Triple("♙","مخاطبین",false),
        Triple("⚙","تنظیمات",false),
        Triple("●","پروفایل",false)
    )
    Row(
        Modifier.fillMaxWidth()
            .padding(horizontal=14.dp,vertical=7.dp)
            .height(68.dp)
            .shadow(16.dp,RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xEFFFFFFF))
            .border(1.dp,Color(0x332B98F0),RoundedCornerShape(24.dp))
            .navigationBarsPadding()
            .padding(horizontal=6.dp),
        verticalAlignment=Alignment.CenterVertically
    ){
        items.forEachIndexed{index,item->
            val visible by animateFloatAsState(
                targetValue=1f,
                animationSpec=tween(durationMillis=300),
                label="channelButtonVisibility$index"
            )
            val scale by animateFloatAsState(
                targetValue=if(item.third)1f else .94f,
                animationSpec=spring(dampingRatio=Spring.DampingRatioNoBouncy,stiffness=Spring.StiffnessMedium),
                label="channelButtonScale$index"
            )
            val tint=if(item.third)Color(0xFF2B98F0) else Color(0xFF8E8E93)
            Column(
                Modifier.weight(1f)
                    .fillMaxHeight()
                    .padding(vertical=5.dp,horizontal=2.dp)
                    .graphicsLayer{
                        alpha=visible
                        scaleX=scale
                        scaleY=scale
                    }
                    .clip(RoundedCornerShape(19.dp))
                    .background(if(item.third)Color(0xFFE3F2FD) else Color.Transparent)
                    .clickable{
                        when(index){
                            0 -> Unit
                            1 -> onShowcase()
                            2 -> onContacts()
                            3 -> onSettings()
                            4 -> onProfile()
                        }
                    },
                horizontalAlignment=Alignment.CenterHorizontally,
                verticalArrangement=Arrangement.Center
            ){
                Text(item.first,fontSize=20.sp,color=tint)
                Spacer(Modifier.height(2.dp))
                Text(
                    item.second,
                    fontSize=10.sp,
                    color=tint,
                    fontWeight=if(item.third)FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}

