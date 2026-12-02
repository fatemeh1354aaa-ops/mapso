package com.iopo.chat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Purple = Color(0xFF7138C8)
private val PalePurple = Color(0xFFF3ECFC)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { IOPOChatApp() }
    }
}

@Composable
private fun IOPOChatApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    MaterialTheme {
        Scaffold(
            containerColor = Color(0xFFF8F7FA),
            bottomBar = {
                NavigationBar(containerColor = Color.White) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Default.Chat, contentDescription = "گفتگوها") },
                        label = { Text("گفتگوها") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Default.Groups, contentDescription = "گروه‌ها") },
                        label = { Text("گروه‌ها") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Default.Person, contentDescription = "حساب") },
                        label = { Text("حساب") }
                    )
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .background(Purple)
                        .padding(horizontal = 20.dp, vertical = 22.dp)
                ) {
                    Text("IOPO", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(
                        when (selectedTab) {
                            0 -> "پیام‌ها"
                            1 -> "گروه‌های من"
                            else -> "حساب کاربری"
                        },
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text("ارتباط ساده، در یک جا", color = Color.White.copy(alpha = .85f))
                }

                when (selectedTab) {
                    0 -> ConversationList()
                    1 -> EmptyState("گروه‌هایت اینجا نمایش داده می‌شوند")
                    else -> EmptyState("پروفایل و تنظیمات حساب")
                }
            }
        }
    }
}

@Composable
private fun ConversationList() {
    val chats = listOf(
        "شروع کار با IOPO" to "به IOPO Chat خوش آمدی",
        "گفتگوی نمونه" to "این یک پیش‌نمایش از محیط گفتگوهاست"
    )
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("گفتگوهای اخیر", color = Color.DarkGray, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.size(4.dp))
        }
        items(chats) { chat ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(48.dp).background(PalePurple, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Chat, contentDescription = null, tint = Purple)
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(chat.first, fontWeight = FontWeight.Bold, color = Color(0xFF24202B))
                        Text(chat.second, color = Color.Gray, fontSize = 13.sp)
                    }
                }
            }
        }
        item {
            Surface(
                color = PalePurple,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            ) {
                Text(
                    "این نسخه، پوسته‌ی اولیه‌ی برنامه است؛ برای گفتگوهای واقعی باید اتصال امن به Supabase تکمیل شود.",
                    modifier = Modifier.padding(14.dp),
                    color = Color(0xFF4F3278),
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun EmptyState(message: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(message, color = Color.Gray)
    }
}
