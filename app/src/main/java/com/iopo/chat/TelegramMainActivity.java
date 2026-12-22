package com.iopo.chat;

import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

public class TelegramMainActivity extends AppCompatActivity {

    private LinearLayout tabChats, tabShowcase, tabSettings;
    private ImageView iconChats, iconShowcase, iconSettings;
    private TextView textChats, textShowcase, textSettings, tvHeaderTitle;
    private RecyclerView recyclerChats;

    private final int COLOR_ACTIVE = Color.parseColor("#E040FB");
    private final int COLOR_INACTIVE = Color.parseColor("#9575CD");

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        initViews();
        setupChatList();
        setupNavigation();
    }

    private void initViews() {
        tvHeaderTitle = findViewById(R.id.tvHeaderTitle);
        recyclerChats = findViewById(R.id.recyclerChats);
        tabChats = findViewById(R.id.tabChats);
        tabShowcase = findViewById(R.id.tabShowcase);
        tabSettings = findViewById(R.id.tabSettings);
        iconChats = findViewById(R.id.iconChats);
        iconShowcase = findViewById(R.id.iconShowcase);
        iconSettings = findViewById(R.id.iconSettings);
        textChats = findViewById(R.id.textChats);
        textShowcase = findViewById(R.id.textShowcase);
        textSettings = findViewById(R.id.textSettings);
    }

    private void setupNavigation() {
        tabChats.setOnClickListener(v -> selectTab(0, "گفتگوها"));
        tabShowcase.setOnClickListener(v -> selectTab(1, "ویترین"));
        tabSettings.setOnClickListener(v -> selectTab(2, "تنظیمات"));
    }

    private void selectTab(int index, String title) {
        tvHeaderTitle.setText(title);
        resetTab(iconChats, textChats);
        resetTab(iconShowcase, textShowcase);
        resetTab(iconSettings, textSettings);
        if (index == 0) {
            activateTab(iconChats, textChats);
            recyclerChats.setVisibility(View.VISIBLE);
        } else if (index == 1) {
            activateTab(iconShowcase, textShowcase);
            recyclerChats.setVisibility(View.GONE);
        } else if (index == 2) {
            activateTab(iconSettings, textSettings);
            recyclerChats.setVisibility(View.GONE);
        }
    }

    private void resetTab(ImageView icon, TextView text) {
        icon.setColorFilter(COLOR_INACTIVE);
        text.setTextColor(COLOR_INACTIVE);
        icon.animate().scaleX(1.0f).scaleY(1.0f).setDuration(150).start();
    }

    private void activateTab(ImageView icon, TextView text) {
        icon.setColorFilter(COLOR_ACTIVE);
        text.setTextColor(COLOR_ACTIVE);
        icon.animate().scaleX(1.2f).scaleY(1.2f).setDuration(200).start();
    }

    private void setupChatList() {
        recyclerChats.setLayoutManager(new LinearLayoutManager(this));
    }
}