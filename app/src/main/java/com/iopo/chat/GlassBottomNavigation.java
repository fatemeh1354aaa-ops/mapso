package com.iopo.chat;

import android.graphics.Color;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Java controller for the XML glass bottom navigation. */
public final class GlassBottomNavigation {
    public interface Actions {
        void onChats();
        void onShowcase();
        void onSettings();
    }

    private static final int ACTIVE = Color.parseColor("#E040FB");
    private static final int INACTIVE = Color.parseColor("#9575CD");

    private GlassBottomNavigation() {}

    public static void bind(View root, String selected, Actions actions) {
        LinearLayout chats = root.findViewById(R.id.tabChats);
        LinearLayout showcase = root.findViewById(R.id.tabShowcase);
        LinearLayout settings = root.findViewById(R.id.tabSettings);
        ImageView chatIcon = root.findViewById(R.id.iconChats);
        ImageView showcaseIcon = root.findViewById(R.id.iconShowcase);
        ImageView settingsIcon = root.findViewById(R.id.iconSettings);
        TextView chatText = root.findViewById(R.id.textChats);
        TextView showcaseText = root.findViewById(R.id.textShowcase);
        TextView settingsText = root.findViewById(R.id.textSettings);

        chats.setOnClickListener(v -> actions.onChats());
        showcase.setOnClickListener(v -> actions.onShowcase());
        settings.setOnClickListener(v -> actions.onSettings());

        setTab(chatIcon, chatText, "chats".equals(selected));
        setTab(showcaseIcon, showcaseText, "showcase".equals(selected));
        setTab(settingsIcon, settingsText, "settings".equals(selected));
    }

    private static void setTab(ImageView icon, TextView text, boolean active) {
        int color = active ? ACTIVE : INACTIVE;
        icon.setColorFilter(color);
        text.setTextColor(color);
        icon.setScaleX(active ? 1.2f : 1f);
        icon.setScaleY(active ? 1.2f : 1f);
    }
}